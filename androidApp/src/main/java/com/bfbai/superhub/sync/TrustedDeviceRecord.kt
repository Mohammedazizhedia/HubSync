package com.bfbai.superhub.sync

/**
 * A peer explicitly approved after identity and fingerprint verification.
 *
 * The encoded public key is treated as immutable by persistence callers; stores
 * snapshot its bytes before validation and writing.
 */
internal data class TrustedDeviceRecord(
    val deviceId: String,
    val fingerprint: String,
    val publicKeyEncoded: ByteArray,
    val approvedAtMillis: Long
)
