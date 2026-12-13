package com.bfbai.superhub.sync

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * File-backed outbound queue.
 *
 * Payload bytes are committed before the metadata journal references them. Removing a
 * terminal record commits the journal first; a crash can therefore leave only an orphan
 * payload, which startup reconciliation safely removes.
 */
internal class DurableOutboxStore(context: Context) {
    private val directory = File(context.applicationContext.filesDir, DIRECTORY_NAME)
    private val journalBase = File(directory, JOURNAL_NAME)
    private val journal = AtomicFile(journalBase)
    private var loaded = false
    private val records = mutableListOf<OutboxRecord>()

    companion object {
        private const val DIRECTORY_NAME = "hubsync_outbox"
        private const val JOURNAL_NAME = "outbox.json"
        private const val JOURNAL_VERSION = 1
        private val processLock = Any()
    }

    /** Loads the journal, marks missing payloads blocked, and removes unreferenced payloads. */
    fun load(): List<OutboxRecord> = synchronized(processLock) {
        ensureLoaded()
        OutboxPolicy.ordered(records.toList())
    }

    /** Persist the exact immutable encrypted envelope before any transport is started. */
    fun enqueue(messageId: String, envelope: ByteArray, createdAtMillis: Long): OutboxRecord? =
        synchronized(processLock) {
            ensureLoaded()
            if (envelope.isEmpty() || envelope.size.toLong() > OutboxPolicy.MAX_PAYLOAD_BYTES) return null
            val payloadName = UUID.randomUUID().toString() + ".payload"
            val candidate = OutboxRecord(
                messageId = messageId,
                payloadFile = payloadName,
                payloadBytes = envelope.size.toLong(),
                createdAtMillis = createdAtMillis
            )
            if (!OutboxPolicy.canEnqueue(records, candidate)) return null

            val payload = AtomicFile(File(directory, payloadName))
            writeAtomic(payload, envelope) ?: return null

            val next = records + candidate
            if (!writeJournal(next)) {
                payload.delete()
                return null
            }
            records.clear()
            records.addAll(next)
            candidate
        }

    fun readPayload(messageId: String): ByteArray? = synchronized(processLock) {
        ensureLoaded()
        val record = records.firstOrNull { it.messageId == messageId } ?: return null
        try {
            val payload = AtomicFile(File(directory, record.payloadFile)).openRead().use {
                readBoundedOutboxPayload(it, record.payloadBytes)
            }
            if (payload == null && record.state != OutboxState.BLOCKED) {
                // A readable file with a length that disagrees with the durable journal is
                // corrupt/truncated. Preserve it for diagnosis and durably stop retries.
                val blocked = OutboxPolicy.stateAfterPayloadLengthMismatch(record)
                if (blocked != null) {
                    val next = records.map { if (it.messageId == messageId) blocked else it }
                    if (writeJournal(next)) {
                        records.clear()
                        records.addAll(next)
                    }
                }
            }
            payload
        } catch (_: Exception) {
            // I/O failures may be transient; do not permanently block the record.
            null
        }
    }

    /** Update state durably. DELIVERED/DISCARDED are removed from the journal before cleanup. */
    fun transition(messageId: String, nextState: OutboxState): Boolean = synchronized(processLock) {
        ensureLoaded()
        val current = records.firstOrNull { it.messageId == messageId } ?: return false
        val updated = OutboxPolicy.transition(current, nextState) ?: return false
        if (updated == current) return true

        val nextRecords = if (nextState == OutboxState.DELIVERED || nextState == OutboxState.DISCARDED) {
            records.filterNot { it.messageId == messageId }
        } else {
            records.map { if (it.messageId == messageId) updated else it }
        }
        if (!writeJournal(nextRecords)) return false
        records.clear()
        records.addAll(nextRecords)

        if (nextState == OutboxState.DELIVERED || nextState == OutboxState.DISCARDED) {
            AtomicFile(File(directory, current.payloadFile)).delete()
        }
        true
    }

    fun pending(): List<OutboxRecord> = synchronized(processLock) {
        ensureLoaded()
        OutboxPolicy.ordered(records.filter {
            it.state == OutboxState.PENDING || it.state == OutboxState.PUBLISHED_TO_RELAY
        })
    }

    /** A process restart makes any prior in-flight attempt unconfirmed, so it is retryable. */
    fun resetInFlight(): Boolean = synchronized(processLock) {
        ensureLoaded()
        if (records.none { it.state == OutboxState.IN_FLIGHT }) return true
        val next = records.map {
            if (it.state == OutboxState.IN_FLIGHT) it.copy(state = OutboxState.PENDING) else it
        }
        if (!writeJournal(next)) return false
        records.clear()
        records.addAll(next)
        true
    }

