package com.bfbai.superhub.sync

import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.io.Reader


internal sealed class BoundedLineResult {
    data class Line(val value: String) : BoundedLineResult()
    object Oversized : BoundedLineResult()
    object EndOfInput : BoundedLineResult()
}

/**
 * Reads one line with bounded memory. Oversized lines are drained without retaining
 * their contents so the caller can continue with the next event on the same stream.
 */
internal fun readBoundedLine(reader: Reader, maxChars: Int): BoundedLineResult {
    require(maxChars > 0)
    val line = StringBuilder(minOf(maxChars, 8_192))
    var oversized = false
    var pendingCarriageReturn = false
    while (true) {
        val next = reader.read()
        if (next < 0 || next == 10) {
            if (oversized) return BoundedLineResult.Oversized
            if (line.isEmpty() && next < 0) return BoundedLineResult.EndOfInput
            return BoundedLineResult.Line(line.toString())
        }
        if (oversized) continue
        if (pendingCarriageReturn) {
            line.append(13.toChar())
            pendingCarriageReturn = false
            if (line.length > maxChars) {
                oversized = true
                line.setLength(0)
                continue
            }
        }
        if (next == 13) {
            // Hold one CR aside so a CRLF terminator does not count against the limit.
            pendingCarriageReturn = true
        } else {
            line.append(next.toChar())
            if (line.length > maxChars) {
                oversized = true
                line.setLength(0)
            }
        }
    }
}

/** Deterministic protocol decisions kept separate from Android transport and storage. */
internal enum class SyncReceiveOutcome { CONSUMED, RETRY }

internal enum class LanResponseType { ACK, RETRY }

internal data class LanResponseFrame(
    val type: LanResponseType,
    val messageId: String
)


internal object CardSyncIdentity {
    fun isValidDeviceId(value: String) = value.matches(Regex("[0-9a-f]{8}"))
    fun isValidItemKey(value: String) = value.matches(Regex("[0-9a-f]{64}"))
    fun create(deviceId: String, timestamp: Long, kind: String, payload: ByteArray): String {
        require(isValidDeviceId(deviceId) && timestamp > 0L && kind in setOf("txt", "img"))
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        digest.update("$deviceId|$timestamp|$kind|".toByteArray(Charsets.UTF_8))
        digest.update(payload)
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}
internal object CardNameSyncPolicy {
    fun decodeName(body: ByteArray): String? {
        if (body.size > 192) return null
        val value = try { Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(body)).toString()
        } catch (_: Exception) { return null }
        if (value.length > 48 || value != value.trim() || value.any { it.code < 0x20 || it.code == 0x7f }) return null
        return value
    }
    fun shouldApply(incomingUpdatedAt: Long, currentUpdatedAt: Long) = incomingUpdatedAt > 0L && incomingUpdatedAt >= currentUpdatedAt
}
internal object SyncMessagePolicy {
    /** Message IDs are opaque on the wire; the nonce prevents same-millisecond collisions. */
    fun messageId(deviceId: String, timestamp: Long, nonce: String): String =
        "$deviceId:$timestamp:$nonce"

    private const val MAX_LAN_RESPONSE_ID_BYTES = 512

    /** Encode a response as a single safe line; payload content is never included. */
    fun encodeLanResponse(type: LanResponseType, messageId: String): String? {
        val bytes = messageId.toByteArray(Charsets.UTF_8)
        if (!isSafeResponseId(messageId, bytes)) return null
        val prefix = if (type == LanResponseType.ACK) "HSACK1:" else "HSRETRY1:"
        val encoded = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        return prefix + encoded
    }

    /** Decode only canonical Base64URL response frames with a valid opaque message ID. */
    fun decodeLanResponse(line: String): LanResponseFrame? {
        if (line.isEmpty() || line.length > 1024 || line.any { it <= '\u001f' || it == '\u007f' }) return null
        val type: LanResponseType
        val encoded: String
        when {
            line.startsWith("HSACK1:") -> {
                type = LanResponseType.ACK
                encoded = line.removePrefix("HSACK1:")
            }
            line.startsWith("HSRETRY1:") -> {
                type = LanResponseType.RETRY
                encoded = line.removePrefix("HSRETRY1:")
            }
            else -> return null
        }
        if (encoded.isEmpty() || encoded.any { !(it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_') }) return null
        return try {
            val bytes = java.util.Base64.getUrlDecoder().decode(encoded)
            if (bytes.isEmpty() || bytes.size > MAX_LAN_RESPONSE_ID_BYTES) return null
            val id = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
            if (!isSafeResponseId(id, bytes)) return null
            val canonical = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
            if (canonical != encoded) return null
            LanResponseFrame(type, id)
        } catch (_: Exception) {
            null
        }
    }

    fun matchesLanResponse(frame: LanResponseFrame?, expectedMessageId: String): Boolean =
        frame != null && frame.messageId == expectedMessageId

    /** Incoming IDs must satisfy the same byte and line-safety constraints as ACK frames. */
    fun isValidLanMessageId(id: String): Boolean {
        val bytes = id.toByteArray(Charsets.UTF_8)
        return isSafeResponseId(id, bytes)
    }

    private fun isSafeResponseId(id: String, bytes: ByteArray): Boolean =
        id.isNotEmpty() && bytes.isNotEmpty() && bytes.size <= MAX_LAN_RESPONSE_ID_BYTES &&
            id.none { it <= '\u001f' || it == '\u007f' }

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
