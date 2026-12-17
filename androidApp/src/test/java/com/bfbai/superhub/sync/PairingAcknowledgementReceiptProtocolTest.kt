package com.bfbai.superhub.sync

import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingAcknowledgementReceiptProtocolTest {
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

    private fun exactAck(): Pair<PairingLocalIdentity, String> {
        val initiator = identity()
        val responder = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator)!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val confirmation = PairingHandshakeProtocol.createConfirmation(invitation, response, initiator)!!
        val acknowledgement = PairingApprovalAcknowledgementProtocol.create(
            invitation, response, confirmation, responder
        )!!
        return initiator to PairingApprovalAcknowledgementProtocol.encode(acknowledgement)!!
    }

    @Test
    fun signedReceiptVerifiesOnlyForExactAckAndTrustedInitiator() {
        val (initiator, ackCode) = exactAck()
        val receipt = PairingAcknowledgementReceiptProtocol.create(ackCode, initiator)!!
        val receiptCode = PairingAcknowledgementReceiptProtocol.encode(receipt)!!
        val decoded = PairingAcknowledgementReceiptProtocol.decode(receiptCode)!!
        val trusted = TrustedDeviceRecord(
            initiator.deviceId, initiator.fingerprint, initiator.publicKeyEncoded.copyOf(), 1L
        )
        assertTrue(PairingAcknowledgementReceiptProtocol.verify(ackCode, decoded, trusted))

        val alteredAck = ackCode.dropLast(1) + if (ackCode.last() == 'A') "B" else "A"
        assertFalse(PairingAcknowledgementReceiptProtocol.verify(alteredAck, decoded, trusted))
        val other = identity()
        val wrongPeer = TrustedDeviceRecord(other.deviceId, other.fingerprint, other.publicKeyEncoded, 2L)
        assertFalse(PairingAcknowledgementReceiptProtocol.verify(ackCode, decoded, wrongPeer))
    }

    @Test
    fun receiptEncodingRejectsMalformedAndTamperedValues() {
        val (initiator, ackCode) = exactAck()
        val receipt = PairingAcknowledgementReceiptProtocol.create(ackCode, initiator)!!
        val code = PairingAcknowledgementReceiptProtocol.encode(receipt)!!
        assertNotNull(PairingAcknowledgementReceiptProtocol.decode(code))
        assertNull(PairingAcknowledgementReceiptProtocol.decode(code + "="))
        assertNull(PairingAcknowledgementReceiptProtocol.decode("HUBSYNC3-ACK:" + code.substringAfter(':')))
        val tampered = receipt.copy(
            acknowledgementDigest = receipt.acknowledgementDigest.copyOf().also {
                it[0] = (it[0].toInt() xor 1).toByte()
            }
        )
        val trusted = TrustedDeviceRecord(
            initiator.deviceId, initiator.fingerprint, initiator.publicKeyEncoded.copyOf(), 1L
        )
        assertFalse(PairingAcknowledgementReceiptProtocol.verify(ackCode, tampered, trusted))
    }

    @Test
    fun receiptCannotBeCreatedForAnotherInitiatorsAck() {
        val (initiator, ackCode) = exactAck()
        assertNull(PairingAcknowledgementReceiptProtocol.create(ackCode, identity()))
        assertNotNull(PairingAcknowledgementReceiptProtocol.create(ackCode, initiator))
    }
}
