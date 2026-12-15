package com.bfbai.superhub.sync

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceIdentityProtocolTest {
    private fun keyPair(): KeyPair =
        KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }

    private fun proof(signer: KeyPair, peer: KeyPair): DeviceIdentityProof {
        val signerFingerprint = DeviceIdentityProtocol.fingerprint(signer.public.encoded)!!
        val peerFingerprint = DeviceIdentityProtocol.fingerprint(peer.public.encoded)!!
        return DeviceIdentityProof(
            sessionId = "session-123456789",
            challenge = ByteArray(32) { (it + 1).toByte() },
            signerDeviceId = DeviceIdentityProtocol.deviceIdForFingerprint(signerFingerprint)!!,
            signerFingerprint = signerFingerprint,
            peerDeviceId = DeviceIdentityProtocol.deviceIdForFingerprint(peerFingerprint)!!,
            peerFingerprint = peerFingerprint
        )
    }

    @Test
    fun signsAndVerifiesCanonicalHandshakeProof() {
        val signer = keyPair()
        val peer = keyPair()
        val statement = proof(signer, peer)
        val signature = DeviceIdentityProtocol.sign(statement, signer.private)
        assertNotNull(signature)
        assertTrue(DeviceIdentityProtocol.verify(statement, signer.public.encoded, signature!!))
    }

    @Test
    fun rejectsModifiedTranscriptAndWrongSigningKey() {
        val signer = keyPair()
        val peer = keyPair()
        val statement = proof(signer, peer)
        val signature = DeviceIdentityProtocol.sign(statement, signer.private)!!

        assertFalse(
            DeviceIdentityProtocol.verify(
                statement.copy(sessionId = "session-987654321"),
                signer.public.encoded,
                signature
            )
        )
        assertFalse(
            DeviceIdentityProtocol.verify(
                statement.copy(challenge = ByteArray(32) { 9 }),
                signer.public.encoded,
                signature
            )
        )
        assertFalse(DeviceIdentityProtocol.verify(statement, peer.public.encoded, signature))
    }

    @Test
    fun rejectsInvalidIdentityFieldsAndNonP256Keys() {
        val signer = keyPair()
        val peer = keyPair()
        val statement = proof(signer, peer)
        val signature = DeviceIdentityProtocol.sign(statement, signer.private)!!

        assertFalse(
            DeviceIdentityProtocol.verify(
                statement.copy(signerDeviceId = "a".repeat(32)),
                signer.public.encoded,
                signature
            )
        )
        assertFalse(
            DeviceIdentityProtocol.verify(
                statement.copy(peerDeviceId = "b".repeat(32)),
                signer.public.encoded,
                signature
            )
        )
        assertFalse(
            DeviceIdentityProtocol.verify(
                statement.copy(challenge = byteArrayOf(1, 2, 3)),
                signer.public.encoded,
                signature
            )
        )
        assertFalse(DeviceIdentityProtocol.verify(statement, byteArrayOf(1, 2, 3), signature))
        assertFalse(DeviceIdentityProtocol.verify(statement, signer.public.encoded, ByteArray(0)))
    }

    @Test
    fun fingerprintsAreStableAndBoundToThePublicKey() {
        val first = keyPair()
        val second = keyPair()
        val fingerprint = DeviceIdentityProtocol.fingerprint(first.public.encoded)
        assertNotNull(fingerprint)
        assertTrue(fingerprint!!.matches(Regex("[0-9a-f]{64}")))
        assertTrue(fingerprint == DeviceIdentityProtocol.fingerprint(first.public.encoded))
        assertFalse(fingerprint == DeviceIdentityProtocol.fingerprint(second.public.encoded))
        assertTrue(DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint!!) == fingerprint.take(32))
        assertFalse(DeviceIdentityProtocol.deviceIdForFingerprint("not-a-fingerprint") != null)
    }
}
