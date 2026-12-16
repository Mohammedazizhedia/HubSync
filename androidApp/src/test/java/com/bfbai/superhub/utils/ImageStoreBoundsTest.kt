package com.bfbai.superhub.utils

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageStoreBoundsTest {

    @Test
    fun imageBoundsRejectInvalidAndExcessivePixelCounts() {
        assertFalse(isAcceptableImageBounds(0, 100))
        assertFalse(isAcceptableImageBounds(100, -1))
        assertTrue(isAcceptableImageBounds(10_000, 10_000))
        assertFalse(isAcceptableImageBounds(10_001, 10_000))
    }

    @Test
    fun thumbnailSamplingConsidersTheLongestDimension() {
        val sample = sampleSizeFor(width = 12_000, height = 120, targetPx = 100)
        assertTrue(sample > 1)
        assertTrue(12_000 / sample <= 200)
        assertTrue(120 / sample <= 200)
    }

    @Test
    fun boundedCopyAcceptsPayloadAtLimit() {
        val bytes = ByteArray(32) { it.toByte() }
        val output = ByteArrayOutputStream()
        val copied = copyBounded(ByteArrayInputStream(bytes), output, bytes.size.toLong())
        assertEquals(bytes.size.toLong(), copied)
        assertTrue(bytes.contentEquals(output.toByteArray()))
    }

    @Test
    fun boundedCopyRejectsPayloadAboveLimit() {
        val bytes = ByteArray(33) { it.toByte() }
        val output = ByteArrayOutputStream()
        try {
            copyBounded(ByteArrayInputStream(bytes), output, 32L)
            throw AssertionError("Expected an oversized image to be rejected")
        } catch (_: IOException) {
            // Expected: no more than the configured byte limit is copied.
        }
    }
}
