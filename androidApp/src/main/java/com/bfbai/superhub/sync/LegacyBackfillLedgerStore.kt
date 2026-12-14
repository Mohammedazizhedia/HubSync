package com.bfbai.superhub.sync

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Permanent per-device ledger for explicitly selected legacy items.
 *
 * A RESERVED entry is committed before an envelope is enqueued. Retries reuse its
 * immutable message ID. DELIVERED is committed only after authenticated recipient
 * delivery, and entries are never evicted; a full/corrupt ledger fails closed.
 */
internal class LegacyBackfillLedgerStore(context: Context) {
    private val directory = File(context.applicationContext.filesDir, "hubsync_backfill")
    private val base = File(directory, "ledger.json")
    private val atomic = AtomicFile(base)
    private var loaded = false
    private val entries = linkedMapOf<String, LegacyBackfillEntry>()

    companion object {
        private const val VERSION = 1
        private val lock = Any()
    }

    fun load(): List<LegacyBackfillEntry> = synchronized(lock) {
        ensureLoaded()
        entries.values.toList()
    }

    /** Returns the durable existing/new reservation, or null when persistence is unsafe. */
    fun reserve(itemKey: String, messageId: String): LegacyBackfillEntry? = synchronized(lock) {
        ensureLoaded()
        val current = entries.values.toList()
        val next = LegacyBackfillLedgerPolicy.reserve(current, itemKey, messageId) ?: return null
        if (next === current || next == current) return entries[itemKey]
        if (!write(next)) return null
        entries.clear()
        next.forEach { entries[it.itemKey] = it }
        entries[itemKey]
    }

    fun markDelivered(itemKey: String): Boolean = synchronized(lock) {
        ensureLoaded()
        val next = LegacyBackfillLedgerPolicy.markDelivered(entries.values.toList(), itemKey) ?: return false
        if (next == entries.values.toList()) return true
        if (!write(next)) return false
        entries.clear()
        next.forEach { entries[it.itemKey] = it }
        true
    }

    private fun ensureLoaded() {
        if (loaded) return
        if (!directory.exists() && !directory.mkdirs()) throw IOException("Unable to create backfill ledger directory")
        val backup = File(base.path + ".bak")
        if (base.exists() || backup.exists()) {
            val raw = try {
                atomic.openRead().use { input ->
                    val bytes = readBounded(input, LegacyBackfillLedgerPolicy.MAX_JOURNAL_BYTES)
                        ?: throw IOException("Backfill ledger exceeds size limit")
                    Charsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                        .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                }
            } catch (e: FileNotFoundException) {
                throw IOException("Backfill ledger disappeared during recovery", e)
            } catch (e: Exception) {
                throw IOException("Backfill ledger cannot be safely recovered", e)
            }
            val root = try { JSONObject(raw) } catch (e: Exception) {
                throw IOException("Backfill ledger is malformed; preserving it", e)
            }
            if (root.optInt("version", -1) != VERSION) throw IOException("Unsupported backfill ledger version")
            val array = root.optJSONArray("entries") ?: throw IOException("Backfill ledger entries missing")
            if (array.length() > LegacyBackfillLedgerPolicy.MAX_ENTRIES) throw IOException("Backfill ledger entry limit exceeded")
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: throw IOException("Invalid backfill ledger entry")
                val entry = try {
                    LegacyBackfillEntry(
                        item.getString("itemKey"),
                        item.getString("messageId"),
                        LegacyBackfillState.valueOf(item.getString("state"))
                    )
                } catch (e: Exception) { throw IOException("Invalid backfill ledger fields", e) }
                if (!LegacyBackfillLedgerPolicy.isValid(entry) ||
                    entries.containsKey(entry.itemKey) ||
                    entries.values.any { it.messageId == entry.messageId }
                ) throw IOException("Duplicate or invalid backfill ledger entry")
                entries[entry.itemKey] = entry
            }
        }
        loaded = true
    }

    private fun write(snapshot: List<LegacyBackfillEntry>): Boolean {
        val root = JSONObject().put("version", VERSION)
        val array = JSONArray()
        snapshot.forEach {
            array.put(JSONObject()
                .put("itemKey", it.itemKey)
                .put("messageId", it.messageId)
                .put("state", it.state.name))
        }
        root.put("entries", array)
        val bytes = root.toString().toByteArray(Charsets.UTF_8)
        if (bytes.size > LegacyBackfillLedgerPolicy.MAX_JOURNAL_BYTES) return false
        var output: FileOutputStream? = null
        return try {
            output = atomic.startWrite()
            output.write(bytes)
            output.fd.sync()
            atomic.finishWrite(output)
            true
        } catch (_: Exception) {
            try { output?.let { atomic.failWrite(it) } } catch (_: Exception) { }
            false
        }
    }
}


/** Enforce the byte ceiling while reading, not after an unbounded allocation. */
private fun readBounded(input: InputStream, maxBytes: Int): ByteArray? {
    val output = ByteArrayOutputStream(minOf(maxBytes, 8_192))
    val buffer = ByteArray(8_192)
    var total = 0
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        total += count
        if (total > maxBytes) return null
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}
