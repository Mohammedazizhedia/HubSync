package com.bfbai.superhub.sync

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

/**
 * Owns the installation's v2 signing identity.
 *
 * The private key is generated and retained by Android Keystore. It is never
 * serialized or returned as encoded key bytes. Call from a background thread.
 */
internal class AndroidKeystoreDeviceIdentityStore(
    private val alias: String = DEFAULT_ALIAS
) {
    internal data class Identity internal constructor(
        val deviceId: String,
        val fingerprint: String,
        val publicKeyEncoded: ByteArray,
        internal val privateKey: PrivateKey
    ) {
        fun sign(proof: DeviceIdentityProof): ByteArray? {
            if (proof.signerDeviceId != deviceId ||
                proof.signerFingerprint != fingerprint
            ) return null
            return DeviceIdentityProtocol.sign(proof, privateKey)
        }
    }

    @Synchronized
    fun loadOrCreate(): Identity? {
        if (alias.isBlank() || alias.length > 128) return null
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (!keyStore.containsAlias(alias)) {
                generateKeyPair()
            }

            val refreshed = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val certificate = refreshed.getCertificate(alias) ?: return null
            val publicKey = certificate.publicKey as? ECPublicKey ?: return null
            // Android Keystore private-key handles may intentionally omit EC parameters.
            // The certificate's public key is authoritative for curve validation; signing
            // below verifies that the opaque private-key handle is usable.
            val privateKey = refreshed.getKey(alias, null) as? PrivateKey ?: return null
            if (!privateKey.algorithm.equals("EC", ignoreCase = true) ||
                publicKey.params.curve.field.fieldSize != P256_FIELD_BITS
            ) return null

            val encoded = publicKey.encoded ?: return null
            val fingerprint = DeviceIdentityProtocol.fingerprint(encoded) ?: return null
            val deviceId = DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint) ?: return null
            Identity(
                deviceId = deviceId,
                fingerprint = fingerprint,
                publicKeyEncoded = encoded.copyOf(),
                privateKey = privateKey
            )
        } catch (_: Exception) {
            // Fail closed. Never fall back to a software/exportable private key.
            null
        }
    }

    private fun generateKeyPair() {
        val generator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec(CURVE_P256))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .build()
        generator.initialize(spec)
        generator.generateKeyPair()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_ALIAS = "hubsync.device.identity.v2"
        const val CURVE_P256 = "secp256r1"
        const val P256_FIELD_BITS = 256
    }
}
