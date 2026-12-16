package com.bfbai.superhub.sync

import org.junit.Assert.*
import org.junit.Test

class LegacyBackfillLedgerPolicyTest {
    private val keyA = "a".repeat(64)
    private val keyB = "b".repeat(64)

    @Test fun reservationIsIdempotentAndKeepsOriginalMessageId() {
        val first = LegacyBackfillLedgerPolicy.reserve(emptyList(), keyA, "device:1:legacy-$keyA")!!
        val retry = LegacyBackfillLedgerPolicy.reserve(first, keyA, "device:1:legacy-$keyA")
        assertEquals(first, retry)
        assertNull(LegacyBackfillLedgerPolicy.reserve(first, keyA, "device:2:legacy-$keyA"))
    }

    @Test fun deliveredMarkerSurvivesAsPermanentEntryAndBlocksReplay() {
        val reserved = LegacyBackfillLedgerPolicy.reserve(emptyList(), keyA, "device:1:legacy-$keyA")!!
        val delivered = LegacyBackfillLedgerPolicy.markDelivered(reserved, keyA)!!
        assertTrue(LegacyBackfillLedgerPolicy.isAlreadyDelivered(delivered, keyA))
        assertEquals(LegacyBackfillState.DELIVERED, delivered.single().state)
        assertEquals(delivered, LegacyBackfillLedgerPolicy.markDelivered(delivered, keyA))
    }

    @Test fun unknownDeliveryCannotBeMarkedAndMessageIdsCannotBeReused() {
        assertNull(LegacyBackfillLedgerPolicy.markDelivered(emptyList(), keyA))
        val reserved = LegacyBackfillLedgerPolicy.reserve(emptyList(), keyA, "device:1:legacy-$keyA")!!
        assertNull(LegacyBackfillLedgerPolicy.reserve(reserved, keyB, "device:1:legacy-$keyA"))
    }

    @Test fun invalidKeysAndOversizedLedgerAreRejected() {
        assertNull(LegacyBackfillLedgerPolicy.reserve(emptyList(), "bad-key", "device:1:legacy"))
        assertNull(LegacyBackfillLedgerPolicy.reserve(
            List(LegacyBackfillLedgerPolicy.MAX_ENTRIES) {
                LegacyBackfillEntry("%064x".format(it), "device:$it:legacy", LegacyBackfillState.RESERVED)
            },
            keyA,
            "device:new:legacy"
        ))
    }
}
