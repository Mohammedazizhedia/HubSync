package com.bfbai.superhub.sync

import android.content.Context

/**
 * Coordinates the human-gated trust transition around the HUBSYNC2 handshake.
 *
 * The caller must only pass a fingerprint after the user has compared the
 * displayed full fingerprint with the other installation over a trusted,
 * independent channel. Merely scanning/copying a pairing code is not that
 * independent comparison.
 *
 * This class is deliberately not wired to UI or transport activation yet.
 */
internal class PairingTrustEnrollmentCoordinator(
    private val sessions: PairingHandshakeSessionRegistry,
    private val approvePeer: (TrustedDeviceRecord) -> Boolean,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    /** Production adapter: persist approvals through the authenticated roster. */
    internal constructor(
        sessions: PairingHandshakeSessionRegistry,
        trustedDevices: TrustedDeviceStore,
        nowMillis: () -> Long = System::currentTimeMillis
    ) : this(sessions, trustedDevices::approvePeer, nowMillis)

    /** Production wiring: durable replay protection and authenticated peer roster. */
    internal constructor(
        context: Context,
        trustedDevices: TrustedDeviceStore,
        nowMillis: () -> Long = System::currentTimeMillis
    ) : this(
        PairingHandshakeSessionRegistry(
            nowMillis,
            replayJournal = AndroidPairingSessionReplayJournal(context)
        ),
        trustedDevices::approvePeer,
        nowMillis
    )

    @Synchronized
    fun cancel(sessionId: String): Boolean = sessions.cancel(sessionId)

    @Synchronized
    fun createInvitation(localInitiator: PairingLocalIdentity): PairingInvitation? {
        val invitation = PairingHandshakeProtocol.createInvitation(localInitiator) ?: return null
        return invitation.takeIf(sessions::registerInitiatorInvitation)
    }

    @Synchronized
    fun respondToInvitation(
        invitation: PairingInvitation,
        localResponder: PairingLocalIdentity
    ): PairingResponse? {
        if (!sessions.registerResponderInvitation(invitation, localResponder)) return null
        val response = PairingHandshakeProtocol.createResponse(invitation, localResponder)
        if (response == null || !sessions.acceptResponderResponse(response)) {
            sessions.cancel(invitation.sessionId)
            return null
        }
        return response
    }

    /** Verifies the response and returns the remote identity for fingerprint review. */
    @Synchronized
    fun inspectResponse(response: PairingResponse): PairingSessionTrustReview? {
        if (!sessions.acceptResponse(response)) return null
        return sessions.initiatorTrustReview(response.sessionId)
    }

    /**
     * Enrolls the responder only after the user confirms its exact fingerprint.
     * A null result means mismatch, failed persistence, invalid session, or signing failure.
     */
    @Synchronized
    fun approveInitiatorPeer(
        sessionId: String,
        independentlyConfirmedFingerprint: String,
        localInitiator: PairingLocalIdentity
    ): PairingConfirmation? {
        val review = sessions.initiatorTrustReview(sessionId) ?: return null
        val invitation = review.invitation
        val remote = review.remoteIdentity
        if (independentlyConfirmedFingerprint != remote.fingerprint ||
            localInitiator.deviceId != invitation.initiator.deviceId ||
            localInitiator.fingerprint != invitation.initiator.fingerprint ||
            !localInitiator.publicKeyEncoded.contentEquals(invitation.initiator.publicKeyEncoded)
        ) return null

        val confirmation = PairingHandshakeProtocol.createConfirmation(
            invitation, review.response, localInitiator
        ) ?: return null
        val approvedAt = nowMillis().takeIf { it > 0L } ?: return null
        val record = TrustedDeviceRecord(
            remote.deviceId, remote.fingerprint,
            remote.publicKeyEncoded.copyOf(), approvedAt
        )
        if (!sessions.completeInitiator(confirmation) { approvePeer(record) }) return null
        return confirmation
    }

    /** Verifies the initiator's signed confirmation before showing its fingerprint for review. */
    @Synchronized
    fun inspectConfirmation(
        sessionId: String,
        confirmation: PairingConfirmation
    ): PairingSessionTrustReview? {
        if (confirmation.sessionId != sessionId ||
            !sessions.verifyResponderConfirmation(confirmation)
        ) return null
        return sessions.responderTrustReview(sessionId)
    }

    /**
     * Enrolls the initiator only after the responder user independently confirms
     * the initiator fingerprint. Trust persistence must succeed before consuming
     * the pending responder session.
     */
    @Synchronized
    fun approveResponderPeer(
        sessionId: String,
        confirmation: PairingConfirmation,
        independentlyConfirmedFingerprint: String
    ): Boolean {
        val review = sessions.responderTrustReview(sessionId) ?: return false
        val remote = review.remoteIdentity
        if (confirmation.sessionId != sessionId ||
            independentlyConfirmedFingerprint != remote.fingerprint ||
            !sessions.verifyResponderConfirmation(confirmation)
        ) return false

        val approvedAt = nowMillis().takeIf { it > 0L } ?: return false
        val record = TrustedDeviceRecord(
            remote.deviceId, remote.fingerprint,
            remote.publicKeyEncoded.copyOf(), approvedAt
        )
        return sessions.completeResponder(confirmation) { approvePeer(record) }
    }
}
