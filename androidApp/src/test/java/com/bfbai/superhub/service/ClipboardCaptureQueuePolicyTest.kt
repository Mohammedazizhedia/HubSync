package com.bfbai.superhub.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardCaptureQueuePolicyTest {
    private fun key(text: String) = ClipboardPayloadKey(text, null, false)

    @Test
    fun fiveDistinctRapidCodeBlocksRemainInFifoOrder() {
        val queue = ArrayList<ClipboardPayloadKey>()
        val copies = listOf("code-1", "code-2", "code-3", "code-4", "code-5")
        copies.forEach { copy ->
            val candidate = key(copy)
            if (!ClipboardCaptureQueuePolicy.isDuplicate(candidate, null, queue)) queue.add(candidate)
        }
        assertEquals(copies, queue.mapNotNull { it.text })
    }

    @Test
    fun duplicateListenerAndAccessibilityPayloadIsDeduplicatedWhenQueued() {
        val queued = listOf(key("same code"))
        assertTrue(ClipboardCaptureQueuePolicy.isDuplicate(key("same code"), null, queued))
    }

    @Test
    fun duplicateOfActiveRequestIsNotQueuedAgain() {
        assertTrue(ClipboardCaptureQueuePolicy.isDuplicate(key("active"), key("active"), emptyList()))
    }

    @Test
    fun differentPayloadWithSamePlatformTimestampIdentityIsNotDuplicate() {
        assertFalse(ClipboardCaptureQueuePolicy.isDuplicate(key("new code"), key("old code"), listOf(key("queued code"))))
    }

    @Test
    fun queueCapacityRejectsOnlyWhenFull() {
        assertTrue(ClipboardCaptureQueuePolicy.hasPendingCapacity(254, 256))
        assertFalse(ClipboardCaptureQueuePolicy.hasPendingCapacity(256, 256))
        assertFalse(ClipboardCaptureQueuePolicy.hasPendingCapacity(0, 0))
    }

    @Test
    fun negativeQueueStateFailsClosed() {
        assertFalse(ClipboardCaptureQueuePolicy.hasPendingCapacity(-1, 256))
    }
}
