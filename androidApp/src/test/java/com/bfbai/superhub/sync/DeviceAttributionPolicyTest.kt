package com.bfbai.superhub.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceAttributionPolicyTest {
    @Test
    fun sanitizesUntrustedDisplayNamesAndUsesFallback() {
        assertEquals("Tablet", DeviceAttributionPolicy.sanitizeDeviceName("  Tablet\n"))
        assertEquals("Unknown device", DeviceAttributionPolicy.sanitizeDeviceName("\u0000\n"))
        assertEquals(32, DeviceAttributionPolicy.sanitizeDeviceName("x".repeat(80)).length)
    }

    @Test
    fun deviceIdExtractedFromDnsSdServiceSuffixIsValidated() {
        assertEquals("a1b2c3d4", DeviceAttributionPolicy.sanitizeDeviceId("hubsync-room-a1b2c3d4".substringAfterLast('-')))
        assertEquals(null, DeviceAttributionPolicy.sanitizeDeviceId("hubsync-room-device".substringAfterLast('-')))
    }

    @Test
    fun rejectsMalformedUntrustedDeviceIdsForDisplayAttribution() {
        assertEquals("a1b2c3d4", DeviceAttributionPolicy.sanitizeDeviceId("a1b2c3d4"))
        assertEquals(null, DeviceAttributionPolicy.sanitizeDeviceId("../private"))
        assertEquals(null, DeviceAttributionPolicy.sanitizeDeviceId("not-hex"))
    }

    @Test
    fun deviceColorIsStableAndIndependentOfConnectionOrder() {
        val id = "a1b2c3d4"
        val first = DeviceAttributionPolicy.hueForDevice(id)
        assertEquals(first, DeviceAttributionPolicy.hueForDevice(id))
        assertTrue(first in 0..359)
        assertNotEquals(first, DeviceAttributionPolicy.hueForDevice("f9e8d7c6"))
    }
}
