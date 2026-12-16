package com.bfbai.superhub.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardPollPolicyTest {
    @Test
    fun repeatedSkippedSnapshotAtSameTimestampIsSuppressed() {
        assertTrue(ClipboardPollPolicy.isDuplicate(100L, true, 100L, 100L, false, null, "previous text"))
    }

    @Test
    fun distinctTextWithReusedTimestampIsNotSuppressed() {
        assertFalse(ClipboardPollPolicy.isDuplicate(100L, false, 100L, 100L, false, "new code block", "previous text"))
    }

    @Test
    fun sameCapturedTextAtSameTimestampIsSuppressed() {
        assertTrue(ClipboardPollPolicy.isDuplicate(100L, false, 100L, 0L, false, "already captured", "already captured"))
    }

    @Test
    fun differentTimestampIsNeverSuppressedByOldMarker() {
        assertFalse(ClipboardPollPolicy.isDuplicate(101L, true, 100L, 100L, false, null, null))
    }
}
