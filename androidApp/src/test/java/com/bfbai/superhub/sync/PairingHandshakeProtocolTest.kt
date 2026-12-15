package com.bfbai.superhub.sync

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingHandshakeProtocolTest {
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

    private fun invitationAndResponse(): Triple<PairingInvitation, PairingLocalIdentity, PairingResponse> {
        val initiator = identity()
        val responder = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator, SecureRandom())!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        return Triple(invitation, initiator, response)
    }

    @Test
    fun completesRoleSeparatedMutualHandshake() {
        val (invitation, initiator, response) = invitationAndResponse()
        assertTrue(PairingHandshakeProtocol.verifyResponse(invitation, response))

        val confirmation = PairingHandshakeProtocol.createConfirmation(invitation, response, initiator)!!
        assertTrue(PairingHandshakeProtocol.verifyConfirmation(invitation, response, confirmation))
        assertFalse(
            DeviceIdentityProtocol.verify(
                DeviceIdentityProof(
                    invitation.sessionId, invitation.challenge,
                    response.responder.deviceId, response.responder.fingerprint,
                    invitation.initiator.deviceId, invitation.initiator.fingerprint,
                    "HUBSYNC2-INITIATOR-CONFIRM"
                ),
                response.responder.publicKeyEncoded,
                response.signature
            )
        )
    }

    @Test
    fun roundTripsAllThreeBoundedWireMessages() {
        val (invitation, initiator, response) = invitationAndResponse()
        val invitationCode = PairingHandshakeProtocol.encodeInvitation(invitation)!!
        val decodedInvitation = PairingHandshakeProtocol.decodeInvitation(invitationCode)!!
        assertTrue(decodedInvitation.challenge.contentEquals(invitation.challenge))
        assertTrue(PairingHandshakeProtocol.verifyResponse(decodedInvitation, response))

        val responseCode = PairingHandshakeProtocol.encodeResponse(response)!!
        val decodedResponse = PairingHandshakeProtocol.decodeResponse(responseCode)!!
        assertTrue(PairingHandshakeProtocol.verifyResponse(invitation, decodedResponse))

        val confirmation = PairingHandshakeProtocol.createConfirmation(invitation, response, initiator)!!
        val confirmationCode = PairingHandshakeProtocol.encodeConfirmation(confirmation)!!
        val decodedConfirmation = PairingHandshakeProtocol.decodeConfirmation(confirmationCode)!!
        assertTrue(PairingHandshakeProtocol.verifyConfirmation(invitation, response, decodedConfirmation))
    }

    @Test
    fun rejectsSessionChallengeIdentityAndSignatureSubstitution() {
        val (invitation, initiator, response) = invitationAndResponse()
        assertFalse(
            PairingHandshakeProtocol.verifyResponse(
                invitation.copy(sessionId = "fedcba9876543210"),
                response
            )
        )
        assertFalse(
            PairingHandshakeProtocol.verifyResponse(
                invitation.copy(challenge = ByteArray(32) { 7 }),
                response
            )
        )
        assertFalse(
            PairingHandshakeProtocol.verifyResponse(
                invitation,
                response.copy(initiatorDeviceId = "0".repeat(32))
            )
        )
        assertFalse(
            PairingHandshakeProtocol.verifyResponse(
                invitation,
                response.copy(signature = response.signature.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() })
            )
        )

        val confirmation = PairingHandshakeProtocol.createConfirmation(invitation, response, initiator)!!
        assertFalse(
            PairingHandshakeProtocol.verifyConfirmation(
                invitation,
                response,
                confirmation.copy(responderFingerprint = "0".repeat(64))
            )
        )
        assertFalse(
            PairingHandshakeProtocol.verifyConfirmation(
                invitation.copy(challenge = ByteArray(32) { 8 }),
                response,
                confirmation
            )
        )
    }

    @Test
    fun rejectsWrongLocalIdentityAndMalformedOrNonCanonicalCodes() {
        val (invitation, _, response) = invitationAndResponse()
        assertNull(PairingHandshakeProtocol.createConfirmation(invitation, response, identity()))

        val valid = PairingHandshakeProtocol.encodeInvitation(invitation)!!
        assertNull(PairingHandshakeProtocol.decodeResponse(valid))
        assertNull(PairingHandshakeProtocol.decodeInvitation(valid + "="))
        assertNull(PairingHandshakeProtocol.decodeInvitation("HUBSYNC1:" + valid.substringAfter(':')))
        assertNull(PairingHandshakeProtocol.decodeInvitation("HUBSYNC2:" + "A".repeat(9000)))

        val bytes = Base64.getUrlDecoder().decode(valid.substringAfter(':')) + byteArrayOf(1)
        val trailing = "HUBSYNC2:" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        assertNull(PairingHandshakeProtocol.decodeInvitation(trailing))
    }

    @Test
    fun rejectsInvalidPublicKeyAndOversizedSignatureBeforeVerification() {
        val (invitation, _, response) = invitationAndResponse()
        assertFalse(
            PairingHandshakeProtocol.verifyResponse(
                invitation,
                response.copy(responder = response.responder.copy(publicKeyEncoded = byteArrayOf(1, 2, 3)))
            )
        )
        assertNull(
            PairingHandshakeProtocol.encodeResponse(
                response.copy(signature = ByteArray(257))
            )
        )
    }
}
