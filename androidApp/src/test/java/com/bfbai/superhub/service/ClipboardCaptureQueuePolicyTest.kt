package com.bfbai.superhub.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardCaptureQueuePolicyTest {
    @Test
    fun repeatedSameTextIsIgnoredOnlyInsideCallbackDebounceWindow() {
        assertEquals(true, ClipboardRepeatPolicy.shouldSuppress(true, true, 120L))
        assertEquals(false, ClipboardRepeatPolicy.shouldSuppress(true, true, 900L))
        assertEquals(false, ClipboardRepeatPolicy.shouldSuppress(true, false, 120L))
        assertEquals(false, ClipboardRepeatPolicy.shouldSuppress(false, true, 120L))
    }

    @Test
    fun repeatedCallbackForSameSnapshotIsSuppressedOnlyInsideShortWindow() {
        assertTrue(ClipboardRepeatPolicy.shouldSuppress(true, true, 150L))
        assertFalse(ClipboardRepeatPolicy.shouldSuppress(true, true, 450L))
        assertFalse(ClipboardRepeatPolicy.shouldSuppress(true, false, 150L))
        assertFalse(ClipboardRepeatPolicy.shouldSuppress(false, true, 150L))
    }

    @Test
    fun productionQueueCapacityRemainsBoundedAt256() {
        assertEquals(256, MAX_PENDING_CAPTURE_REQUESTS)
    }

    private fun key(text: String, timestamp: Long = 1L) = ClipboardPayloadKey(text, null, false, timestamp)

    @Test
    fun fiveDistinctRapidCodeBlocksAreStartedAndCompletedInFifoOrder() {
        val queue = ClipboardCaptureQueue<String>(maxPending = 256)
        val copies = listOf("code-1", "code-2", "code-3", "code-4", "code-5")
        assertEquals(ClipboardCaptureQueue.OfferResult.STARTED, queue.offer(copies[0], key(copies[0])))
        copies.drop(1).forEach {
            assertEquals(ClipboardCaptureQueue.OfferResult.QUEUED, queue.offer(it, key(it)))
        }

        // The active request is completed by the service; complete() promotes the next one.
        val delivered = ArrayList<String>()
        delivered.add(copies[0])
        var active = queue.complete()
        while (active != null) {
            delivered.add(active.request)
            active = queue.complete()
        }

        assertEquals(copies, delivered)
        assertFalse(queue.isActive)
        assertEquals(0, queue.pendingCount)
    }

    @Test
    fun duplicateListenerAndAccessibilityPayloadIsDeduplicatedWhileActive() {
        val queue = ClipboardCaptureQueue<String>(maxPending = 256)
        assertEquals(ClipboardCaptureQueue.OfferResult.STARTED, queue.offer("same", key("same")))
        assertEquals(ClipboardCaptureQueue.OfferResult.DUPLICATE, queue.offer("same callback", key("same")))
    }

    @Test
    fun duplicatePayloadIsDeduplicatedWhileQueued() {
        val queue = ClipboardCaptureQueue<String>(maxPending = 256)
        queue.offer("active", key("active"))
        assertEquals(ClipboardCaptureQueue.OfferResult.QUEUED, queue.offer("queued", key("queued")))
        assertEquals(ClipboardCaptureQueue.OfferResult.DUPLICATE, queue.offer("duplicate", key("queued")))
    }

    @Test
    fun distinctPayloadWithReusedTimestampIdentityRemainsQueued() {
        val queue = ClipboardCaptureQueue<String>(maxPending = 256)
        queue.offer("old", key("old"))
        assertEquals(ClipboardCaptureQueue.OfferResult.QUEUED, queue.offer("new", key("new")))
    }

    @Test
    fun sameTextCopiedAgainAtDifferentClipboardTimestampIsNotDeduplicated() {
        val queue = ClipboardCaptureQueue<String>(maxPending = 256)
        assertEquals(ClipboardCaptureQueue.OfferResult.STARTED, queue.offer("same", key("same", 100L)))
        assertEquals(ClipboardCaptureQueue.OfferResult.QUEUED, queue.offer("same again", key("same", 101L)))
        assertEquals("same again", queue.complete()?.request)
    }

    @Test
    fun queueSaturationRejectsNewRequestWithoutChangingFifo() {
        val queue = ClipboardCaptureQueue<Int>(maxPending = 2)
        assertEquals(ClipboardCaptureQueue.OfferResult.STARTED, queue.offer(1, key("one")))
        assertEquals(ClipboardCaptureQueue.OfferResult.QUEUED, queue.offer(2, key("two")))
        assertEquals(ClipboardCaptureQueue.OfferResult.QUEUED, queue.offer(3, key("three")))
        assertEquals(ClipboardCaptureQueue.OfferResult.FULL, queue.offer(4, key("four")))
        assertEquals(2, queue.pendingCount)

        val delivered = arrayListOf(1) // request 1 is already active
        var active = queue.complete()
        while (active != null) {
            delivered.add(active.request)
            active = queue.complete()
        }
        assertEquals(listOf(1, 2, 3), delivered)
        assertNull(queue.complete())
    }

    @Test
    fun requestsWithoutSnapshotStillOccupyQueueCapacity() {
        val queue = ClipboardCaptureQueue<String>(maxPending = 1)
        assertEquals(ClipboardCaptureQueue.OfferResult.STARTED, queue.offer("focus-fallback", null))
        assertEquals(ClipboardCaptureQueue.OfferResult.QUEUED, queue.offer("next-fallback", null))
        assertEquals(ClipboardCaptureQueue.OfferResult.FULL, queue.offer("overflow", null))
    }
}
