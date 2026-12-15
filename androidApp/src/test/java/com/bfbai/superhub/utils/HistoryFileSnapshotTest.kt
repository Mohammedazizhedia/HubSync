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
        assertNull(decoded.items.single().groupNote)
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
    fun groupNoteSurvivesSnapshotRoundTripWithoutChangingClipboardText() {
        val item = ShelfItem("payload", "Chrome", 98L, groupId = "g1", groupName = "Work", groupNote = "Review later")
        val decoded = HistoryFileSnapshotCodec.decode(
            HistoryFileSnapshotCodec.encode(HistoryFileSnapshot(items = listOf(item)))
        )
        assertEquals("payload", decoded.items.single().text)
        assertEquals("Review later", decoded.items.single().groupNote)
        assertEquals("Work", decoded.items.single().groupName)
    }

    @Test
    fun customCardNameSurvivesSnapshotRoundTripAndLegacyRowsDefaultToNull() {
        val item = ShelfItem("clipboard payload", "Chrome", 98L, customName = "Project link")
        val decoded = HistoryFileSnapshotCodec.decode(
            HistoryFileSnapshotCodec.encode(HistoryFileSnapshot(items = listOf(item)))
        )
        assertEquals("clipboard payload", decoded.items.single().text)
        assertEquals("Project link", decoded.items.single().customName)
        val syncItem = ShelfItem("clipboard payload", "Chrome", 98L, customName = "Project link",
            customNameUpdatedAt = 1234L, syncOriginDeviceId = "a1b2c3d4", syncItemKey = "f".repeat(64))
        val syncDecoded = HistoryFileSnapshotCodec.decode(
            HistoryFileSnapshotCodec.encode(HistoryFileSnapshot(items = listOf(syncItem)))
        ).items.single()
        assertEquals(1234L, syncDecoded.customNameUpdatedAt)
        assertEquals("a1b2c3d4", syncDecoded.syncOriginDeviceId)
        assertEquals("f".repeat(64), syncDecoded.syncItemKey)

        val legacy = HistoryFileSnapshotCodec.decode(
            """[{"text":"old","source":"Chrome","timestamp":99}]"""
        )
        assertNull(legacy.items.single().customName)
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
    fun tombstonedRowsAreExcludedFromStartupRetention() {
        val deleted = ShelfItem("deleted", "Chrome", 10L)
        val retained = ShelfItem("kept", "Chrome", 11L)
        val partition = HistoryRetentionPolicy.partition(
            listOf(deleted, retained),
            setOf(HistoryTombstoneKey.of(deleted))
        )
        assertEquals(listOf(retained), partition.retained)
        assertEquals(listOf(deleted), partition.deleted)
    }

    @Test
    fun sharedImagePathIsNotDeletedWhileAnotherRowStillReferencesIt() {
        val removed = ShelfItem("", "Chrome", 10L, imagePath = "/images/shared.png")
        val retained = ShelfItem("", "Relay", 11L, imagePath = "/images/shared.png")
        val uniqueRemoved = ShelfItem("", "Chrome", 12L, imagePath = "/images/unique.png")
        val paths = HistoryRetentionPolicy.imagePathsToDelete(
            listOf(removed, uniqueRemoved),
            listOf(retained)
        )
        assertEquals(setOf("/images/unique.png"), paths)
    }

    @Test
    fun imagePathBecomesDeletableAfterLastReferenceIsRemoved() {
        val removed = ShelfItem("", "Chrome", 10L, imagePath = "/images/shared.png")
        assertEquals(
            setOf("/images/shared.png"),
            HistoryRetentionPolicy.imagePathsToDelete(listOf(removed), emptyList())
        )
    }

    @Test
    fun deletedHistoryRemainsDeletedAfterSnapshotReload() {
        val item = ShelfItem("deleted private text", "Chrome", 500L)
        val ledger = HistoryTombstoneLedger()
        ledger.markDeleted(listOf(item))
        val persisted = HistoryFileSnapshot(
            items = emptyList(),
            tombstones = ledger.snapshot()
        )
        val reloaded = HistoryFileSnapshotCodec.decode(HistoryFileSnapshotCodec.encode(persisted))
        val partition = HistoryRetentionPolicy.partition(listOf(item), reloaded.tombstones)
        assertTrue(partition.retained.isEmpty())
        assertEquals(listOf(item), partition.deleted)
    }

    @Test
    fun undoRestoresItemAndRemovesItsTombstoneAcrossSnapshotReload() {
        val item = ShelfItem("undo me", "Chrome", 501L)
        val ledger = HistoryTombstoneLedger()
        ledger.markDeleted(listOf(item))
        ledger.restore(listOf(item))
        val persisted = HistoryFileSnapshot(
            items = listOf(item),
            tombstones = ledger.snapshot()
        )
        val reloaded = HistoryFileSnapshotCodec.decode(HistoryFileSnapshotCodec.encode(persisted))
        val partition = HistoryRetentionPolicy.partition(reloaded.items, reloaded.tombstones)
        assertEquals(listOf(item), partition.retained)
        assertTrue(partition.deleted.isEmpty())
    }

    @Test
    fun receivedDeviceAttributionSurvivesSnapshotRoundTrip() {
        val item = ShelfItem(
            "received", "↔ Tablet", 700L, captureEligible = false,
            remoteDeviceId = "a1b2c3d4", remoteDeviceName = "Tablet"
        )
        val decoded = HistoryFileSnapshotCodec.decode(
            HistoryFileSnapshotCodec.encode(HistoryFileSnapshot(items = listOf(item)))
        )
        assertEquals("a1b2c3d4", decoded.items.single().remoteDeviceId)
        assertEquals("Tablet", decoded.items.single().remoteDeviceName)
        assertEquals(false, decoded.items.single().captureEligible)
    }

    @Test
    fun legacyRowsWithoutDeviceAttributionRemainLocalAndUnattributed() {
        val decoded = HistoryFileSnapshotCodec.decode(
            """[{"text":"old","source":"Chrome","timestamp":701}]"""
        )
        assertNull(decoded.items.single().remoteDeviceId)
        assertNull(decoded.items.single().remoteDeviceName)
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
