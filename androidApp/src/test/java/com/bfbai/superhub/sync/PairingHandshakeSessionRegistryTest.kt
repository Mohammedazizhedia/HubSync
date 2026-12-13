package com.bfbai.superhub.sync

import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingHandshakeSessionRegistryTest {
    private class FakeReplayJournal : PairingSessionReplayJournal {
        val ids = LinkedHashSet<String>()
        var loadFails = false
        var writeFails = false
        override fun loadSeenSessionIds(): Set<String>? = if (loadFails) null else ids.toSet()
        override fun recordSeenSessionId(sessionId: String): Boolean {
            if (writeFails || !ids.add(sessionId)) return false
            while (ids.size > 256) ids.remove(ids.first())
            return true
        }
    }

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

    private data class Fixture(val invitation: PairingInvitation, val initiator: PairingLocalIdentity, val responder: PairingLocalIdentity, val response: PairingResponse, val confirmation: PairingConfirmation)

    private fun exchange(): Fixture {
        val initiator = identity()
        val responder = identity()
        val invitation = PairingHandshakeProtocol.createInvitation(initiator)!!
        val response = PairingHandshakeProtocol.createResponse(invitation, responder)!!
        val confirmation = PairingHandshakeProtocol.createConfirmation(invitation, response, initiator)!!
        return Fixture(invitation, initiator, responder, response, confirmation)
    }

    @Test
    fun initiatorAndResponderConsumeSessionOnlyAfterCorrectSequence() {
        val fixture = exchange()
        val invitation = fixture.invitation
        val response = fixture.response
        val confirmation = fixture.confirmation
        var now = 1_000L
        val initiator = PairingHandshakeSessionRegistry({ now })
        val responder = PairingHandshakeSessionRegistry({ now })

        assertTrue(initiator.registerInitiatorInvitation(invitation))
        assertTrue(responder.registerResponderInvitation(invitation, fixture.responder))
        assertFalse(responder.acceptConfirmation(confirmation))
        val impostor = identity()
        val impostorResponse = PairingHandshakeProtocol.createResponse(invitation, impostor)!!
        assertFalse(responder.acceptResponderResponse(impostorResponse))
        assertTrue(initiator.acceptResponse(response))
        assertTrue(responder.acceptResponderResponse(response))
        assertTrue(responder.acceptConfirmation(confirmation))
        assertTrue(initiator.completeInitiator(confirmation))

        assertTrue(initiator.isConsumed(invitation.sessionId))
        assertTrue(responder.isConsumed(invitation.sessionId))
        assertFalse(initiator.acceptResponse(response))
        assertFalse(responder.acceptConfirmation(confirmation))
        assertEquals(0, initiator.pendingCount())
        assertEquals(0, responder.pendingCount())
    }

    @Test
    fun snapshotsMutableInvitationBytesAtRegistration() {
        val fixture = exchange()
        val invitation = fixture.invitation
        val response = fixture.response
        val registry = PairingHandshakeSessionRegistry({ 1_500L })

        assertTrue(registry.registerInitiatorInvitation(invitation))

        // Mutating caller-owned arrays after registration must not rewrite
        // the challenge or initiator key retained by the pending session.
        invitation.challenge.fill(0)
        invitation.initiator.publicKeyEncoded.fill(0)

        assertTrue(registry.acceptResponse(response))
        assertTrue(registry.completeInitiator(fixture.confirmation))
    }

    @Test
    fun snapshotsExpectedResponderKeyAtRegistration() {
        val fixture = exchange()
        val invitation = fixture.invitation
        val responderIdentity = fixture.responder
        val response = fixture.response
        val registry = PairingHandshakeSessionRegistry({ 1_600L })

        assertTrue(registry.registerResponderInvitation(invitation, responderIdentity))
        responderIdentity.publicKeyEncoded.fill(0)

        assertTrue(registry.acceptResponderResponse(response))
        assertTrue(registry.acceptConfirmation(fixture.confirmation))
    }

    @Test
    fun rejectsDuplicateSessionsWrongRolesAndModifiedResponses() {
        val fixture = exchange()
        val invitation = fixture.invitation
        val response = fixture.response
        val registry = PairingHandshakeSessionRegistry({ 2_000L })
        assertTrue(registry.registerInitiatorInvitation(invitation))
        assertFalse(registry.registerInitiatorInvitation(invitation))
        assertFalse(registry.registerResponderInvitation(invitation, fixture.responder))
        assertFalse(registry.acceptResponse(response.copy(sessionId = "0000000000000000")))
        assertTrue(registry.acceptResponse(response))
        assertFalse(registry.acceptResponse(response))
        assertTrue(registry.completeInitiator(invitation.sessionId))
        assertFalse(registry.registerInitiatorInvitation(invitation))
    }

    @Test
    fun expiresPendingSessionsAndMarksThemConsumed() {
        val invitation = exchange().invitation
        var now = 10_000L
        val registry = PairingHandshakeSessionRegistry({ now }, sessionTtlMillis = 5_000L)
        assertTrue(registry.registerInitiatorInvitation(invitation))
        now += 5_000L
        assertEquals(0, registry.pendingCount())
        assertTrue(registry.isConsumed(invitation.sessionId))
        assertFalse(registry.registerInitiatorInvitation(invitation))
    }

    @Test
    fun enforcesPendingSessionCapacity() {
        var now = 20_000L
        val registry = PairingHandshakeSessionRegistry({ now })
        repeat(32) {
            val invitation = PairingHandshakeProtocol.createInvitation(identity())!!
            assertTrue(registry.registerInitiatorInvitation(invitation))
            now++
        }
        val overflow = PairingHandshakeProtocol.createInvitation(identity())!!
        assertFalse(registry.registerInitiatorInvitation(overflow))
        assertEquals(32, registry.pendingCount())
    }

    @Test
    fun cancellationConsumesSessionAndPreventsReuse() {
        val invitation = exchange().invitation
        val registry = PairingHandshakeSessionRegistry({ 30_000L })
        assertTrue(registry.registerInitiatorInvitation(invitation))
        assertTrue(registry.cancel(invitation.sessionId))
        assertTrue(registry.isConsumed(invitation.sessionId))
        assertFalse(registry.cancel(invitation.sessionId))
        assertFalse(registry.registerInitiatorInvitation(invitation))
    }
}
