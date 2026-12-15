package com.bfbai.superhub.utils

import org.junit.Assert.assertEquals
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
    fun partialPhoneSearchMatchesEgyptianLocalAndInternationalForms() {
        assertTrue(PhoneSearchPolicy.matches("010", "00201012345678"))
        assertTrue(PhoneSearchPolicy.matches("00210", "+20 10 1234 5678"))
        assertTrue(PhoneSearchPolicy.matches("1234", "01012345678"))
        assertTrue(PhoneSearchPolicy.matches("٠١٠", "01012345678"))
    }

    @Test
    fun egyptianDialAndWhatsAppNumbersNormalizeLocalAndAbbreviatedPrefixes() {
        assertEquals("01012345678", PhoneSearchPolicy.localEgyptian("00201012345678"))
        assertEquals("01012345678", PhoneSearchPolicy.localEgyptian("0021012345678"))
        assertEquals("201012345678", PhoneSearchPolicy.toWhatsAppInternational("01012345678"))
        assertEquals("201012345678", PhoneSearchPolicy.toWhatsAppInternational("+201012345678"))
        assertEquals("201012345678", PhoneSearchPolicy.toWhatsAppInternational("0021012345678"))
    }

    @Test
    fun missingOptionalMetadataDoesNotCreateFalseMatch() {
        assertFalse(HistorySearchPolicy.matches("unknown", "payload", "Chrome", null, null))
        assertFalse(HistorySearchPolicy.matches("010", "invoice 01012345678", "Chrome", null, null))
    }
}
