package com.bfbai.superhub.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.StringReader

class SyncMessagePolicyTest {
    @Test
    fun boundedRelayLineAcceptsLimitAndStripsCrLf() {
        val reader = StringReader("1234\r\nnext")
        assertEquals(BoundedLineResult.Line("1234"), readBoundedLine(reader, 4))
        assertEquals(BoundedLineResult.Line("next"), readBoundedLine(reader, 4))
        assertEquals(BoundedLineResult.EndOfInput, readBoundedLine(reader, 4))
    }

    @Test
    fun oversizedRelayLineIsDrainedWithoutBlockingFollowingEvents() {
        val reader = StringReader("12345\nvalid-event\n")
        assertEquals(BoundedLineResult.Oversized, readBoundedLine(reader, 4))
        assertEquals(BoundedLineResult.Line("valid-event"), readBoundedLine(reader, 16))
        assertEquals(BoundedLineResult.EndOfInput, readBoundedLine(reader, 16))
    }

    @Test
    fun repeatedCarriageReturnsCannotBypassTheLineLimit() {
        val reader = StringReader("1234\r\r\r\nnext\n")
        assertEquals(BoundedLineResult.Oversized, readBoundedLine(reader, 4))
        assertEquals(BoundedLineResult.Line("next"), readBoundedLine(reader, 4))
    }

    @Test
    fun boundedRelayLineReturnsFinalUnterminatedLineAtEof() {
        assertEquals(BoundedLineResult.Line("last"), readBoundedLine(StringReader("last"), 4))
    }

    @Test
    fun messageIdsRemainDistinctWhenEventsShareTheSameTimestamp() {
        val first = SyncMessagePolicy.messageId("device-a", 123456L, "nonce-1")
        val second = SyncMessagePolicy.messageId("device-a", 123456L, "nonce-2")
        assertFalse(first == second)
        assertEquals("device-a:123456:nonce-1", first)
    }

    @Test
    fun lanAckAndRetryFramesRoundTripOpaqueMessageIds() {
        val id = "device-a:123456:nonce-with_underscores"
        val ack = SyncMessagePolicy.encodeLanResponse(LanResponseType.ACK, id)
        val retry = SyncMessagePolicy.encodeLanResponse(LanResponseType.RETRY, id)

        assertTrue(ack!!.startsWith("HSACK1:"))
        assertTrue(retry!!.startsWith("HSRETRY1:"))
        assertEquals(LanResponseFrame(LanResponseType.ACK, id), SyncMessagePolicy.decodeLanResponse(ack))
        assertEquals(LanResponseFrame(LanResponseType.RETRY, id), SyncMessagePolicy.decodeLanResponse(retry))
    }

    @Test
    fun lanResponseFramesRejectMalformedOrUnexpectedInput() {
        assertEquals(null, SyncMessagePolicy.decodeLanResponse(""))
        assertEquals(null, SyncMessagePolicy.decodeLanResponse("HSACK1:%%%"))
        assertEquals(null, SyncMessagePolicy.decodeLanResponse("HSOTHER1:YWJj"))
        assertEquals(null, SyncMessagePolicy.decodeLanResponse("HSACK1:YWJj\n"))
        assertEquals(null, SyncMessagePolicy.decodeLanResponse("HSACK1:"))
        assertEquals(null, SyncMessagePolicy.encodeLanResponse(LanResponseType.ACK, "id\nforged"))
        assertEquals(null, SyncMessagePolicy.encodeLanResponse(LanResponseType.RETRY, ""))
    }


    @Test
    fun incomingLanMessageIdsUseTheSameSafetyLimitsAsAckFrames() {
        assertTrue(SyncMessagePolicy.isValidLanMessageId("device:123:nonce"))
        assertTrue(SyncMessagePolicy.isValidLanMessageId("جهاز:١٢٣:معرّف"))
        assertFalse(SyncMessagePolicy.isValidLanMessageId(""))
        assertFalse(SyncMessagePolicy.isValidLanMessageId("bad\nline"))
        assertFalse(SyncMessagePolicy.isValidLanMessageId("x".repeat(513)))
        assertFalse(SyncMessagePolicy.isValidLanMessageId("é".repeat(257)))
    }

    @Test
    fun lanResponseFramesRoundTripUtf8MessageIds() {
        val id = "جهاز-ألف:١٢٣٤٥٦:معرّف"
        val encoded = SyncMessagePolicy.encodeLanResponse(LanResponseType.ACK, id)
        assertTrue(encoded != null)
        assertEquals(LanResponseFrame(LanResponseType.ACK, id), SyncMessagePolicy.decodeLanResponse(encoded!!))
    }