    private fun ensureLoaded() {
        if (loaded) return
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Unable to create outbox directory")
        }

        val recovered = mutableListOf<OutboxRecord>()
        val backup = File(journalBase.path + ".bak")
        if (journalBase.exists() || backup.exists()) {
            val json = try {
                journal.openRead().use { input ->
                    readBoundedOutboxJournal(input)
                        ?: throw IOException("Outbox journal exceeds maximum size or contains invalid UTF-8")
                }
            } catch (e: FileNotFoundException) {
                throw IOException("Outbox journal disappeared during recovery", e)
            } catch (e: Exception) {
                // Do not replace a corrupt journal with an empty queue or delete its payloads.
                throw IOException("Unable to read outbox journal safely", e)
            }
            val root = try {
                JSONObject(json)
            } catch (e: Exception) {
                throw IOException("Outbox journal is malformed; payloads were retained", e)
            }
            if (root.optInt("version", -1) != JOURNAL_VERSION) {
                throw IOException("Unsupported outbox journal version")
            }
            val array = root.optJSONArray("records") ?: throw IOException("Outbox records missing")
            val parsed = mutableListOf<OutboxRecord>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: throw IOException("Invalid outbox record")
                val state = try {
                    OutboxState.valueOf(item.getString("state"))
                } catch (e: Exception) {
                    throw IOException("Invalid outbox state", e)
                }
                val record = OutboxRecord(
                    messageId = item.getString("messageId"),
                    payloadFile = item.getString("payloadFile"),
                    payloadBytes = item.getLong("payloadBytes"),
                    createdAtMillis = item.getLong("createdAtMillis"),
                    state = state
                )
                if (!OutboxPolicy.isValidRecord(record) ||
                    parsed.any { it.messageId == record.messageId } ||
                    !OutboxPolicy.hasUniquePayloadFiles(parsed + record)
                ) {
                    throw IOException("Invalid or duplicate outbox record")
                }
                parsed.add(record)
            }
            if (OutboxPolicy.usage(parsed).activeRecords > OutboxPolicy.MAX_RECORDS ||
                OutboxPolicy.usage(parsed).activePayloadBytes > OutboxPolicy.MAX_PAYLOAD_BYTES
            ) {
                throw IOException("Outbox journal exceeds configured limits")
            }
            recovered.addAll(parsed)
        }

        // A journal reference without a recoverable payload is retained as BLOCKED for
        // diagnosis; it is never silently dropped or falsely reported as delivered.
        var repaired = false
        for (index in recovered.indices) {
            val record = recovered[index]
            val payload = File(directory, record.payloadFile)
            val backup = File(payload.path + ".bak")
            if (!payload.exists() && !backup.exists() &&
                record.state != OutboxState.DELIVERED && record.state != OutboxState.DISCARDED
            ) {
                recovered[index] = record.copy(state = OutboxState.BLOCKED)
                repaired = true
            }
        }
        if (repaired && !writeJournal(recovered)) {
            throw IOException("Unable to persist outbox recovery state")
        }

        val referenced = recovered.map { it.payloadFile }.toSet()
        directory.listFiles()?.forEach { file ->
            val name = file.name
            val payloadName = if (name.endsWith(".payload.bak")) name.removeSuffix(".bak") else name
            if (payloadName.endsWith(".payload") && payloadName !in referenced) {
                file.delete()
            }
        }
        records.clear()
        records.addAll(recovered)
        loaded = true
    }

    private fun writeJournal(snapshot: List<OutboxRecord>): Boolean {
        val root = JSONObject()
        root.put("version", JOURNAL_VERSION)
        val array = JSONArray()
        snapshot.forEach { record ->
            array.put(JSONObject().apply {
                put("messageId", record.messageId)
                put("payloadFile", record.payloadFile)
                put("payloadBytes", record.payloadBytes)
                put("createdAtMillis", record.createdAtMillis)
                put("state", record.state.name)
            })
        }
        root.put("records", array)
        return writeAtomic(journal, root.toString().toByteArray(Charsets.UTF_8))
    }

    private fun writeAtomic(file: AtomicFile, bytes: ByteArray): Boolean {
        var output: FileOutputStream? = null
        return try {
            output = file.startWrite()
            output.write(bytes)
            output.fd.sync()
            file.finishWrite(output)
            true
        } catch (_: Exception) {
            try {
                output?.let { file.failWrite(it) }
            } catch (_: Exception) {
            }
            false
        }
    }
}
