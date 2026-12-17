package com.bfbai.superhub.sync

import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingApprovalAcknowledgementProtocolTest {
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

    private fun exchange(): Triple<PairingInvitation, PairingLocalIdentity, PairingConfirmation> {
        val initiator = identity()
        val responder = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator)!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val confirmation = PairingHandshakeProtocol.createConfirmation(invitation, response, initiator)!!
        return Triple(invitation, responder, confirmation)
    }

    @Test
    fun responderApprovalAckIsBoundToTheExactConfirmedExchange() {
        val (invitation, responder, confirmation) = exchange()
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val ack = PairingApprovalAcknowledgementProtocol.create(
            invitation, response, confirmation, responder
        )!!
        assertTrue(PairingApprovalAcknowledgementProtocol.verify(invitation, response, confirmation, ack))

        val alteredConfirmation = confirmation.copy(
            signature = confirmation.signature.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }
        )
        assertFalse(
            PairingApprovalAcknowledgementProtocol.verify(
                invitation, response, alteredConfirmation, ack
            )
        )
        assertFalse(
            PairingApprovalAcknowledgementProtocol.verify(
                invitation.copy(challenge = ByteArray(32) { 9 }), response, confirmation, ack
            )
        )
    }

    @Test
    fun ackRoundTripsAndRejectsTamperingAndWrongResponder() {
        val (invitation, responder, confirmation) = exchange()
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val ack = PairingApprovalAcknowledgementProtocol.create(
            invitation, response, confirmation, responder
        )!!
        val code = PairingApprovalAcknowledgementProtocol.encode(ack)!!
        val decoded = PairingApprovalAcknowledgementProtocol.decode(code)!!
        assertTrue(PairingApprovalAcknowledgementProtocol.verify(invitation, response, confirmation, decoded))
        assertNull(PairingApprovalAcknowledgementProtocol.decode(code + "="))
        assertNull(PairingApprovalAcknowledgementProtocol.decode("HUBSYNC2:" + code.substringAfter(':')))

        val impostor = identity()
        assertNull(
            PairingApprovalAcknowledgementProtocol.create(
                invitation, response, confirmation, impostor
            )
        )
        val tampered = decoded.copy(
            confirmationDigest = decoded.confirmationDigest.copyOf().also { it[0] = (it[0].toInt() xor 1).toByte() }
        )
        assertFalse(PairingApprovalAcknowledgementProtocol.verify(invitation, response, confirmation, tampered))
    }

    @Test
    fun malformedOrOversizedAcknowledgementsAreRejected() {
        val (invitation, responder, confirmation) = exchange()
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val ack = PairingApprovalAcknowledgementProtocol.create(
            invitation, response, confirmation, responder
        )!!
        assertNotNull(PairingApprovalAcknowledgementProtocol.encode(ack))
        assertNull(
            PairingApprovalAcknowledgementProtocol.encode(
                ack.copy(signature = ByteArray(257))
            )
        )
        assertNull(PairingApprovalAcknowledgementProtocol.decode("HUBSYNC3-ACK:" + "A".repeat(5000)))
    }
}
