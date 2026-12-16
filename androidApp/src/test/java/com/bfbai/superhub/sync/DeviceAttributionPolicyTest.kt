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
    @Test
    fun dnsSdPrefersValidatedTxtIdAndFallsBackForLegacyPeers() {
        assertEquals("11223344", DeviceAttributionPolicy.deviceIdFromDnsSd("11223344", "hubsync-room-aabbccdd"))
        assertEquals("aabbccdd", DeviceAttributionPolicy.deviceIdFromDnsSd(null, "hubsync-room-aabbccdd"))
        assertEquals(null, DeviceAttributionPolicy.deviceIdFromDnsSd("../bad", "hubsync-room-device"))
    }

    @Test
    fun lanPeerRosterAddsRemovesAndClearsWithoutStaleEntries() {
        val roster = LanPeerRoster()
        val first = LanPeerInfo("aabbccdd", "Phone")
        val second = LanPeerInfo("11223344", "Tablet")

        assertEquals(listOf(first), roster.upsert("service-phone", first))
        assertEquals(2, roster.upsert("service-tablet", second).size)
        assertEquals(listOf(second), roster.remove("service-phone"))
        assertEquals(emptyList<LanPeerInfo>(), roster.clear())
        assertTrue(roster.snapshot().isEmpty())
    }

    @Test
    fun sharedClassificationRequiresNonBlankRemoteDeviceIdentity() {
        assertTrue(DeviceAttributionPolicy.isShared("aabbccdd"))
        assertEquals(false, DeviceAttributionPolicy.isShared(null))
        assertEquals(false, DeviceAttributionPolicy.isShared(""))
        assertEquals(false, DeviceAttributionPolicy.isShared("   "))
    }

}
