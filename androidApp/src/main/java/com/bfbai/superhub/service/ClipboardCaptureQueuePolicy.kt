package com.bfbai.superhub.service

/** Payload identity used only while a clipboard request is active or queued. */
internal data class ClipboardPayloadKey(
    val text: String?,
    val uri: String?,
    val skipped: Boolean
)

internal object ClipboardCaptureQueuePolicy {
    fun isDuplicate(
        candidate: ClipboardPayloadKey,
        active: ClipboardPayloadKey?,
        queued: Iterable<ClipboardPayloadKey>
    ): Boolean = candidate == active || queued.any { it == candidate }

    fun hasPendingCapacity(pendingCount: Int, maxPending: Int): Boolean =
        pendingCount >= 0 && maxPending >= 0 && pendingCount < maxPending
}
