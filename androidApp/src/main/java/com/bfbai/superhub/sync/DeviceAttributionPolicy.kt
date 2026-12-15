package com.bfbai.superhub.sync

/** A peer discovered through local-network DNS-SD. This is not an active-transfer state. */
internal data class LanPeerInfo(val deviceId: String, val displayName: String)

/** Thread-safe, service-keyed roster so discovery/loss/shutdown transitions are deterministic. */
internal class LanPeerRoster {
    private val entries = java.util.concurrent.ConcurrentHashMap<String, LanPeerInfo>()

    fun upsert(serviceName: String, peer: LanPeerInfo): List<LanPeerInfo> {
        entries[serviceName] = peer
        return snapshot()
    }

    fun remove(serviceName: String): List<LanPeerInfo> {
        entries.remove(serviceName)
        return snapshot()
    }

    fun clear(): List<LanPeerInfo> {
        entries.clear()
        return snapshot()
    }

    fun snapshot(): List<LanPeerInfo> = entries.values.sortedBy { it.deviceId }
}

/** Sanitizes display-only peer metadata; it never changes the cryptographic device identity. */
internal object DeviceAttributionPolicy {
    fun sanitizeDeviceName(raw: String?, fallback: String = "Unknown device"): String {
        val clean = raw.orEmpty().filter { !it.isISOControl() }.trim().take(32)
        return clean.ifBlank { fallback.take(32) }
    }

    fun sanitizeDeviceId(raw: String?): String? = raw?.takeIf { it.matches(Regex("[0-9a-f]{8,64}")) }

    /** New peers use the explicit TXT ID; older peers fall back to the service-name suffix. */
    fun deviceIdFromDnsSd(advertisedId: String?, serviceName: String): String? =
        sanitizeDeviceId(advertisedId)
            ?: sanitizeDeviceId(serviceName.substringAfterLast('-'))

    /** Shared means a persisted remote sender identity exists, not merely a display label. */
    fun isShared(remoteDeviceId: String?): Boolean = !remoteDeviceId.isNullOrBlank()

    /** Stable hue derived from the opaque device ID, independent of connection/list ordering. */
    fun hueForDevice(deviceId: String): Int {
        if (deviceId.isBlank()) return 210
        return Math.floorMod(deviceId.hashCode(), 360)
    }
}
