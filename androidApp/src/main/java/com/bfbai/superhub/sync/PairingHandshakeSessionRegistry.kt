package com.bfbai.superhub.sync

/**
 * Process-local, bounded state machine for one-time HUBSYNC2 handshakes.
 *
 * Pending sessions deliberately do not survive process death: after a restart,
 * both sides must start a fresh invitation. Durable trust is stored separately.
 */
internal data class PairingSessionTrustReview(
    val invitation: PairingInvitation,
    val response: PairingResponse,
    val remoteIdentity: PairingPeerIdentity
)

internal class PairingHandshakeSessionRegistry(
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val sessionTtlMillis: Long = DEFAULT_SESSION_TTL_MILLIS,
    private val replayJournal: PairingSessionReplayJournal? = null
) {
    private enum class Role { INITIATOR, RESPONDER }
    private enum class Phase { WAITING_FOR_RESPONSE, WAITING_FOR_CONFIRMATION }

    private data class Pending(
        val invitation: PairingInvitation,
        val role: Role,
        val createdAtMillis: Long,
        var phase: Phase,
        val expectedResponder: PairingPeerIdentity? = null,
        var response: PairingResponse? = null
    )

    private val pending = LinkedHashMap<String, Pending>()
    private val consumed = LinkedHashSet<String>()
    private var replayReady = true

    init {
        require(sessionTtlMillis in 1_000L..MAX_SESSION_TTL_MILLIS)
        val journal = replayJournal
        if (journal != null) {
            val restored = runCatching { journal.loadSeenSessionIds() }.getOrNull()
            if (restored == null || restored.size > MAX_CONSUMED_SESSIONS ||
                restored.any { !isValidSessionId(it) }
            ) {
                replayReady = false
            } else {
                consumed.addAll(restored)
            }
        }
    }

    @Synchronized
    fun registerInitiatorInvitation(invitation: PairingInvitation): Boolean =
        register(invitation, Role.INITIATOR, Phase.WAITING_FOR_RESPONSE)

    @Synchronized
    fun registerResponderInvitation(
        invitation: PairingInvitation,
        localResponder: PairingLocalIdentity
    ): Boolean =
        register(
            invitation, Role.RESPONDER, Phase.WAITING_FOR_CONFIRMATION,
            localResponder.let {
                PairingPeerIdentity(it.deviceId, it.fingerprint, it.publicKeyEncoded.copyOf())
            }
        )

    @Synchronized
    fun acceptResponse(response: PairingResponse): Boolean {
        purgeExpired()
        val entry = pending[response.sessionId] ?: return false
        if (entry.role != Role.INITIATOR || entry.phase != Phase.WAITING_FOR_RESPONSE ||
            !PairingHandshakeProtocol.verifyResponse(entry.invitation, response)
        ) return false
        entry.response = response.copy(
            challenge = response.challenge.copyOf(),
            responder = response.responder.copy(publicKeyEncoded = response.responder.publicKeyEncoded.copyOf()),
            signature = response.signature.copyOf()
        )
        entry.phase = Phase.WAITING_FOR_CONFIRMATION
        return true
    }

    @Synchronized
    fun acceptResponderResponse(response: PairingResponse): Boolean {
        purgeExpired()
        val entry = pending[response.sessionId] ?: return false
        val expected = entry.expectedResponder ?: return false
        if (entry.role != Role.RESPONDER || entry.phase != Phase.WAITING_FOR_CONFIRMATION ||
            response.responder.deviceId != expected.deviceId ||
            response.responder.fingerprint != expected.fingerprint ||
            !response.responder.publicKeyEncoded.contentEquals(expected.publicKeyEncoded) ||
            !PairingHandshakeProtocol.verifyResponse(entry.invitation, response)
        ) return false
        if (entry.response != null) return false
        entry.response = response.copy(
            challenge = response.challenge.copyOf(),
            responder = response.responder.copy(publicKeyEncoded = response.responder.publicKeyEncoded.copyOf()),
            signature = response.signature.copyOf()
        )
        return true
    }

    @Synchronized
    fun initiatorTrustReview(sessionId: String): PairingSessionTrustReview? {
        purgeExpired()
        val entry = pending[sessionId] ?: return null
        if (entry.role != Role.INITIATOR || entry.phase != Phase.WAITING_FOR_CONFIRMATION) return null
        val response = entry.response ?: return null
        return snapshotReview(entry.invitation, response, response.responder)
    }

    @Synchronized
    fun responderTrustReview(sessionId: String): PairingSessionTrustReview? {
        purgeExpired()
        val entry = pending[sessionId] ?: return null
        if (entry.role != Role.RESPONDER || entry.phase != Phase.WAITING_FOR_CONFIRMATION) return null
        val response = entry.response ?: return null
        return snapshotReview(entry.invitation, response, entry.invitation.initiator)
    }

    @Synchronized
    fun verifyResponderConfirmation(confirmation: PairingConfirmation): Boolean {
        purgeExpired()
        val entry = pending[confirmation.sessionId] ?: return false
        if (entry.role != Role.RESPONDER || entry.phase != Phase.WAITING_FOR_CONFIRMATION) return false
        val response = entry.response ?: return false
        return PairingHandshakeProtocol.verifyConfirmation(entry.invitation, response, confirmation)
    }

    @Synchronized
    fun acceptConfirmation(confirmation: PairingConfirmation): Boolean =
        completeResponder(confirmation)

    @Synchronized
    fun completeResponder(
        confirmation: PairingConfirmation,
        persistTrustBeforeConsume: () -> Boolean = { true }
    ): Boolean {
        purgeExpired()
        val sessionId = confirmation.sessionId
        val entry = pending[sessionId] ?: return false
        if (entry.role != Role.RESPONDER || entry.response == null ||
            !PairingHandshakeProtocol.verifyConfirmation(entry.invitation, entry.response!!, confirmation)
        ) return false
        if (!persistTrustBeforeConsume()) return false
        pending.remove(sessionId)
        rememberConsumed(sessionId)
        return true
    }

    private fun snapshotReview(
        invitation: PairingInvitation,
        response: PairingResponse,
        remote: PairingPeerIdentity
    ) = PairingSessionTrustReview(
        invitation.copy(
            challenge = invitation.challenge.copyOf(),
            initiator = invitation.initiator.copy(publicKeyEncoded = invitation.initiator.publicKeyEncoded.copyOf())
        ),
        response.copy(
            challenge = response.challenge.copyOf(),
            responder = response.responder.copy(publicKeyEncoded = response.responder.publicKeyEncoded.copyOf()),
            signature = response.signature.copyOf()
        ),
        remote.copy(publicKeyEncoded = remote.publicKeyEncoded.copyOf())
    )

    /** Call after the initiator has created and safely handed off its confirmation. */
    @Synchronized
    fun completeInitiator(
        confirmation: PairingConfirmation,
        persistTrustBeforeConsume: () -> Boolean = { true }
    ): Boolean {
        purgeExpired()
        val sessionId = confirmation.sessionId
        val entry = pending[sessionId] ?: return false
        val response = entry.response ?: return false
        if (entry.role != Role.INITIATOR || entry.phase != Phase.WAITING_FOR_CONFIRMATION ||
            !PairingHandshakeProtocol.verifyConfirmation(entry.invitation, response, confirmation)
        ) return false
        if (!persistTrustBeforeConsume()) return false
        pending.remove(sessionId)
        rememberConsumed(sessionId)
        return true
    }

    @Synchronized
    fun cancel(sessionId: String): Boolean {
        val removed = pending.remove(sessionId) != null
        if (removed) rememberConsumed(sessionId)
        return removed
    }

    @Synchronized
    fun isConsumed(sessionId: String): Boolean {
        purgeExpired()
        return sessionId in consumed
    }

    @Synchronized
    fun pendingCount(): Int {
        purgeExpired()
        return pending.size
    }

    private fun register(
        invitation: PairingInvitation,
        role: Role,
        phase: Phase,
        expectedResponder: PairingPeerIdentity? = null
    ): Boolean {
        purgeExpired()
        if (!replayReady || PairingHandshakeProtocol.encodeInvitation(invitation) == null ||
            invitation.sessionId in consumed || invitation.sessionId in pending ||
            pending.size >= MAX_PENDING_SESSIONS
        ) return false
        val now = nowMillis()
        if (now <= 0L) return false
        // Persist before accepting the invitation. The journal tracks IDs that
        // have ever entered a handshake; the in-memory consumed set remains
        // reserved for completed, cancelled, or expired sessions.
        val journal = replayJournal
        if (journal != null && !runCatching { journal.recordSeenSessionId(invitation.sessionId) }.getOrDefault(false)) {
            replayReady = false
            return false
        }

        // The protocol models contain mutable ByteArrays. Snapshot every byte
        // array at the registry boundary so callers cannot rewrite a live
        // session's challenge or public-key identity after registration.
        val invitationSnapshot = invitation.copy(
            challenge = invitation.challenge.copyOf(),
            initiator = invitation.initiator.copy(
                publicKeyEncoded = invitation.initiator.publicKeyEncoded.copyOf()
            )
        )
        val responderSnapshot = expectedResponder?.copy(
            publicKeyEncoded = expectedResponder.publicKeyEncoded.copyOf()
        )
        pending[invitation.sessionId] = Pending(
            invitationSnapshot, role, now, phase, responderSnapshot
        )
        return true
    }

    private fun purgeExpired() {
        val now = nowMillis()
        val expired = pending.filterValues { entry ->
            now < entry.createdAtMillis || now - entry.createdAtMillis >= sessionTtlMillis
        }.keys.toList()
        expired.forEach { sessionId ->
            pending.remove(sessionId)
            rememberConsumed(sessionId)
        }
    }

    private fun isValidSessionId(value: String): Boolean =
        value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun rememberConsumed(sessionId: String) {
        consumed.remove(sessionId)
        consumed.add(sessionId)
        while (consumed.size > MAX_CONSUMED_SESSIONS) {
            val oldest = consumed.iterator().next()
            consumed.remove(oldest)
        }
    }

    private companion object {
        const val MAX_PENDING_SESSIONS = 32
        const val MAX_CONSUMED_SESSIONS = 256
        const val DEFAULT_SESSION_TTL_MILLIS = 5 * 60 * 1000L
        const val MAX_SESSION_TTL_MILLIS = 15 * 60 * 1000L
    }
}
