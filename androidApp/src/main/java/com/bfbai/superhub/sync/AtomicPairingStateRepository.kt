package com.bfbai.superhub.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/**
 * Single authenticated transaction boundary for confirmed peers and pairing retry state.
 *
 * It deliberately uses the existing HSTRUST1 file and Keystore alias. HSTRUST1 is read
 * without modification; the first successful state mutation atomically upgrades the
 * envelope to HSTRUST2 while preserving every validated legacy peer.
 *
 * This repository is not transport wiring. Callers must still verify protocol signatures
 * and out-of-band fingerprint approval before invoking approval/promotion operations.
 */
internal class AtomicPairingStateRepository(
    context: Context,
    private val macAlias: String = DEFAULT_MAC_ALIAS,
    fileName: String = DEFAULT_FILE_NAME
) {
    private val atomicFile = AtomicFile(File(context.noBackupFilesDir, fileName))

    internal data class PendingInitiator(
        val sessionId: String,
        val invitationCode: String,
        val responseCode: String,
        val confirmationCode: String
    )

    internal data class StateSnapshot(
        val confirmedPeers: List<TrustedDeviceRecord>,
        val pendingInitiators: List<PendingInitiator>,
        val responderAcks: Map<String, String>
    )

    fun listTrusted(): List<TrustedDeviceRecord>? = synchronized(LOCK) {
        readState()?.confirmedPeers?.map(::copyRecord)
    }

    fun isTrusted(deviceId: String, fingerprint: String): Boolean = synchronized(LOCK) {
        if (!validDeviceId(deviceId) || !validFingerprint(fingerprint)) return@synchronized false
        readState()?.confirmedPeers?.any {
            it.deviceId == deviceId && it.fingerprint == fingerprint
        } == true
    }

    fun saveInitiatorPending(
        sessionId: String,
        invitationCode: String,
        responseCode: String,
        confirmationCode: String
    ): Boolean = synchronized(LOCK) {
        if (!validSessionId(sessionId) || !validCode(invitationCode) ||
            !validCode(responseCode) || !validCode(confirmationCode)
        ) return@synchronized false
        val state = readStateForMutation() ?: return@synchronized false
        val candidate = PendingInitiator(sessionId, invitationCode, responseCode, confirmationCode)
        val existing = state.pendingInitiators.firstOrNull { it.sessionId == sessionId }
        if (existing != null) return@synchronized existing == candidate
        if (state.pendingInitiators.size >= MAX_PENDING) return@synchronized false
        writeState(state.copy(pendingInitiators = state.pendingInitiators + candidate))
    }

    /** Persists responder invitation/response before the response is handed to transport. */
    fun saveResponderPending(sessionId: String, invitationCode: String, responseCode: String): Boolean =
        saveInitiatorPending(sessionId, invitationCode, responseCode, RESPONDER_PENDING_MARKER)

    /** Attaches the verified initiator confirmation to the previously saved responder transcript. */
    fun updatePendingConfirmation(sessionId: String, confirmationCode: String): Boolean = synchronized(LOCK) {
        if (!validSessionId(sessionId) || !validCode(confirmationCode)) return@synchronized false
        val state = readStateForMutation() ?: return@synchronized false
        val pending = state.pendingInitiators.firstOrNull { it.sessionId == sessionId } ?: return@synchronized false
        if (pending.confirmationCode == confirmationCode) return@synchronized true
        if (pending.confirmationCode != RESPONDER_PENDING_MARKER) return@synchronized false
        writeState(state.copy(pendingInitiators = state.pendingInitiators.map {
            if (it.sessionId == sessionId) it.copy(confirmationCode = confirmationCode) else it
        }))
    }

    /** Restores the exact initiator transcript after process death for ACK verification. */
    fun loadInitiatorPending(sessionId: String): PendingInitiator? = synchronized(LOCK) {
        if (!validSessionId(sessionId)) return@synchronized null
        readState()?.pendingInitiators?.firstOrNull { it.sessionId == sessionId }
    }

    /** Compatibility operation for explicit, already-approved peer enrollment. */
    fun approvePeer(peerRecord: TrustedDeviceRecord): Boolean = synchronized(LOCK) {
        val peer = copyRecord(peerRecord)
        if (!validRecord(peer)) return@synchronized false
        val state = readStateForMutation() ?: return@synchronized false
        val existing = state.confirmedPeers.firstOrNull { it.deviceId == peer.deviceId }
        if (existing != null) return@synchronized samePeer(existing, peer)
        if (state.confirmedPeers.size >= MAX_PEERS) return@synchronized false
        writeState(state.copy(confirmedPeers = state.confirmedPeers + peer))
    }

    /** Removes a confirmed peer without touching pending handshakes or ACK history. */
    fun revokePeer(deviceId: String): Boolean = synchronized(LOCK) {
        if (!validDeviceId(deviceId)) return@synchronized false
        val state = readStateForMutation() ?: return@synchronized false
        if (state.confirmedPeers.none { it.deviceId == deviceId }) return@synchronized true
        writeState(state.copy(confirmedPeers = state.confirmedPeers.filterNot { it.deviceId == deviceId }))
    }

    /**
     * Responder-side commit: peer trust and the exact retryable ACK enter the same
     * AtomicFile transaction. An identical retry is idempotent; conflicting retries fail.
     */
    fun approveResponderAndStoreAck(
        sessionId: String,
        peerRecord: TrustedDeviceRecord,
        exactAckCode: String
    ): Boolean = synchronized(LOCK) {
        val peer = copyRecord(peerRecord)
        if (!validSessionId(sessionId) || !validRecord(peer) || !validCode(exactAckCode)) {
            return@synchronized false
        }
        val state = readStateForMutation() ?: return@synchronized false
        val existingAck = state.responderAcks[sessionId]
        val existingPeer = state.confirmedPeers.firstOrNull { it.deviceId == peer.deviceId }
        if (existingAck != null || existingPeer != null) {
            return@synchronized existingAck == exactAckCode && existingPeer?.let { samePeer(it, peer) } == true
        }
        val responderPending = state.pendingInitiators.firstOrNull { it.sessionId == sessionId }
            ?: return@synchronized false
        if (responderPending.confirmationCode == RESPONDER_PENDING_MARKER) return@synchronized false
        if (state.confirmedPeers.size >= MAX_PEERS || state.responderAcks.size >= MAX_PENDING) {
            return@synchronized false
        }
        writeState(
            state.copy(
                confirmedPeers = state.confirmedPeers + peer,
                pendingInitiators = state.pendingInitiators.filterNot { it.sessionId == sessionId },
                responderAcks = state.responderAcks + (sessionId to exactAckCode)
            )
        )
    }

    /** Returns the exact persisted ACK bytes-as-text; never signs or regenerates one. */
    fun loadResponderAck(sessionId: String): String? = synchronized(LOCK) {
        if (!validSessionId(sessionId)) return@synchronized null
        readState()?.responderAcks?.get(sessionId)
    }

    /** Deletes only the exact ACK after its signed durable-delivery receipt is verified by the caller. */
    fun removeResponderAckAfterReceipt(sessionId: String, exactAckCode: String): Boolean = synchronized(LOCK) {
        if (!validSessionId(sessionId) || !validCode(exactAckCode)) return@synchronized false
        val state = readStateForMutation() ?: return@synchronized false
        if (state.responderAcks[sessionId] != exactAckCode) return@synchronized false
        writeState(state.copy(responderAcks = state.responderAcks - sessionId))
    }

    /**
     * Initiator-side commit: remove its pending transcript and add the verified peer
     * in one authenticated AtomicFile replacement. Duplicate identical ACKs are safe.
     */
    fun promoteInitiatorAfterAck(
        sessionId: String,
        verifiedPeerRecord: TrustedDeviceRecord,
        exactAckCode: String
    ): Boolean = synchronized(LOCK) {
        val peer = copyRecord(verifiedPeerRecord)
        if (!validSessionId(sessionId) || !validRecord(peer) || !validCode(exactAckCode)) {
            return@synchronized false
        }
        val state = readStateForMutation() ?: return@synchronized false
        val pending = state.pendingInitiators.firstOrNull { it.sessionId == sessionId }
        val alreadyTrusted = state.confirmedPeers.firstOrNull { it.deviceId == peer.deviceId }
        if (pending == null) {
            return@synchronized alreadyTrusted?.let { samePeer(it, peer) } == true &&
                state.responderAcks[sessionId] == exactAckCode
        }
        if (alreadyTrusted != null && !samePeer(alreadyTrusted, peer)) return@synchronized false
        val peers = if (alreadyTrusted == null) state.confirmedPeers + peer else state.confirmedPeers
        if (peers.size > MAX_PEERS || state.responderAcks.size >= MAX_PENDING) return@synchronized false
        writeState(state.copy(
            confirmedPeers = peers,
            pendingInitiators = state.pendingInitiators.filterNot { it.sessionId == sessionId },
            responderAcks = state.responderAcks + (sessionId to exactAckCode)
        ))
    }

    /** Removes only an unconfirmed initiator transcript; replay history is a separate store. */
    fun cancelOrExpirePending(sessionId: String): Boolean = synchronized(LOCK) {
        if (!validSessionId(sessionId)) return@synchronized false
        val state = readStateForMutation() ?: return@synchronized false
        if (state.pendingInitiators.none { it.sessionId == sessionId }) return@synchronized true
        writeState(state.copy(
            pendingInitiators = state.pendingInitiators.filterNot { it.sessionId == sessionId }
        ))
    }

    private fun readStateForMutation(): StateSnapshot? {
        if (!hasStoredFile()) {
            val key = loadMacKey(createIfMissing = true) ?: return null
            return StateSnapshot(emptyList(), emptyList(), emptyMap()).also { /* key is provisioned */ }
        }
        return readState()
    }

    private fun readState(): StateSnapshot? {
        if (!hasStoredFile()) return StateSnapshot(emptyList(), emptyList(), emptyMap())
        val key = loadMacKey(createIfMissing = false) ?: return null
        val bytes = try {
            atomicFile.openRead().use { it.readBounded(MAX_FILE_BYTES) }
        } catch (_: Exception) {
            return null
        }
        return decodeEnvelope(bytes, key)
    }

    private fun decodeEnvelope(bytes: ByteArray, key: SecretKey): StateSnapshot? = try {
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            val magic = ByteArray(8)
            input.readFully(magic)
            val legacy = MessageDigest.isEqual(magic, LEGACY_MAGIC)
            if (!legacy && !MessageDigest.isEqual(magic, CURRENT_MAGIC)) return null
            val payloadSize = input.readInt()
            if (payloadSize !in 1..MAX_PAYLOAD_BYTES) return null
            val payload = ByteArray(payloadSize)
            input.readFully(payload)
            val macSize = input.readInt()
            if (macSize != MAC_BYTES) { payload.fill(0); return null }
            val suppliedMac = ByteArray(macSize)
            input.readFully(suppliedMac)
            if (input.read() != -1) {
                payload.fill(0); suppliedMac.fill(0); return null
            }
            val expectedMac = Mac.getInstance(HMAC_ALGORITHM).run { init(key); doFinal(payload) }
            val authentic = MessageDigest.isEqual(expectedMac, suppliedMac)
            expectedMac.fill(0); suppliedMac.fill(0)
            if (!authentic) { payload.fill(0); return null }
            val decoded = decodePayload(payload, legacy)
            payload.fill(0)
            decoded
        }
    } catch (_: Exception) {
        null
    } finally {
        bytes.fill(0)
    }

    private fun decodePayload(payload: ByteArray, legacy: Boolean): StateSnapshot? =
        DataInputStream(ByteArrayInputStream(payload)).use { input ->
            val version = input.readInt()
            if (version != if (legacy) LEGACY_VERSION else CURRENT_VERSION) return null
            val peers = readPeers(input) ?: return null
            if (legacy) {
                if (input.read() != -1) return null
                return StateSnapshot(peers, emptyList(), emptyMap())
            }
            val pendingCount = input.readInt()
            if (pendingCount !in 0..MAX_PENDING) return null
            val pending = ArrayList<PendingInitiator>(pendingCount)
            repeat(pendingCount) {
                val id = input.readUTF()
                val invitation = input.readUTF()
                val response = input.readUTF()
                val confirmation = input.readUTF()
                if (!validSessionId(id) || !validCode(invitation) ||
                    !validCode(response) || !validCode(confirmation) ||
                    pending.any { it.sessionId == id }
                ) return null
                pending += PendingInitiator(id, invitation, response, confirmation)
            }
            val ackCount = input.readInt()
            if (ackCount !in 0..MAX_PENDING) return null
            val acks = LinkedHashMap<String, String>(ackCount)
            repeat(ackCount) {
                val id = input.readUTF()
                val ack = input.readUTF()
                if (!validSessionId(id) || !validCode(ack) || acks.put(id, ack) != null) return null
            }
            if (pending.any { it.sessionId in acks } || input.read() != -1) return null
            StateSnapshot(peers, pending, acks)
        }

    private fun readPeers(input: DataInputStream): List<TrustedDeviceRecord>? {
        val count = input.readInt()
        if (count !in 0..MAX_PEERS) return null
        val peers = ArrayList<TrustedDeviceRecord>(count)
        repeat(count) {
            val id = input.readUTF()
            val fingerprint = input.readUTF()
            val keySize = input.readInt()
            if (keySize !in 1..MAX_PUBLIC_KEY_BYTES) return null
            val publicKey = ByteArray(keySize)
            input.readFully(publicKey)
            val approvedAt = input.readLong()
            val record = TrustedDeviceRecord(id, fingerprint, publicKey, approvedAt)
            if (!validRecord(record) || peers.any { it.deviceId == id }) return null
            peers += record
        }
        return peers
    }

    private fun writeState(state: StateSnapshot): Boolean {
        if (state.confirmedPeers.size > MAX_PEERS ||
            state.pendingInitiators.size > MAX_PENDING || state.responderAcks.size > MAX_PENDING
        ) return false
        val payload = try {
            ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.writeInt(CURRENT_VERSION)
                    out.writeInt(state.confirmedPeers.size)
                    state.confirmedPeers.sortedBy { it.deviceId }.forEach { peer ->
                        out.writeUTF(peer.deviceId)
                        out.writeUTF(peer.fingerprint)
                        out.writeInt(peer.publicKeyEncoded.size)
                        out.write(peer.publicKeyEncoded)
                        out.writeLong(peer.approvedAtMillis)
                    }
                    out.writeInt(state.pendingInitiators.size)
                    state.pendingInitiators.sortedBy { it.sessionId }.forEach {
                        out.writeUTF(it.sessionId); out.writeUTF(it.invitationCode)
                        out.writeUTF(it.responseCode); out.writeUTF(it.confirmationCode)
                    }
                    out.writeInt(state.responderAcks.size)
                    state.responderAcks.toSortedMap().forEach { (id, ack) ->
                        out.writeUTF(id); out.writeUTF(ack)
                    }
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) { return false }
        if (payload.size > MAX_PAYLOAD_BYTES) { payload.fill(0); return false }
        val key = loadMacKey(createIfMissing = false) ?: run { payload.fill(0); return false }
        val mac = try { Mac.getInstance(HMAC_ALGORITHM).run { init(key); doFinal(payload) } }
        catch (_: Exception) { payload.fill(0); return false }
        val envelope = try {
            ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.write(CURRENT_MAGIC); out.writeInt(payload.size); out.write(payload)
                    out.writeInt(mac.size); out.write(mac)
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) { payload.fill(0); mac.fill(0); return false }
        payload.fill(0); mac.fill(0)
        if (envelope.size > MAX_FILE_BYTES) { envelope.fill(0); return false }
        var stream: FileOutputStream? = null
        return try {
            val output = atomicFile.startWrite()
            stream = output
            output.write(envelope)
            atomicFile.finishWrite(output)
            stream = null
            true
        } catch (_: Exception) {
            stream?.let(atomicFile::failWrite)
            false
        } finally { envelope.fill(0) }
    }

    private fun loadMacKey(createIfMissing: Boolean): SecretKey? {
        if (macAlias.isBlank() || macAlias.length > 128) return null
        return try {
            val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (store.containsAlias(macAlias)) store.getKey(macAlias, null) as? SecretKey
            else {
                if (!createIfMissing || hasStoredFile()) return null
                KeyGenerator.getInstance(HMAC_ALGORITHM, ANDROID_KEYSTORE).apply {
                    init(KeyGenParameterSpec.Builder(
                        macAlias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                    ).setKeySize(256).setDigests(KeyProperties.DIGEST_SHA256).build())
                }.generateKey()
            }
        } catch (_: Exception) { null }
    }

    private fun hasStoredFile(): Boolean {
        val base = atomicFile.baseFile
        return base.exists() || File(base.path + ".bak").exists() || File(base.path + ".new").exists()
    }

    private fun validRecord(record: TrustedDeviceRecord): Boolean {
        if (!validDeviceId(record.deviceId) || !validFingerprint(record.fingerprint) ||
            record.approvedAtMillis <= 0L || record.publicKeyEncoded.isEmpty() ||
            record.publicKeyEncoded.size > MAX_PUBLIC_KEY_BYTES
        ) return false
        val fingerprint = DeviceIdentityProtocol.fingerprint(record.publicKeyEncoded) ?: return false
        return fingerprint == record.fingerprint &&
            DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint) == record.deviceId
    }

    private fun validCode(value: String): Boolean =
        value.isNotEmpty() && value.length <= MAX_CODE_CHARS &&
            value.all { it.code in 0x20..0x7e }

    private fun validSessionId(value: String): Boolean =
        value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun validDeviceId(value: String): Boolean =
        value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun validFingerprint(value: String): Boolean =
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun samePeer(a: TrustedDeviceRecord, b: TrustedDeviceRecord): Boolean =
        a.deviceId == b.deviceId && a.fingerprint == b.fingerprint &&
            MessageDigest.isEqual(a.publicKeyEncoded, b.publicKeyEncoded)

    private fun copyRecord(value: TrustedDeviceRecord) =
        value.copy(publicKeyEncoded = value.publicKeyEncoded.copyOf())

    private fun java.io.InputStream.readBounded(maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val chunk = ByteArray(4096)
        var total = 0
        while (true) {
            val count = read(chunk)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw IllegalStateException("Pairing state exceeds size limit")
            output.write(chunk, 0, count)
        }
        chunk.fill(0)
        return output.toByteArray()
    }

    private companion object {
        val LOCK = Any()
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val HMAC_ALGORITHM = "HmacSHA256"
        const val DEFAULT_MAC_ALIAS = "hubsync.trust.roster.hmac.v2"
        const val DEFAULT_FILE_NAME = "hubsync_trusted_devices.bin"
        const val LEGACY_VERSION = 1
        const val CURRENT_VERSION = 2
        const val MAX_PEERS = 64
        const val MAX_PENDING = 32
        const val MAX_PUBLIC_KEY_BYTES = 1024
        const val MAX_CODE_CHARS = 8192
        const val MAX_PAYLOAD_BYTES = 512 * 1024
        const val MAX_FILE_BYTES = 520 * 1024
        const val RESPONDER_PENDING_MARKER = "HUBSYNC2:WAITING_CONFIRMATION"
        const val MAC_BYTES = 32
        val LEGACY_MAGIC = "HSTRUST1".toByteArray(Charsets.US_ASCII)
        val CURRENT_MAGIC = "HSTRUST2".toByteArray(Charsets.US_ASCII)
    }
}
