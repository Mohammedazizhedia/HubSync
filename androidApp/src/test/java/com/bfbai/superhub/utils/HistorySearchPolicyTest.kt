package com.bfbai.superhub.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorySearchPolicyTest {
    @Test
    fun matchesVisibleSharedSenderNameCaseInsensitively() {
        assertTrue(HistorySearchPolicy.matches("samsung", "payload", "Chrome", null, "Samsung S25"))
    }

    @Test
    fun preservesTextSourceAndGroupSearch() {
        assertTrue(HistorySearchPolicy.matches("invoice", "Invoice 42", "Chrome", null, null))
        assertTrue(HistorySearchPolicy.matches("chrome", "payload", "Chrome", null, null))
        assertTrue(HistorySearchPolicy.matches("work", "payload", "Chrome", "Work", null))
    }

    @Test
    fun trimsQueryAndTreatsBlankAsMatchAll() {
        assertTrue(HistorySearchPolicy.matches("  sender  ", "payload", "Chrome", null, "Sender phone"))
        assertTrue(HistorySearchPolicy.matches("   ", "payload", "Chrome", null, null))
    }

    @Test
    fun phoneSearchMatchesLocalInternationalAndPartialEgyptianForms() {
        assertTrue(HistorySearchPolicy.matches("010123", "01012345678", "Phone", null, null))
        assertTrue(HistorySearchPolicy.matches("002010123", "+201012345678", "Phone", null, null))
        assertTrue(HistorySearchPolicy.matches("123456", "01012345678", "Phone", null, null))
        assertTrue(HistorySearchPolicy.matches("٠١٠١٢٣", "01012345678", "Phone", null, null))
    }

    @Test
    fun missingOptionalMetadataDoesNotCreateFalseMatch() {
        assertFalse(HistorySearchPolicy.matches("unknown", "payload", "Chrome", null, null))
    }
}