    @Test
    fun lanResponseFramesRejectMessageIdsOver512Utf8Bytes() {
        val tooLong = "x".repeat(513)
        assertEquals(null, SyncMessagePolicy.encodeLanResponse(LanResponseType.ACK, tooLong))

        val encoded = java.util.Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(513) { 0x61 })
        assertEquals(null, SyncMessagePolicy.decodeLanResponse("HSACK1:$encoded"))
    }

    @Test
    fun lanResponseFramesRejectNonCanonicalBase64Url() {
        // "YR" can decode to the same byte as canonical "YQ" with non-zero unused bits.
        assertEquals(null, SyncMessagePolicy.decodeLanResponse("HSACK1:YR"))
    }

    @Test
    fun lanResponseFrameMustMatchTheExpectedMessageId() {
        val expectedId = "device-a:123456:nonce-1"
        val response = SyncMessagePolicy.decodeLanResponse(
            SyncMessagePolicy.encodeLanResponse(LanResponseType.ACK, "device-a:123456:nonce-2")!!
        )
        assertTrue(SyncMessagePolicy.matchesLanResponse(response, "device-a:123456:nonce-2"))
        assertFalse(SyncMessagePolicy.matchesLanResponse(response, expectedId))
        assertFalse(SyncMessagePolicy.matchesLanResponse(null, expectedId))
    }

    @Test
    fun freshnessAcceptsBoundaryAndRejectsExpiredOrFarFutureMessages() {
        val now = 1_800_000_000_000L
        val window = 60_000L
        assertTrue(SyncMessagePolicy.isFresh(now - window, now, window))
        assertTrue(SyncMessagePolicy.isFresh(now + window, now, window))
        assertFalse(SyncMessagePolicy.isFresh(now - window - 1, now, window))
        assertFalse(SyncMessagePolicy.isFresh(now + window + 1, now, window))
    }

    @Test
    fun textDecoderAcceptsUtf8AndRejectsEmptyBlankAndOversizedPayloads() {
        assertEquals("أذكار HubSync", SyncMessagePolicy.decodeText("أذكار HubSync".toByteArray(Charsets.UTF_8), 100))
        assertEquals(null, SyncMessagePolicy.decodeText(byteArrayOf(), 100))
        assertEquals(null, SyncMessagePolicy.decodeText("  \n".toByteArray(), 100))
        assertEquals(null, SyncMessagePolicy.decodeText(ByteArray(401) { 65 }, 100))
        assertEquals(null, SyncMessagePolicy.decodeText("x".toByteArray(), 0))
        assertEquals(null, SyncMessagePolicy.decodeText(byteArrayOf(0xC3.toByte(), 0x28), 100))
    }

    @Test
    fun cursorAdvancesOnlyForConsumedMessages() {
        assertTrue(SyncMessagePolicy.shouldAdvanceCursor(SyncReceiveOutcome.CONSUMED))
        assertFalse(SyncMessagePolicy.shouldAdvanceCursor(SyncReceiveOutcome.RETRY))
        assertTrue(SyncMessagePolicy.shouldRetryBeforeNextEvent(SyncReceiveOutcome.RETRY))
        assertFalse(SyncMessagePolicy.shouldRetryBeforeNextEvent(SyncReceiveOutcome.CONSUMED))
    }
    @Test
    fun cardIdentityIsStableAndScopedToOriginAndPayload() {
        val payload = "clipboard text".toByteArray()
        val key = CardSyncIdentity.create("a1b2c3d4", 123L, "txt", payload)
        assertEquals(key, CardSyncIdentity.create("a1b2c3d4", 123L, "txt", payload))
        assertFalse(key == CardSyncIdentity.create("a1b2c3d5", 123L, "txt", payload))
        assertFalse(key == CardSyncIdentity.create("a1b2c3d4", 124L, "txt", payload))
        assertFalse(key == CardSyncIdentity.create("a1b2c3d4", 123L, "img", payload))
        assertTrue(CardSyncIdentity.isValidItemKey(key))
    }
    @Test
    fun cardNamePayloadAllowsClearAndRejectsUnsafeNames() {
        assertEquals("", CardNameSyncPolicy.decodeName(byteArrayOf()))
        assertEquals("اسم الكارت", CardNameSyncPolicy.decodeName("اسم الكارت".toByteArray(Charsets.UTF_8)))
        assertEquals(null, CardNameSyncPolicy.decodeName(ByteArray(193) { 65 }))
        assertEquals(null, CardNameSyncPolicy.decodeName("bad\nname".toByteArray()))
        assertTrue(CardNameSyncPolicy.shouldApply(200L, 199L))
        assertFalse(CardNameSyncPolicy.shouldApply(198L, 199L))
    }

    @Test
    fun attachmentUrlMustStayOnConfiguredHttpsOriginAndPath() {
        assertTrue(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://relay.example/custom/file/topic/id"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "http://relay.example/custom/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://evil.example/custom/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://relay.example:444/custom/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://relay.example/other/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://relay.example/custom/../other/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://relay.example/custom/%2e%2e/other/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://relay.example/custom%2f..%2fother/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example/custom",
            "https://user@relay.example/custom/file"
        ))
        assertFalse(SyncMessagePolicy.isAllowedAttachmentUrl(
            "https://relay.example",
            "https://relay.example.evil.test/file"
        ))
    }

}
