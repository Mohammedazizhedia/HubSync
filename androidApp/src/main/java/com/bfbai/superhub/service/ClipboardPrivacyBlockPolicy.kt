package com.bfbai.superhub.service

/**
 * Suppresses repeated polling of the exact snapshot rejected by source-app privacy policy.
 * Payload comparison is in-memory only; clipboard text is never logged or persisted here.
 * A different payload may reuse Android's coarse timestamp and must remain eligible.
 */
internal object ClipboardPrivacyBlockPolicy {
    fun isDuplicate(
        timestamp: Long,
        lastTimestamp: Long,
        text: String?,
        uri: String?,
        lastText: String?,
        lastUri: String?
    ): Boolean = timestamp > 0L &&
        timestamp == lastTimestamp &&
        text == lastText &&
        uri == lastUri
}
