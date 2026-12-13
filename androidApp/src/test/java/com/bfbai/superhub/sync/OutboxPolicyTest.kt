package com.bfbai.superhub.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class OutboxPolicyTest {
    private fun record(
        id: String = "device:1:nonce",
        bytes: Long = 1024L,
        created: Long = 10L,
        state: OutboxState = OutboxState.PENDING
    ) = OutboxRecord(id, "payload.bin", bytes, created, state)

    @Test
    fun validatesOpaqueIdsSafeFileNamesAndPayloadBounds() {
        assertTrue(OutboxPolicy.isValidRecord(record()))
        assertFalse(OutboxPolicy.isValidRecord(record(id = "bad\nline")))
        assertFalse(OutboxPolicy.isValidRecord(record(id = "é".repeat(257))))
        assertFalse(OutboxPolicy.isValidRecord(record().copy(payloadFile = "../escape")))
        assertFalse(OutboxPolicy.isValidRecord(record().copy(payloadFile = "sub/path")))
        assertFalse(OutboxPolicy.isValidRecord(record().copy(payloadBytes = 0)))
        assertFalse(OutboxPolicy.isValidRecord(record().copy(payloadBytes = OutboxPolicy.MAX_PAYLOAD_BYTES + 1)))
        assertFalse(OutboxPolicy.isValidRecord(record().copy(createdAtMillis = -1)))
    }

    @Test
    fun rejectsMultipleRecordsOwningTheSamePayloadFile() {
        val first = record(id = "first")
        val second = record(id = "second").copy(payloadFile = first.payloadFile)
        assertTrue(OutboxPolicy.hasUniquePayloadFiles(listOf(first)))
        assertFalse(OutboxPolicy.hasUniquePayloadFiles(listOf(first, second)))
    }

    @Test
    fun payloadLengthMismatchBlocksRecordWithoutMarkingItDelivered() {
        val pending = record()
        val blocked = OutboxPolicy.stateAfterPayloadLengthMismatch(pending)
        assertEquals(OutboxState.BLOCKED, blocked?.state)
        assertEquals(pending.payloadFile, blocked?.payloadFile)
        assertEquals(pending.payloadBytes, blocked?.payloadBytes)
        assertEquals(OutboxState.BLOCKED, OutboxPolicy.stateAfterPayloadLengthMismatch(blocked!!)?.state)
    }

    @Test
    fun enforcesRecordAndByteLimitsWithoutEvictingPendingRecords() {
        val fullByCount = (0 until OutboxPolicy.MAX_RECORDS).map {
            record(id = "id-$it", bytes = 1L)
        }
        assertFalse(OutboxPolicy.canEnqueue(fullByCount, record(id = "new", bytes = 1L)))

        val fullByBytes = listOf(record(bytes = OutboxPolicy.MAX_PAYLOAD_BYTES))
        assertFalse(OutboxPolicy.canEnqueue(fullByBytes, record(id = "new", bytes = 1L)))
        assertEquals(OutboxPolicy.MAX_RECORDS, OutboxPolicy.usage(fullByCount).activeRecords)
        assertEquals(OutboxPolicy.MAX_PAYLOAD_BYTES, OutboxPolicy.usage(fullByBytes).activePayloadBytes)
    }

    @Test
    fun terminalRecordsDoNotConsumeQueueCapacity() {
        val delivered = record(state = OutboxState.DELIVERED)
        val discarded = record(id = "discarded", state = OutboxState.DISCARDED)
        val pending = record(id = "pending", bytes = 12L)
        assertEquals(OutboxUsage(1, 12L), OutboxPolicy.usage(listOf(delivered, discarded, pending)))
        assertTrue(OutboxPolicy.canEnqueue(listOf(delivered, discarded), record(id = "new")))
    }

    @Test
    fun rejectsDuplicateMessageIds() {
        val existing = record()
        assertFalse(OutboxPolicy.canEnqueue(listOf(existing), existing.copy(payloadFile = "other.bin")))
    }

    @Test
    fun enforcesSafeStateTransitionsAndRetainsBlockedPayloads() {
        val pending = record()
        val inFlight = OutboxPolicy.transition(pending, OutboxState.IN_FLIGHT)!!
        val published = OutboxPolicy.transition(inFlight, OutboxState.PUBLISHED_TO_RELAY)!!
        // LAN may reset the shared record to PENDING while an already accepted
        // Relay response is completing. The Relay publication remains authoritative.
        val publishedAfterLanReset = OutboxPolicy.transition(pending, OutboxState.PUBLISHED_TO_RELAY)!!
        val delivered = OutboxPolicy.transition(published, OutboxState.DELIVERED)!!

        assertEquals(OutboxState.IN_FLIGHT, inFlight.state)
        assertEquals(OutboxState.PUBLISHED_TO_RELAY, published.state)
        assertEquals(OutboxState.PUBLISHED_TO_RELAY, publishedAfterLanReset.state)
        assertEquals(OutboxState.DELIVERED, delivered.state)
        assertNull(OutboxPolicy.transition(delivered, OutboxState.PENDING))
        // A valid receipt may arrive after restart recovery has reset the record to PENDING.
        assertEquals(
            OutboxState.DELIVERED,
            OutboxPolicy.transition(pending, OutboxState.DELIVERED)!!.state
        )

        val blocked = OutboxPolicy.transition(pending, OutboxState.BLOCKED)!!
        assertEquals(OutboxState.PENDING, OutboxPolicy.transition(blocked, OutboxState.PENDING)!!.state)
        assertEquals(
            OutboxState.DELIVERED,
            OutboxPolicy.transition(blocked, OutboxState.DELIVERED)!!.state
        )
        assertEquals(OutboxState.DISCARDED, OutboxPolicy.transition(blocked, OutboxState.DISCARDED)!!.state)
    }

    @Test
    fun boundedJournalReadAcceptsWithinLimitAndRejectsOversize() {
        val valid = """{"version":1,"records":[]}"""
        assertEquals(
            valid,
            readBoundedOutboxJournal(ByteArrayInputStream(valid.toByteArray(Charsets.UTF_8)))
        )
        val oversized = ByteArray((OutboxPolicy.MAX_JOURNAL_BYTES + 1L).toInt()) { ' '.code.toByte() }
        assertNull(readBoundedOutboxJournal(ByteArrayInputStream(oversized)))
        assertNull(readBoundedOutboxJournal(ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28))))
    }

    @Test
    fun boundedPayloadReadAcceptsOnlyExactJournalLength() {
        val payload = byteArrayOf(1, 2, 3, 4)
        assertTrue(readBoundedOutboxPayload(ByteArrayInputStream(payload), 4L)!!.contentEquals(payload))
        assertNull(readBoundedOutboxPayload(ByteArrayInputStream(payload), 3L))
        assertNull(readBoundedOutboxPayload(ByteArrayInputStream(payload.copyOf(3)), 4L))
        assertNull(readBoundedOutboxPayload(ByteArrayInputStream(payload), 0L))
        assertNull(readBoundedOutboxPayload(ByteArrayInputStream(payload), OutboxPolicy.MAX_PAYLOAD_BYTES + 1L))
    }

    @Test
    fun ordersRecordsByCreationTimeThenMessageId() {
        val later = record(id = "b", created = 20L)
        val sameTimeZ = record(id = "z", created = 10L)
        val sameTimeA = record(id = "a", created = 10L)
        assertEquals(
            listOf("a", "z", "b"),
            OutboxPolicy.ordered(listOf(later, sameTimeZ, sameTimeA)).map { it.messageId }
        )
    }
}
