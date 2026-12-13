package com.bfbai.superhub.sync

import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Deterministic protocol decisions kept separate from Android transport and storage. */
internal enum class SyncReceiveOutcome { CONSUMED, RETRY }

internal object SyncMessagePolicy {
    /** Message IDs are opaque on the wire; the nonce prevents same-millisecond collisions. */
    fun messageId(deviceId: String, timestamp: Long, nonce: String): String =
        "$deviceId:$timestamp:$nonce"

    fun isFresh(timestamp: Long, now: Long, maxAgeMillis: Long): Boolean =
        timestamp >= now - maxAgeMillis && timestamp <= now + maxAgeMillis

    fun decodeText(body: ByteArray, maxTextLength: Int): String? {
        if (body.isEmpty() || body.size > maxTextLength * 4) return null
        val value = try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(body))
                .toString()
        } catch (_: Exception) {
            return null
        }
        return value.takeIf { it.isNotBlank() && it.length <= maxTextLength }
    }

    /** Accept only HTTPS attachments on the configured relay origin and base path. */
    fun isAllowedAttachmentUrl(base: String, candidate: String): Boolean = try {
        val relay = URI(base).normalize()
        val attachment = URI(candidate).normalize()
        val relayPort = if (relay.port >= 0) relay.port else 443
        val attachmentPort = if (attachment.port >= 0) attachment.port else 443
        val basePath = relay.path.orEmpty().trimEnd('/')
        val attachmentPath = attachment.path.orEmpty()
        val allowedPathPrefix = if (basePath.isEmpty()) "/" else "$basePath/"
        val hasTraversalSegment = attachmentPath.split('/').any { it == "." || it == ".." }
        relay.scheme.equals("https", ignoreCase = true) &&
            attachment.scheme.equals("https", ignoreCase = true) &&
            relay.host != null &&
            relay.host.equals(attachment.host, ignoreCase = true) &&
            relayPort == attachmentPort &&
            attachment.rawUserInfo == null &&
            attachment.rawFragment == null &&
            !attachmentPath.contains('\\') &&
            !hasTraversalSegment &&
            attachmentPath.startsWith(allowedPathPrefix)
    } catch (_: Exception) {
        false
    }

    fun shouldAdvanceCursor(outcome: SyncReceiveOutcome): Boolean =
        outcome == SyncReceiveOutcome.CONSUMED

    fun shouldRetryBeforeNextEvent(outcome: SyncReceiveOutcome): Boolean =
        outcome == SyncReceiveOutcome.RETRY
}
