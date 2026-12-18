package com.bfbai.superhub.sync

import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM-only tests for the cryptographic handshake primitives.
 *
 * Durable enrollment requires Android Keystore + AtomicFile and is covered by
 * PairingTrustEnrollmentCoordinatorTest under androidTest. Keeping coordinator
 * lifecycle tests here would bypass the required persistent repository and
 * test an obsolete, non-durable construction path.
 */
class PairingTrustEnrollmentCoordinatorTest {
    private fun identity(): PairingLocalIdentity {
        val pair = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair()
        }
        val fingerprint = DeviceIdentityProtocol.fingerprint(pair.public.encoded)!!
        return PairingLocalIdentity(
            DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint)!!,
            fingerprint,
            pair.public.encoded,
            pair.private
        )
    }

    @Test
    fun signedResponseAndConfirmationVerifyAcrossEncodedTransport() {
        val initiator = identity()
        val responder = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator)!!
        val encodedInvitation = PairingHandshakeProtocol.encodeInvitation(invitation)!!
        val receivedInvitation = PairingHandshakeProtocol.decodeInvitation(encodedInvitation)!!
        val response = PairingHandshakeProtocol.createResponse(receivedInvitation, responder)!!

        assertTrue(PairingHandshakeProtocol.verifyResponse(invitation, response))
        val receivedResponse = PairingHandshakeProtocol.decodeResponse(
            PairingHandshakeProtocol.encodeResponse(response)!!
        )!!
        val confirmation = PairingHandshakeProtocol.createConfirmation(
            invitation, receivedResponse, initiator
        )!!
        val receivedConfirmation = PairingHandshakeProtocol.decodeConfirmation(
            PairingHandshakeProtocol.encodeConfirmation(confirmation)!!
        )!!

        assertTrue(
            PairingHandshakeProtocol.verifyConfirmation(
                invitation, receivedResponse, receivedConfirmation
            )
        )
    }

    @Test
    fun wrongLocalInitiatorKeyCannotCreateConfirmation() {
        val initiator = identity()
        val responder = identity()
        val impostor = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator)!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!

        assertNull(
            PairingHandshakeProtocol.createConfirmation(invitation, response, impostor)
        )
    }

    @Test
    fun mismatchedConfirmationCannotBeVerified() {
        val initiator = identity()
        val responder = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator)!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val confirmation = PairingHandshakeProtocol.createConfirmation(
            invitation, response, initiator
        )!!
        val altered = confirmation.copy(challenge = ByteArray(32) { 7 })

        assertFalse(
            PairingHandshakeProtocol.verifyConfirmation(invitation, response, altered)
        )
    }

    @Test
    fun alteredResponderSignatureCannotBeVerified() {
        val initiator = identity()
        val responder = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator)!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val altered = response.copy(signature = response.signature.copyOf().also {
            it[it.lastIndex] = (it.last().toInt() xor 0x01).toByte()
        })

        assertNotNull(PairingHandshakeProtocol.encodeResponse(response))
        assertFalse(PairingHandshakeProtocol.verifyResponse(invitation, altered))
    }
}
