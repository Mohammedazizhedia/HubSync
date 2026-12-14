package com.bfbai.superhub.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardPrivacyBlockPolicyTest {
    @Test
    fun sameBlockedSnapshotAndTimestampIsSuppressed() {
        assertTrue(
            ClipboardPrivacyBlockPolicy.isDuplicate(
                100L, 100L, "private text", null, "private text", null
            )
        )
    }

    @Test
    fun distinctTextReusingTimestampRemainsEligible() {
        assertFalse(
            ClipboardPrivacyBlockPolicy.isDuplicate(
                100L, 100L, "new code block", null, "private text", null
            )
        )
    }

    @Test
    fun distinctImageUriReusingTimestampRemainsEligible() {
        assertFalse(
            ClipboardPrivacyBlockPolicy.isDuplicate(
                100L, 100L, null, "content://image/new", null, "content://image/old"
            )
        )
    }

    @Test
    fun nonPositiveTimestampIsNotSuppressed() {
        assertFalse(
            ClipboardPrivacyBlockPolicy.isDuplicate(
                0L, 0L, "private text", null, "private text", null
            )
        )
    }
}
