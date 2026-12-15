package com.bfbai.superhub.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShelfSettingsImportTest {

    @Test
    fun invalidLatePrivacyFieldDoesNotPartiallyApplyEarlierSettings() {
        ShelfSettings.init(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = ShelfSettings.num("cornerDp")
        try {
            val accepted = ShelfSettings.importJson(
                """{"hubsync":1,"cornerDp":42,"privacy":{"mode":"unknown"}}"""
            )

            assertFalse(accepted)
            assertEquals(original, ShelfSettings.num("cornerDp"), 0f)
        } finally {
            ShelfSettings.setNum("cornerDp", original)
        }
    }

    @Test
    fun invalidTypedSettingDoesNotPartiallyApplyEarlierSettings() {
        ShelfSettings.init(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = ShelfSettings.num("cornerDp")
        try {
            val accepted = ShelfSettings.importJson(
                """{"hubsync":1,"cornerDp":42,"boldText":"true"}"""
            )

            assertFalse(accepted)
            assertEquals(original, ShelfSettings.num("cornerDp"), 0f)
        } finally {
            ShelfSettings.setNum("cornerDp", original)
        }
    }

    @Test
    fun invalidBehaviorChoiceDoesNotPartiallyApplyEarlierSettings() {
        ShelfSettings.init(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = ShelfSettings.num("cornerDp")
        try {
            val accepted = ShelfSettings.importJson(
                """{"hubsync":1,"cornerDp":42,"openOnCopy":"unknown"}"""
            )

            assertFalse(accepted)
            assertEquals(original, ShelfSettings.num("cornerDp"), 0f)
        } finally {
            ShelfSettings.setNum("cornerDp", original)
        }
    }

    @Test
    fun validSettingsPayloadIsApplied() {
        ShelfSettings.init(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = ShelfSettings.num("cornerDp")
        try {
            assertTrue(ShelfSettings.importJson("""{"hubsync":1,"cornerDp":42}"""))
            assertEquals(42f, ShelfSettings.num("cornerDp"), 0f)
        } finally {
            ShelfSettings.setNum("cornerDp", original)
        }
    }

    @Test
    fun unsupportedSchemaVersionIsRejectedWithoutMutation() {
        ShelfSettings.init(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = ShelfSettings.num("cornerDp")
        try {
            assertFalse(ShelfSettings.importJson("""{"hubsync":2,"cornerDp":42}"""))
            assertEquals(original, ShelfSettings.num("cornerDp"), 0f)
        } finally {
            ShelfSettings.setNum("cornerDp", original)
        }
    }
}
