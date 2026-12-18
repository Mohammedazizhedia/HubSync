package com.bfbai.superhub.sync

import android.content.Context

/**
 * Compatibility facade for the authenticated peer roster.
 *
 * Confirmed peers and HUBSYNC2 pending/ACK state now share one AtomicFile transaction
 * boundary. Existing HSTRUST1 data is read and migrated by AtomicPairingStateRepository.
 */
internal class TrustedDeviceStore(
    context: Context,
    macAlias: String = DEFAULT_MAC_ALIAS,
    fileName: String = TRUST_FILE_NAME
) {
    private val state = AtomicPairingStateRepository(context, macAlias, fileName)

    internal fun stateRepository(): AtomicPairingStateRepository = state

    fun listTrusted(): List<TrustedDeviceRecord>? = state.listTrusted()

    /** Call only after explicit user approval and protocol-level identity verification. */
    fun approvePeer(record: TrustedDeviceRecord): Boolean = state.approvePeer(record)

    fun revokePeer(deviceId: String): Boolean = state.revokePeer(deviceId)

    fun isTrusted(deviceId: String, fingerprint: String): Boolean =
        state.isTrusted(deviceId, fingerprint)

    private companion object {
        const val DEFAULT_MAC_ALIAS = "hubsync.trust.roster.hmac.v2"
        const val TRUST_FILE_NAME = "hubsync_trusted_devices.bin"
    }
}
