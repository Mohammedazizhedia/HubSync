package com.bfbai.superhub.sync

import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun bothSidesMustConfirmExactFingerprintBeforeTrustIsPersisted() {
        val initiatorIdentity = identity()
        val responderIdentity = identity()
        val initiatorTrusted = mutableListOf<TrustedDeviceRecord>()
        val responderTrusted = mutableListOf<TrustedDeviceRecord>()
        val initiatorSessions = PairingHandshakeSessionRegistry({ 10_000L })
        val responderSessions = PairingHandshakeSessionRegistry({ 10_000L })
        val initiator = PairingTrustEnrollmentCoordinator(
            initiatorSessions, { initiatorTrusted += it; true }, { 11_000L }
        )
        val responder = PairingTrustEnrollmentCoordinator(
            responderSessions, { responderTrusted += it; true }, { 12_000L }
        )

        val invitation = initiator.createInvitation(initiatorIdentity)!!
        val response = responder.respondToInvitation(invitation, responderIdentity)!!
        val initiatorReview = initiator.inspectResponse(response)!!
        assertEquals(responderIdentity.fingerprint, initiatorReview.remoteIdentity.fingerprint)

        assertNull(
            initiator.approveInitiatorPeer(
                invitation.sessionId, "0".repeat(64), initiatorIdentity
            )
        )
        assertTrue(initiatorTrusted.isEmpty())
        assertEquals(1, initiatorSessions.pendingCount())

        val confirmation = initiator.approveInitiatorPeer(
            invitation.sessionId, responderIdentity.fingerprint, initiatorIdentity
        )!!
        assertEquals(responderIdentity.deviceId, initiatorTrusted.single().deviceId)

        val responderReview = responder.inspectConfirmation(invitation.sessionId, confirmation)!!
        assertEquals(initiatorIdentity.fingerprint, responderReview.remoteIdentity.fingerprint)
        assertFalse(
            responder.approveResponderPeer(
                invitation.sessionId, confirmation, "f".repeat(64)
            )
        )
        assertTrue(responderTrusted.isEmpty())
        assertEquals(1, responderSessions.pendingCount())

        assertTrue(
            responder.approveResponderPeer(
                invitation.sessionId, confirmation, initiatorIdentity.fingerprint
            )
        )
        assertEquals(initiatorIdentity.deviceId, responderTrusted.single().deviceId)
        assertTrue(initiatorSessions.isConsumed(invitation.sessionId))
        assertTrue(responderSessions.isConsumed(invitation.sessionId))
    }

    @Test
    fun failedTrustPersistenceDoesNotConsumeEitherPendingSession() {
        val initiatorIdentity = identity()
        val responderIdentity = identity()
        var allowInitiatorPersistence = false
        var allowResponderPersistence = false
        val initiatorSessions = PairingHandshakeSessionRegistry({ 20_000L })
        val responderSessions = PairingHandshakeSessionRegistry({ 20_000L })
        val initiator = PairingTrustEnrollmentCoordinator(
            initiatorSessions, { allowInitiatorPersistence }, { 21_000L }
        )
        val responder = PairingTrustEnrollmentCoordinator(
            responderSessions, { allowResponderPersistence }, { 22_000L }
        )

        val invitation = initiator.createInvitation(initiatorIdentity)!!
        val response = responder.respondToInvitation(invitation, responderIdentity)!!
        assertNotNull(initiator.inspectResponse(response))

        assertNull(
            initiator.approveInitiatorPeer(
                invitation.sessionId, responderIdentity.fingerprint, initiatorIdentity
            )
        )
        assertEquals(1, initiatorSessions.pendingCount())

        allowInitiatorPersistence = true
        val confirmation = initiator.approveInitiatorPeer(
            invitation.sessionId, responderIdentity.fingerprint, initiatorIdentity
        )!!
        assertNotNull(responder.inspectConfirmation(invitation.sessionId, confirmation))

        assertFalse(
            responder.approveResponderPeer(
                invitation.sessionId, confirmation, initiatorIdentity.fingerprint
            )
        )
        assertEquals(1, responderSessions.pendingCount())

        allowResponderPersistence = true
        assertTrue(
            responder.approveResponderPeer(
                invitation.sessionId, confirmation, initiatorIdentity.fingerprint
            )
        )
    }

    @Test
    fun wrongLocalInitiatorKeyCannotApproveAnotherInstallationsSession() {
        val initiatorIdentity = identity()
        val responderIdentity = identity()
        val impostorIdentity = identity()
        val sessions = PairingHandshakeSessionRegistry({ 30_000L })
        val coordinator = PairingTrustEnrollmentCoordinator(
            sessions, { true }, { 31_000L }
        )
        val invitation = coordinator.createInvitation(initiatorIdentity)!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responderIdentity)!!
        assertNotNull(coordinator.inspectResponse(response))

        assertNull(
            coordinator.approveInitiatorPeer(
                invitation.sessionId, responderIdentity.fingerprint, impostorIdentity
            )
        )
        assertEquals(1, sessions.pendingCount())
    }

    @Test
    fun mismatchedConfirmationCannotBeInspectedOrEnrolled() {
        val initiatorIdentity = identity()
        val responderIdentity = identity()
        val trusted = mutableListOf<TrustedDeviceRecord>()
        val sessions = PairingHandshakeSessionRegistry({ 40_000L })
        val coordinator = PairingTrustEnrollmentCoordinator(
            sessions, { trusted += it; true }, { 41_000L }
        )
        val invitation = PairingHandshakeProtocol.createInvitation(initiatorIdentity)!!
        val response = coordinator.respondToInvitation(invitation, responderIdentity)!!
        val altered = PairingHandshakeProtocol.createConfirmation(
            invitation,
            response,
            initiatorIdentity
        )!!.copy(challenge = ByteArray(32) { 7 })

        assertNull(coordinator.inspectConfirmation(invitation.sessionId, altered))
        assertFalse(
            coordinator.approveResponderPeer(
                invitation.sessionId, altered, initiatorIdentity.fingerprint
            )
        )
        assertTrue(trusted.isEmpty())
        assertEquals(1, sessions.pendingCount())
    }
}
