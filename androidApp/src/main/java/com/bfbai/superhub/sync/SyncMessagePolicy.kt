package com.bfbai.superhub.sync

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Deterministic protocol decisions kept separate from Android transport and storage. */
internal enum class SyncReceiveOutcome { CONSUMED, RETRY }

internal object SyncMessagePolicy {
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

    fun shouldAdvanceCursor(outcome: SyncReceiveOutcome): Boolean =
        outcome == SyncReceiveOutcome.CONSUMED

    fun shouldRetryBeforeNextEvent(outcome: SyncReceiveOutcome): Boolean =
        outcome == SyncReceiveOutcome.RETRY
}
