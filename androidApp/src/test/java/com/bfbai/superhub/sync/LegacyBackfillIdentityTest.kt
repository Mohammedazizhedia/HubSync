package com.bfbai.superhub.sync

import com.bfbai.superhub.service.ShelfItem
import org.junit.Assert.*
import org.junit.Test

class LegacyBackfillIdentityTest {
    @Test fun identityIsStableAndOpaque() {
        val secretText = "private clipboard payload"
        val item = ShelfItem(text = secretText, source = "Chrome", timestamp = 1234L)
        val key = LegacyBackfillIdentity.itemKey(item)
        assertEquals(64, key.length)
        assertFalse(key.contains(secretText))
        assertEquals(key, LegacyBackfillIdentity.itemKey(item.copy()))
    }

    @Test fun contentOrTimestampChangeProducesDifferentIdentity() {
        val base = ShelfItem(text = "first", source = "Chrome", timestamp = 1234L)
        assertNotEquals(
            LegacyBackfillIdentity.itemKey(base),
            LegacyBackfillIdentity.itemKey(base.copy(text = "second"))
        )
        assertNotEquals(
            LegacyBackfillIdentity.itemKey(base),
            LegacyBackfillIdentity.itemKey(base.copy(timestamp = 1235L))
        )
    }

    @Test fun transportIdIsDeterministicAndDoesNotContainPayload() {
        val item = ShelfItem(text = "sensitive text", source = "Chrome", timestamp = 1234L)
        val key = LegacyBackfillIdentity.itemKey(item)
        val first = LegacyBackfillIdentity.messageId("a1b2c3d4", key)
        assertEquals(first, LegacyBackfillIdentity.messageId("a1b2c3d4", key))
        assertFalse(first!!.contains(item.text))
        assertNull(LegacyBackfillIdentity.messageId("bad\nid", key))
    }
}
