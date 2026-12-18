package com.bfbai.superhub.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PairingTrustEnrollmentCoordinatorTest {
    @Test
    fun neitherDeviceEnrollsBeforeDurableFinalAcknowledgement() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val resources = TestResources(context, suffix)
        try {
            val identityA = AndroidKeystoreDeviceIdentityStore(resources.identityAliasA).loadOrCreate()
            val identityB = AndroidKeystoreDeviceIdentityStore(resources.identityAliasB).loadOrCreate()
            assertNotNull(identityA)
            assertNotNull(identityB)
            val localA = PairingLocalIdentity.fromKeystore(identityA!!)
            val localB = PairingLocalIdentity.fromKeystore(identityB!!)

            val rosterA = TrustedDeviceStore(context, resources.rosterAliasA, resources.rosterFileA)
            val rosterB = TrustedDeviceStore(context, resources.rosterAliasB, resources.rosterFileB)
            val initiator = coordinator(context, resources.replayAliasA, resources.replayFileA, rosterA)
            val responder = coordinator(context, resources.replayAliasB, resources.replayFileB, rosterB)

            val invitation = initiator.createInvitation(localA)
            assertNotNull(invitation)
            val encodedInvitation = PairingHandshakeProtocol.encodeInvitation(invitation!!)
            val receivedInvitation = PairingHandshakeProtocol.decodeInvitation(encodedInvitation!!)
            assertNotNull(receivedInvitation)

            val response = responder.respondToInvitation(receivedInvitation!!, localB)
            assertNotNull(response)
            val receivedResponse = PairingHandshakeProtocol.decodeResponse(
                PairingHandshakeProtocol.encodeResponse(response!!)!!
            )
            assertNotNull(receivedResponse)

            val initiatorReview = initiator.inspectResponse(receivedResponse!!)
            assertNotNull(initiatorReview)
            assertTrue(rosterA.listTrusted().orEmpty().isEmpty())

            // Recreate the initiator coordinator after response receipt but before confirmation.
            val initiatorAfterRestart = PairingTrustEnrollmentCoordinator(PairingHandshakeSessionRegistry(), rosterA)
            val confirmation = initiatorAfterRestart.approveInitiatorPeer(
                invitation.sessionId,
                localB.fingerprint,
                localA
            )
            assertNotNull(confirmation)
            assertFalse(rosterA.isTrusted(localB.deviceId, localB.fingerprint))
            assertTrue(rosterA.listTrusted().orEmpty().isEmpty())

            val receivedConfirmation = PairingHandshakeProtocol.decodeConfirmation(
                PairingHandshakeProtocol.encodeConfirmation(confirmation!!)!!
            )
            assertNotNull(receivedConfirmation)
            val responderReview = responder.inspectConfirmation(
                invitation.sessionId,
                receivedConfirmation!!
            )
            assertNotNull(responderReview)
            assertTrue(rosterB.listTrusted().orEmpty().isEmpty())

            // Simulate process death on the responder after the verified confirmation
            // was durably attached to its pending transcript.
            val responderAfterRestart = PairingTrustEnrollmentCoordinator(PairingHandshakeSessionRegistry(), rosterB)
            val exactAck = responderAfterRestart.approveResponderPeer(
                invitation.sessionId, receivedConfirmation, localA.fingerprint, localB
            )
            assertNotNull(exactAck)
            val ackCode = exactAck ?: error("Responder did not produce a durable ACK")
            assertTrue(rosterB.isTrusted(localA.deviceId, localA.fingerprint))
            assertEquals(ackCode, responderAfterRestart.loadRetryableAcknowledgement(invitation.sessionId))

            // Simulate process death on the initiator before the ACK is delivered.
            val tamperedAck = ackCode.dropLast(1) + if (ackCode.last() == 'A') 'B' else 'A'
            assertFalse(initiatorAfterRestart.acceptApprovalAcknowledgement(invitation.sessionId, tamperedAck))
            assertTrue(initiatorAfterRestart.acceptApprovalAcknowledgement(invitation.sessionId, ackCode))
            assertTrue(rosterA.isTrusted(localB.deviceId, localB.fingerprint))
            assertTrue(rosterB.isTrusted(localA.deviceId, localA.fingerprint))
            assertTrue(initiatorAfterRestart.acceptApprovalAcknowledgement(invitation.sessionId, ackCode))
            assertTrue(rosterA.listTrusted()?.size == 1)
            assertTrue(rosterB.listTrusted()?.size == 1)
        } finally {
            resources.cleanup()
        }
    }

    @Test
    fun fingerprintMismatchNeverEnrollsEitherSide() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val suffix = System.nanoTime().toString()
        val resources = TestResources(context, suffix)
        try {
            val identityA = AndroidKeystoreDeviceIdentityStore(resources.identityAliasA).loadOrCreate()!!
            val identityB = AndroidKeystoreDeviceIdentityStore(resources.identityAliasB).loadOrCreate()!!
            val localA = PairingLocalIdentity.fromKeystore(identityA)
            val localB = PairingLocalIdentity.fromKeystore(identityB)
            val rosterA = TrustedDeviceStore(context, resources.rosterAliasA, resources.rosterFileA)
            val rosterB = TrustedDeviceStore(context, resources.rosterAliasB, resources.rosterFileB)
            val initiator = coordinator(context, resources.replayAliasA, resources.replayFileA, rosterA)
            val responder = coordinator(context, resources.replayAliasB, resources.replayFileB, rosterB)

            val invitation = initiator.createInvitation(localA)!!
            val response = responder.respondToInvitation(invitation, localB)!!
            assertNotNull(initiator.inspectResponse(response))
            assertTrue(
                initiator.approveInitiatorPeer(
                    invitation.sessionId,
                    "0".repeat(64),
                    localA
                ) == null
            )
            assertTrue(rosterA.listTrusted().orEmpty().isEmpty())
            assertTrue(rosterB.listTrusted().orEmpty().isEmpty())
            assertTrue(initiator.cancel(invitation.sessionId))
            assertTrue(responder.cancel(invitation.sessionId))
        } finally {
            resources.cleanup()
        }
    }

    private fun coordinator(
        context: android.content.Context,
        replayAlias: String,
        replayFile: String,
        roster: TrustedDeviceStore
    ): PairingTrustEnrollmentCoordinator {
        val journal = AndroidPairingSessionReplayJournal(context, replayAlias, replayFile)
        return PairingTrustEnrollmentCoordinator(
            PairingHandshakeSessionRegistry(replayJournal = journal),
            roster
        )
    }

    private class TestResources(
        private val context: android.content.Context,
        suffix: String
    ) {
        val identityAliasA = "hubsync.test.identity.a.$suffix"
        val identityAliasB = "hubsync.test.identity.b.$suffix"
        val rosterAliasA = "hubsync.test.roster.a.$suffix"
        val rosterAliasB = "hubsync.test.roster.b.$suffix"
        val replayAliasA = "hubsync.test.replay.a.$suffix"
        val replayAliasB = "hubsync.test.replay.b.$suffix"
        val rosterFileA = "hubsync_test_roster_a_$suffix.bin"
        val rosterFileB = "hubsync_test_roster_b_$suffix.bin"
        val replayFileA = "hubsync_test_replay_a_$suffix.bin"
        val replayFileB = "hubsync_test_replay_b_$suffix.bin"

        fun cleanup() {
            listOf(rosterFileA, rosterFileB, replayFileA, replayFileB).forEach { name ->
                val file = java.io.File(context.noBackupFilesDir, name)
                file.delete()
                java.io.File(file.path + ".bak").delete()
                java.io.File(file.path + ".new").delete()
            }
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            listOf(
                identityAliasA, identityAliasB, rosterAliasA, rosterAliasB, replayAliasA, replayAliasB
            ).forEach { alias ->
                if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
            }
        }
    }
}
