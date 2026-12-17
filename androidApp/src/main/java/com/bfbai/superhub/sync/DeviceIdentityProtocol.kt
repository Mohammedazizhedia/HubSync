package com.bfbai.superhub.sync

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.ECKey
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec

/**
 * Platform-neutral cryptographic primitives for the HubSync v2 identity handshake.
 *
 * This object deliberately does not create keys, persist trust, or authorize peers.
 * Android Keystore key creation and explicit mutual approval are separate stages.
 */
internal data class DeviceIdentityProof(
    val sessionId: String,
    val challenge: ByteArray,
    val signerDeviceId: String,
    val signerFingerprint: String,
    val peerDeviceId: String,
    val peerFingerprint: String,
    val purpose: String = "DEVICE_IDENTITY_PROOF"
)

internal object DeviceIdentityProtocol {
    private const val VERSION = 2
    private const val CHALLENGE_BYTES = 32
    private const val MAX_PUBLIC_KEY_BYTES = 1024
    private const val MAX_SIGNATURE_BYTES = 256
    private val domain = "hubsync-device-identity-proof-v2".toByteArray(Charsets.US_ASCII)

    fun fingerprint(publicKeyEncoded: ByteArray): String? {
        if (publicKeyEncoded.isEmpty() || publicKeyEncoded.size > MAX_PUBLIC_KEY_BYTES) return null
        val publicKey = decodeP256PublicKey(publicKeyEncoded) ?: return null
        // Hash the canonical SubjectPublicKeyInfo representation returned by the key provider.
        val canonical = publicKey.encoded
        return try {
            MessageDigest.getInstance("SHA-256").digest(canonical)
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        } finally {
            canonical.fill(0)
        }
    }

    /** Derives the v2 device ID from the first 128 bits of its public-key fingerprint. */
    fun deviceIdForFingerprint(fingerprint: String): String? =
        fingerprint.takeIf(::isFingerprint)?.take(32)

    fun sign(proof: DeviceIdentityProof, privateKey: PrivateKey): ByteArray? {
        val message = canonicalBytes(proof) ?: return null
        val ecParameters = (privateKey as? ECKey)?.params
        // Hardware-backed Android Keystore handles can expose no EC parameters.
        // In that case let the cryptographic provider validate the opaque key at initSign.
        if (!privateKey.algorithm.equals("EC", ignoreCase = true) ||
            (ecParameters != null && ecParameters.curve.field.fieldSize != 256)
        ) {
            message.fill(0)
            return null
        }
        return try {
            Signature.getInstance("SHA256withECDSA").run {
                initSign(privateKey)
                update(message)
                sign().takeIf { it.isNotEmpty() && it.size <= MAX_SIGNATURE_BYTES }
            }
        } catch (_: Exception) {
            null
        } finally {
            message.fill(0)
        }
    }

    fun verify(
        proof: DeviceIdentityProof,
        publicKeyEncoded: ByteArray,
        signatureBytes: ByteArray
    ): Boolean {
        if (signatureBytes.isEmpty() || signatureBytes.size > MAX_SIGNATURE_BYTES) return false
        val publicKey = decodeP256PublicKey(publicKeyEncoded) ?: return false
        val actualFingerprint = fingerprint(publicKeyEncoded) ?: return false
        if (actualFingerprint != proof.signerFingerprint) return false
        val message = canonicalBytes(proof) ?: return false
        return try {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(publicKey)
                update(message)
                verify(signatureBytes)
            }
        } catch (_: Exception) {
            false
        } finally {
            message.fill(0)
        }
    }

    private fun canonicalBytes(proof: DeviceIdentityProof): ByteArray? {
        if (!isValid(proof)) return null
        return try {
            ByteArrayOutputStream().use { bytes ->
                DataOutputStream(bytes).use { out ->
                    out.writeInt(domain.size)
                    out.write(domain)
                    out.writeInt(VERSION)
                    writeField(out, proof.purpose.toByteArray(Charsets.US_ASCII))
                    writeField(out, proof.sessionId.toByteArray(Charsets.US_ASCII))
                    writeField(out, proof.challenge)
                    writeField(out, proof.signerDeviceId.toByteArray(Charsets.US_ASCII))
                    writeField(out, proof.signerFingerprint.toByteArray(Charsets.US_ASCII))
                    writeField(out, proof.peerDeviceId.toByteArray(Charsets.US_ASCII))
                    writeField(out, proof.peerFingerprint.toByteArray(Charsets.US_ASCII))
                }
                bytes.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun writeField(out: DataOutputStream, value: ByteArray) {
        out.writeInt(value.size)
        out.write(value)
    }

    private fun isValid(proof: DeviceIdentityProof): Boolean =
        proof.purpose.length in 1..48 && proof.purpose.all { it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' } &&
            proof.sessionId.length in 16..64 &&
            proof.sessionId.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' } &&
            proof.challenge.size == CHALLENGE_BYTES &&
            isFingerprint(proof.signerFingerprint) &&
            isFingerprint(proof.peerFingerprint) &&
            proof.signerDeviceId == deviceIdForFingerprint(proof.signerFingerprint) &&
            proof.peerDeviceId == deviceIdForFingerprint(proof.peerFingerprint) &&
            proof.signerDeviceId != proof.peerDeviceId &&
            proof.signerFingerprint != proof.peerFingerprint

    private fun isFingerprint(value: String): Boolean =
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun decodeP256PublicKey(encoded: ByteArray): ECPublicKey? {
        if (encoded.isEmpty() || encoded.size > MAX_PUBLIC_KEY_BYTES) return null
        return try {
            val key = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(encoded)) as? ECPublicKey ?: return null
            key.takeIf { it.params.curve.field.fieldSize == 256 }
        } catch (_: Exception) {
            null
        }
    }
}
