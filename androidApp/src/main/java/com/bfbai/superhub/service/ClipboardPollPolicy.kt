package com.bfbai.superhub.service

/**
 * Timestamp-aware poll deduplication. Rejected snapshots have no payload and
 * need a separate timestamp marker. Distinct payloads reusing a timestamp pass.
 */
internal object ClipboardPollPolicy {
    fun isDuplicate(
        timestamp: Long,
        skipped: Boolean,
        lastClipTimestamp: Long,
        lastSkippedTimestamp: Long,
        hasImage: Boolean,
        text: String?,
        lastCapturedText: String?
    ): Boolean {
        if (timestamp <= 0L || timestamp != lastClipTimestamp) return false
        return if (skipped) timestamp == lastSkippedTimestamp
        else hasImage || text == lastCapturedText
    }
}
