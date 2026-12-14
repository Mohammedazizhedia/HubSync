package com.bfbai.superhub.sync

/** Sanitizes display-only peer metadata; it never changes the cryptographic device identity. */
internal object DeviceAttributionPolicy {
    fun sanitizeDeviceName(raw: String?, fallback: String = "Unknown device"): String {
        val clean = raw.orEmpty().filter { !it.isISOControl() }.trim().take(32)
        return clean.ifBlank { fallback.take(32) }
    }

    fun sanitizeDeviceId(raw: String?): String? = raw?.takeIf { it.matches(Regex("[0-9a-f]{8,64}")) }

    /** Stable hue derived from the opaque device ID, independent of connection/list ordering. */
    fun hueForDevice(deviceId: String): Int {
        if (deviceId.isBlank()) return 210
        return Math.floorMod(deviceId.hashCode(), 360)
    }
}
