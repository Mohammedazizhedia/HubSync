package com.bfbai.superhub.sync

import android.content.Context

/**
 * Human-gated HUBSYNC2 enrollment. Confirmed trust is committed only after the
 * responder has persisted its signed ACK, and the initiator has verified it.
 * Transport activation remains a separate, deliberately unwired gate.
 */
internal class PairingTrustEnrollmentCoordinator(
    private val sessions: PairingHandshakeSessionRegistry,
    private val approvePeer: (TrustedDeviceRecord) -> Boolean,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val pairingState: AtomicPairingStateRepository? = null
) {
    internal constructor(
        sessions: PairingHandshakeSessionRegistry,
        trustedDevices: TrustedDeviceStore,
        nowMillis: () -> Long = System::currentTimeMillis
    ) : this(sessions, trustedDevices::approvePeer, nowMillis, trustedDevices.stateRepository())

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
        nowMillis,
        trustedDevices.stateRepository()
    )

    @Synchronized
    fun cancel(sessionId: String): Boolean {
        val memoryRemoved = sessions.cancel(sessionId)
        val durableRemoved = pairingState?.cancelOrExpirePending(sessionId) == true
        return memoryRemoved || durableRemoved
    }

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
        val state = pairingState ?: return null
        if (!sessions.registerResponderInvitation(invitation, localResponder)) return null
        val response = PairingHandshakeProtocol.createResponse(invitation, localResponder)
        val invitationCode = PairingHandshakeProtocol.encodeInvitation(invitation)
        val responseCode = response?.let(PairingHandshakeProtocol::encodeResponse)
        if (response == null || !sessions.acceptResponderResponse(response) ||
            invitationCode == null || responseCode == null ||
            !state.saveResponderPending(invitation.sessionId, invitationCode, responseCode)
        ) {
            sessions.cancel(invitation.sessionId)
            return null
        }
        return response
    }

    @Synchronized
    fun inspectResponse(response: PairingResponse): PairingSessionTrustReview? {
        val state = pairingState ?: return null
        if (!sessions.acceptResponse(response)) return null
        val review = sessions.initiatorTrustReview(response.sessionId) ?: return null
        val invitationCode = PairingHandshakeProtocol.encodeInvitation(review.invitation) ?: return null
        val responseCode = PairingHandshakeProtocol.encodeResponse(review.response) ?: return null
        if (!state.saveInitiatorPending(response.sessionId, invitationCode, responseCode, PENDING_CONFIRMATION_MARKER)) return null
        return review
    }

    /** Saves the exact transcript before returning the signed confirmation to transport. */
    @Synchronized
    fun approveInitiatorPeer(
        sessionId: String,
        independentlyConfirmedFingerprint: String,
        localInitiator: PairingLocalIdentity
    ): PairingConfirmation? {
        val state = pairingState ?: return null
        val review = sessions.initiatorTrustReview(sessionId) ?: run {
            val pending = state.loadInitiatorPending(sessionId) ?: return null
            val invitation = PairingHandshakeProtocol.decodeInvitation(pending.invitationCode) ?: return null
            val response = PairingHandshakeProtocol.decodeResponse(pending.responseCode) ?: return null
            PairingSessionTrustReview(invitation, response,
                response.responder.copy(publicKeyEncoded = response.responder.publicKeyEncoded.copyOf()))
        }
        val invitation = review.invitation
        val remote = review.remoteIdentity
        if (independentlyConfirmedFingerprint != remote.fingerprint ||
            localInitiator.deviceId != invitation.initiator.deviceId ||
            localInitiator.fingerprint != invitation.initiator.fingerprint ||
            !localInitiator.publicKeyEncoded.contentEquals(invitation.initiator.publicKeyEncoded)
        ) return null

        val persisted = state.loadInitiatorPending(sessionId) ?: return null
        if (persisted.confirmationCode != PENDING_CONFIRMATION_MARKER) {
            val existing = PairingHandshakeProtocol.decodeConfirmation(persisted.confirmationCode) ?: return null
            return existing.takeIf { PairingHandshakeProtocol.verifyConfirmation(invitation, review.response, it) }
        }
        val confirmation = PairingHandshakeProtocol.createConfirmation(
            invitation, review.response, localInitiator
        ) ?: return null
        val confirmationCode = PairingHandshakeProtocol.encodeConfirmation(confirmation) ?: return null
        if (!state.updatePendingConfirmation(sessionId, confirmationCode)) return null
        return confirmation
    }

    /**
     * Verifies and durably attaches the initiator confirmation. If process memory
     * was lost, the authenticated saved invitation/response are used to rebuild review.
     */
    @Synchronized
    fun inspectConfirmation(
        sessionId: String,
        confirmation: PairingConfirmation
    ): PairingSessionTrustReview? {
        if (confirmation.sessionId != sessionId) return null
        val state = pairingState ?: return null
        val inMemoryReview = sessions.responderTrustReview(sessionId)
        val review = if (inMemoryReview != null &&
            sessions.verifyResponderConfirmation(confirmation)
        ) {
            inMemoryReview
        } else {
            val pending = state.loadInitiatorPending(sessionId) ?: return null
            val invitation = PairingHandshakeProtocol.decodeInvitation(pending.invitationCode) ?: return null
            val response = PairingHandshakeProtocol.decodeResponse(pending.responseCode) ?: return null
            if (!PairingHandshakeProtocol.verifyConfirmation(invitation, response, confirmation)) return null
            PairingSessionTrustReview(
                invitation, response,
                invitation.initiator.copy(publicKeyEncoded = invitation.initiator.publicKeyEncoded.copyOf())
            )
        }
        val confirmationCode = PairingHandshakeProtocol.encodeConfirmation(confirmation) ?: return null
        if (!state.updatePendingConfirmation(sessionId, confirmationCode)) return null
        return review
    }

    private companion object { const val PENDING_CONFIRMATION_MARKER = "HUBSYNC2:WAITING_CONFIRMATION" }

    /** Compatibility overload intentionally fails closed: signing requires local responder identity. */
    @Synchronized
    fun approveResponderPeer(
        sessionId: String,
        confirmation: PairingConfirmation,
        independentlyConfirmedFingerprint: String
    ): Boolean = false

    /**
     * Responder approval: validates the persisted transcript, signs the final ACK,
     * then atomically stores the confirmed peer and exact ACK before returning it.
     */
    @Synchronized
    fun approveResponderPeer(
        sessionId: String,
        confirmation: PairingConfirmation,
        independentlyConfirmedFingerprint: String,
        localResponder: PairingLocalIdentity
    ): String? {
        val state = pairingState ?: return null
        val pending = state.loadInitiatorPending(sessionId) ?: return null
        val invitation = PairingHandshakeProtocol.decodeInvitation(pending.invitationCode) ?: return null
        val response = PairingHandshakeProtocol.decodeResponse(pending.responseCode) ?: return null
        val storedConfirmation = PairingHandshakeProtocol.decodeConfirmation(pending.confirmationCode) ?: return null
        val remote = invitation.initiator
        if (confirmation.sessionId != sessionId ||
            PairingHandshakeProtocol.encodeConfirmation(confirmation) !=
                PairingHandshakeProtocol.encodeConfirmation(storedConfirmation) ||
            independentlyConfirmedFingerprint != remote.fingerprint ||
            !PairingHandshakeProtocol.verifyConfirmation(invitation, response, confirmation) ||
            localResponder.deviceId != response.responder.deviceId ||
            localResponder.fingerprint != response.responder.fingerprint ||
            !localResponder.publicKeyEncoded.contentEquals(response.responder.publicKeyEncoded)
        ) return null

        val acknowledgement = PairingApprovalAcknowledgementProtocol.create(
            invitation, response, confirmation, localResponder
        ) ?: return null
        val acknowledgementCode = PairingApprovalAcknowledgementProtocol.encode(acknowledgement) ?: return null
        val peer = TrustedDeviceRecord(
            remote.deviceId, remote.fingerprint, remote.publicKeyEncoded.copyOf(), nowMillis()
        )
        if (peer.approvedAtMillis <= 0L ||
            !state.approveResponderAndStoreAck(sessionId, peer, acknowledgementCode)
        ) return null
        sessions.completeResponder(confirmation)
        return acknowledgementCode
    }

    /** Initiator trusts the responder only after verifying the exact signed ACK. */
    @Synchronized
    fun acceptApprovalAcknowledgement(sessionId: String, acknowledgementCode: String): Boolean {
        val state = pairingState ?: return false
        val pending = state.loadInitiatorPending(sessionId)
            ?: return state.loadResponderAck(sessionId) == acknowledgementCode
        val invitation = PairingHandshakeProtocol.decodeInvitation(pending.invitationCode) ?: return false
        val response = PairingHandshakeProtocol.decodeResponse(pending.responseCode) ?: return false
        val confirmation = PairingHandshakeProtocol.decodeConfirmation(pending.confirmationCode) ?: return false
        val acknowledgement = PairingApprovalAcknowledgementProtocol.decode(acknowledgementCode) ?: return false
        if (acknowledgement.sessionId != sessionId ||
            !PairingApprovalAcknowledgementProtocol.verify(invitation, response, confirmation, acknowledgement)
        ) return false
        val remote = response.responder
        val peer = TrustedDeviceRecord(
            remote.deviceId, remote.fingerprint, remote.publicKeyEncoded.copyOf(), nowMillis()
        )
        if (peer.approvedAtMillis <= 0L ||
            !state.promoteInitiatorAfterAck(sessionId, peer, acknowledgementCode)
        ) return false
        runCatching { sessions.completeInitiator(confirmation) }
        return true
    }

    /** Returns the exact responder ACK for a retry after process/network interruption. */
    fun loadRetryableAcknowledgement(sessionId: String): String? =
        pairingState?.loadResponderAck(sessionId)

    /** Creates a signed receipt only after the exact ACK is durably present on the initiator. */
    @Synchronized
    fun createAcknowledgementDeliveryReceipt(
        sessionId: String,
        exactAcknowledgementCode: String,
        localInitiator: PairingLocalIdentity
    ): String? {
        val state = pairingState ?: return null
        if (state.loadResponderAck(sessionId) != exactAcknowledgementCode) return null
        val acknowledgement = PairingApprovalAcknowledgementProtocol.decode(exactAcknowledgementCode) ?: return null
        if (acknowledgement.sessionId != sessionId ||
            acknowledgement.initiatorDeviceId != localInitiator.deviceId ||
            acknowledgement.initiatorFingerprint != localInitiator.fingerprint
        ) return null
        val receipt = PairingAcknowledgementReceiptProtocol.create(exactAcknowledgementCode, localInitiator)
            ?: return null
        return PairingAcknowledgementReceiptProtocol.encode(receipt)
    }

    /** Removes the responder's retryable ACK only after verifying the initiator's signed receipt. */
    @Synchronized
    fun acceptAcknowledgementDeliveryReceipt(
        sessionId: String,
        receiptCode: String
    ): Boolean {
        val state = pairingState ?: return false
        val exactAck = state.loadResponderAck(sessionId) ?: return false
        val receipt = PairingAcknowledgementReceiptProtocol.decode(receiptCode) ?: return false
        if (receipt.sessionId != sessionId) return false
        val acknowledgement = PairingApprovalAcknowledgementProtocol.decode(exactAck) ?: return false
        val initiator = state.listTrusted()?.firstOrNull {
            it.deviceId == acknowledgement.initiatorDeviceId &&
                it.fingerprint == acknowledgement.initiatorFingerprint
        } ?: return false
        if (!PairingAcknowledgementReceiptProtocol.verify(exactAck, receipt, initiator)) return false
        return state.removeResponderAckAfterReceipt(sessionId, exactAck)
    }
}
