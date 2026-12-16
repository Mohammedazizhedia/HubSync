package com.bfbai.superhub.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class PersonalNoteTransferProtocolTest {
    @Test fun roundTripPreservesTextAndTimestamps() {
        val encoded = PersonalNoteTransferProtocol.encode("  عنوان  ", "محتوى note", 100L, 200L)
        assertNotNull(encoded)
        val decoded = PersonalNoteTransferProtocol.decode(encoded!!)
        assertEquals(PersonalNoteTransferPayload("عنوان", "محتوى note", 100L, 200L), decoded)
    }

    @Test fun rejectsEmptyAndOversizedPayloads() {
        assertNull(PersonalNoteTransferProtocol.encode("", "  ", 100L, 100L))
        assertNull(PersonalNoteTransferProtocol.encode("x".repeat(161), "body", 100L, 100L))
        assertNull(PersonalNoteTransferProtocol.encode("title", "x".repeat(20_001), 100L, 100L))
        assertNull(PersonalNoteTransferProtocol.decode(ByteArray(PersonalNoteTransferProtocol.MAX_PAYLOAD_BYTES + 1)))
    }

    @Test fun rejectsUnknownVersionAndInvalidTimestampOrder() {
        assertNull(PersonalNoteTransferProtocol.decode("""{"v":2,"title":"t","body":"b","createdAt":1,"modifiedAt":2}""".toByteArray()))
        assertNull(PersonalNoteTransferProtocol.encode("t", "b", 200L, 100L))
    }
}
