package com.bfbai.superhub.sync

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Durable outbound queue policy. Kept Android-free so its rules can be unit tested on the JVM. */
internal enum class OutboxState {
    PENDING,
    IN_FLIGHT,
    PUBLISHED_TO_RELAY,
    DELIVERED,
    BLOCKED,
    DISCARDED
}

internal data class OutboxRecord(
    val messageId: String,
    val payloadFile: String,
    val payloadBytes: Long,
    val createdAtMillis: Long,
    val state: OutboxState = OutboxState.PENDING
)

internal data class OutboxUsage(
    val activeRecords: Int,
    val activePayloadBytes: Long
)

internal object OutboxPolicy {
    const val MAX_RECORDS = 100
    const val MAX_PAYLOAD_BYTES = 32L * 1024L * 1024L
    const val MAX_JOURNAL_BYTES = 512L * 1024L
    private const val MAX_MESSAGE_ID_BYTES = 512
    private const val MAX_FILE_NAME_LENGTH = 96

    fun isValidRecord(record: OutboxRecord): Boolean {
        val idBytes = record.messageId.toByteArray(Charsets.UTF_8)
        return record.messageId.isNotBlank() &&
            idBytes.size in 1..MAX_MESSAGE_ID_BYTES &&
            record.messageId.none { it <= '\u001f' || it == '\u007f' } &&
            record.payloadFile.length in 1..MAX_FILE_NAME_LENGTH &&
            record.payloadFile.matches(Regex("[A-Za-z0-9._-]+")) &&
            record.payloadFile != "." && record.payloadFile != ".." &&
            record.payloadBytes in 1..MAX_PAYLOAD_BYTES &&
            record.createdAtMillis >= 0L
    }

    /** A payload file may be owned by only one journal record. */
    fun hasUniquePayloadFiles(records: Collection<OutboxRecord>): Boolean =
        records.map { it.payloadFile }.toSet().size == records.size

    fun usage(records: Collection<OutboxRecord>): OutboxUsage {
        val active = records.filterNot { it.state == OutboxState.DELIVERED || it.state == OutboxState.DISCARDED }
        return OutboxUsage(
            activeRecords = active.size,
            activePayloadBytes = active.sumOf { it.payloadBytes }
        )
    }

    /** Never evict an unconfirmed record to make room for a new one. */
    fun canEnqueue(records: Collection<OutboxRecord>, candidate: OutboxRecord): Boolean {
        if (!isValidRecord(candidate) || records.any { it.messageId == candidate.messageId }) return false
        val current = usage(records)
        return current.activeRecords < MAX_RECORDS &&
            candidate.payloadBytes <= MAX_PAYLOAD_BYTES - current.activePayloadBytes
    }

    fun transition(record: OutboxRecord, next: OutboxState): OutboxRecord? {
        if (record.state == next) return record
        val allowed = when (record.state) {
            // A delayed authenticated Relay receipt can arrive after restart recovery
            // has reset an interrupted publication back to PENDING.
            OutboxState.PENDING -> setOf(
                // A Relay HTTP request may be accepted just as a concurrent LAN
                // failure resets IN_FLIGHT to PENDING. Preserve that confirmed
                // publication instead of leaving a broker-accepted envelope pending.
                OutboxState.IN_FLIGHT, OutboxState.PUBLISHED_TO_RELAY,
                OutboxState.DELIVERED, OutboxState.BLOCKED, OutboxState.DISCARDED
            )
            OutboxState.IN_FLIGHT -> setOf(
                OutboxState.PENDING, OutboxState.PUBLISHED_TO_RELAY,
                OutboxState.DELIVERED, OutboxState.BLOCKED
            )
            OutboxState.PUBLISHED_TO_RELAY -> setOf(
                OutboxState.PENDING, OutboxState.DELIVERED, OutboxState.BLOCKED
            )
            // A receipt authenticated under the shared pairing key remains authoritative even if local payload
            // recovery marked the sender's copy BLOCKED.
            OutboxState.BLOCKED -> setOf(
                OutboxState.PENDING, OutboxState.DELIVERED, OutboxState.DISCARDED
            )
            OutboxState.DELIVERED, OutboxState.DISCARDED -> emptySet()
        }
        return if (next in allowed) record.copy(state = next) else null
    }

    /** A completed bounded read returning null means the file length/content is not recoverable. */
    fun stateAfterPayloadLengthMismatch(record: OutboxRecord): OutboxRecord? =
        transition(record, OutboxState.BLOCKED)

    /** Stable FIFO order; ties are resolved by the opaque message ID. */
    fun ordered(records: Collection<OutboxRecord>): List<OutboxRecord> =
        records.sortedWith(compareBy<OutboxRecord> { it.createdAtMillis }.thenBy { it.messageId })
}

/** Read a small metadata journal with a hard byte ceiling before JSON parsing. */
internal fun readBoundedOutboxJournal(input: InputStream): String? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8_192)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        total += count.toLong()
        if (total > OutboxPolicy.MAX_JOURNAL_BYTES) return null
        output.write(buffer, 0, count)
    }
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(output.toByteArray()))
            .toString()
    } catch (_: java.nio.charset.CharacterCodingException) {
        null
    }
}

/** Read exactly the journal-declared payload length without ever buffering beyond the queue cap. */
internal fun readBoundedOutboxPayload(input: InputStream, expectedBytes: Long): ByteArray? {
    if (expectedBytes !in 1..OutboxPolicy.MAX_PAYLOAD_BYTES) return null
    val output = ByteArrayOutputStream(minOf(expectedBytes, 8_192L).toInt())
    val buffer = ByteArray(8_192)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        total += count.toLong()
        if (total > expectedBytes) return null
        output.write(buffer, 0, count)
    }
    return if (total == expectedBytes) output.toByteArray() else null
}
