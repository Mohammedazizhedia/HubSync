package com.bfbai.superhub.utils

import com.bfbai.superhub.service.ShelfItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryFileSnapshotTest {
    @Test
    fun legacyArrayLoadsAsUnprovenancedLocalOnlyRows() {
        val decoded = HistoryFileSnapshotCodec.decode(
            """[{"text":"legacy text","source":"Chrome","timestamp":42}]"""
        )
        assertEquals(1, decoded.items.size)
        assertEquals("legacy text", decoded.items.single().text)
        assertNull(decoded.items.single().captureEligible)
        assertTrue(decoded.tombstones.isEmpty())
    }

    @Test
    fun versionedEnvelopeRoundTripsCaptureProvenanceAndTombstones() {
        val item = ShelfItem("fresh", "Chrome", 99L, captureEligible = true)
        val snapshot = HistoryFileSnapshot(items = listOf(item), tombstones = setOf("opaque-hash"))
        val decoded = HistoryFileSnapshotCodec.decode(HistoryFileSnapshotCodec.encode(snapshot))
        assertEquals(2, decoded.schemaVersion)
        assertEquals(true, decoded.items.single().captureEligible)
        assertEquals(setOf("opaque-hash"), decoded.tombstones)
    }

    @Test
    fun tombstoneKeyIsStableOpaqueAndContentSensitive() {
        val first = ShelfItem("private clipboard content", "Chrome", 100L)
        val same = ShelfItem("private clipboard content", "Chrome", 100L)
        val changed = ShelfItem("different content", "Chrome", 100L)
        val key = HistoryTombstoneKey.of(first)
        assertEquals(64, key.length)
        assertEquals(key, HistoryTombstoneKey.of(same))
        assertNotEquals(key, HistoryTombstoneKey.of(changed))
        assertFalse(key.contains("private clipboard content"))
    }

    @Test
    fun onlyProvenancedLocalItemsCanAutoSync() {
        assertTrue(HistorySyncEligibility.shouldAutoSync(true, false, true, false))
        assertFalse(HistorySyncEligibility.shouldAutoSync(null, false, true, false))
        assertFalse(HistorySyncEligibility.shouldAutoSync(false, false, true, false))
        assertFalse(HistorySyncEligibility.shouldAutoSync(true, true, true, false))
        assertFalse(HistorySyncEligibility.shouldAutoSync(true, false, false, false))
        assertFalse(HistorySyncEligibility.shouldAutoSync(true, false, true, true))
    }
}
