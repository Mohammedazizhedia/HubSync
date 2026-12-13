package com.bfbai.superhub.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayReceiptProtocolTest {
    private val now = 1_800_000_000_000L
    private fun receipt(
        id: String = "a1b2c3d4:1800000000000:nonce",
        sender: String = "a1b2c3d4",
        recipient: String = "11223344",
        issued: Long = now
    ) = RelayReceipt(1, id, sender, recipient, issued)

    @Test
    fun roundTripsBoundedReceiptPayload() {
        val value = receipt()
        val encoded = RelayReceiptProtocol.encodePayload(value, now)!!
        assertEquals(value, RelayReceiptProtocol.decodePayload(encoded, now))
    }

    @Test
    fun rejectsWrongVersionSenderBindingAndSelfReceipt() {
        assertFalse(RelayReceiptProtocol.isValid(receipt().copy(version = 2), now))
        assertFalse(RelayReceiptProtocol.isValid(receipt(sender = "deadbeef"), now))
        assertFalse(RelayReceiptProtocol.isValid(receipt(recipient = "a1b2c3d4"), now))
    }

    @Test
    fun rejectsMalformedDeviceIdsAndMessageIds() {
        assertFalse(RelayReceiptProtocol.isValid(receipt(sender = "A1B2C3D4"), now))
        assertFalse(RelayReceiptProtocol.isValid(receipt(id = "bad\nline"), now))
        assertFalse(RelayReceiptProtocol.isValid(receipt(recipient = "123"), now))
    }

    @Test
    fun allowsDelayedReceiptsButRejectsFarFutureReceipts() {
        assertTrue(RelayReceiptProtocol.isValid(receipt(issued = now - 30L * 24 * 60 * 60 * 1000), now))
        assertFalse(RelayReceiptProtocol.isValid(receipt(issued = now + 5L * 60 * 1000 + 1), now))
        assertTrue(RelayReceiptProtocol.isValid(receipt(issued = now - 60_000), now))
    }

    @Test
    fun rejectsTruncatedTrailingAndMalformedPayloads() {
        val encoded = RelayReceiptProtocol.encodePayload(receipt(), now)!!
        assertNull(RelayReceiptProtocol.decodePayload(encoded.copyOf(encoded.size - 1), now))
        assertNull(RelayReceiptProtocol.decodePayload(encoded + byteArrayOf(0), now))
        assertNull(RelayReceiptProtocol.decodePayload(byteArrayOf(1, 2, 3), now))
    }

    @Test
    fun matchesOnlyTheExactQueuedMessageAndReceiptMustPostDateEnqueue() {
        val value = receipt(issued = now)
        val record = OutboxRecord(
            messageId = value.messageId,
            payloadFile = "queued.payload",
            payloadBytes = 32L,
            createdAtMillis = now - 1_000L,
            state = OutboxState.PUBLISHED_TO_RELAY
        )
        assertTrue(RelayReceiptProtocol.matchesOutboxRecord(value, record, "a1b2c3d4", now))
        assertFalse(RelayReceiptProtocol.matchesOutboxRecord(value, record.copy(messageId = "a1b2c3d4:other"), "a1b2c3d4", now))
        assertFalse(RelayReceiptProtocol.matchesOutboxRecord(value, record, "deadbeef", now))
        assertFalse(
            RelayReceiptProtocol.matchesOutboxRecord(
                value.copy(issuedAtMillis = record.createdAtMillis - 5L * 60 * 1000 - 1L),
                record,
                "a1b2c3d4",
                now
            )
        )
        assertTrue(
            RelayReceiptProtocol.matchesOutboxRecord(
                value.copy(issuedAtMillis = record.createdAtMillis - 60_000L),
                record,
                "a1b2c3d4",
                now
            )
        )
    }
}
