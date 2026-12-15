package com.bfbai.superhub.service

/** Hard upper bound for queued snapshots; active request is tracked separately. */
internal const val MAX_PENDING_CAPTURE_REQUESTS = 256

internal object ClipboardRepeatPolicy {
    fun shouldSuppress(samePayload: Boolean, sameTimestamp: Boolean, elapsedSinceHandledMs: Long, windowMs: Long = 300L): Boolean =
        samePayload && sameTimestamp && elapsedSinceHandledMs in 0..windowMs
}

/** Payload identity used only while a clipboard request is active or queued. */
internal data class ClipboardPayloadKey(
    val text: String?,
    val uri: String?,
    val skipped: Boolean,
    val timestamp: Long
)

/**
 * The real bounded FIFO used by ClipboardAccessibilityService.
 * A null key means Android did not expose an immutable clipboard snapshot yet;
 * such requests still occupy FIFO capacity but cannot be payload-deduplicated.
 */
internal class ClipboardCaptureQueue<T>(private val maxPending: Int) {
    data class Entry<T>(val request: T, val key: ClipboardPayloadKey?)

    enum class OfferResult { STARTED, QUEUED, DUPLICATE, FULL }

    private val pending = ArrayDeque<Entry<T>>()
    private var active: Entry<T>? = null

    val isActive: Boolean get() = active != null
    val activeKey: ClipboardPayloadKey? get() = active?.key
    val pendingCount: Int get() = pending.size

    fun offer(request: T, key: ClipboardPayloadKey?): OfferResult {
        if (key != null && (active?.key == key || pending.any { it.key == key })) {
            return OfferResult.DUPLICATE
        }
        val entry = Entry(request, key)
        if (active == null) {
            active = entry
            return OfferResult.STARTED
        }
        if (maxPending < 0 || pending.size >= maxPending) return OfferResult.FULL
        pending.addLast(entry)
        return OfferResult.QUEUED
    }

    /** Completes the active request and promotes the oldest pending request. */
    fun complete(): Entry<T>? {
        active = pending.removeFirstOrNull()
        return active
    }
}
