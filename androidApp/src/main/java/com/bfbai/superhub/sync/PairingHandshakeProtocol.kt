package com.bfbai.superhub.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.PrivateKey
import java.security.SecureRandom
import java.util.Base64

internal data class PairingLocalIdentity(
    val deviceId: String,
    val fingerprint: String,
    val publicKeyEncoded: ByteArray,
    internal val privateKey: PrivateKey
) {
    companion object {
        fun fromKeystore(identity: AndroidKeystoreDeviceIdentityStore.Identity) =
            PairingLocalIdentity(
                identity.deviceId,
                identity.fingerprint,
                identity.publicKeyEncoded.copyOf(),
                identity.privateKey
            )
    }
}

internal data class PairingPeerIdentity(
    val deviceId: String,
    val fingerprint: String,
    val publicKeyEncoded: ByteArray
)

internal data class PairingInvitation(
    val sessionId: String,
    val challenge: ByteArray,
    val initiator: PairingPeerIdentity
)

internal data class PairingResponse(
    val sessionId: String,
    val challenge: ByteArray,
    val initiatorDeviceId: String,
    val initiatorFingerprint: String,
    val responder: PairingPeerIdentity,
    val signature: ByteArray
)

internal data class PairingConfirmation(
    val sessionId: String,
    val challenge: ByteArray,
    val initiatorDeviceId: String,
    val initiatorFingerprint: String,
    val responderDeviceId: String,
    val responderFingerprint: String,
    val signature: ByteArray
)

/**
 * Bounded, role-separated HUBSYNC2 handshake primitives.
 *
 * This class verifies cryptographic possession of the advertised keys. It does
 * not provide first-contact MITM resistance by itself: callers must obtain
 * explicit out-of-band fingerprint comparison and user approval before trust
 * enrollment. It does not modify or parse HUBSYNC1.
 */
internal object PairingHandshakeProtocol {
    private const val PREFIX = "HUBSYNC2:"
    private const val VERSION = 2
    private const val TYPE_INVITATION = 1
    private const val TYPE_RESPONSE = 2
    private const val TYPE_CONFIRMATION = 3
    private const val MAX_CODE_CHARS = 8192
    private const val MAX_PUBLIC_KEY_BYTES = 1024
    private const val MAX_SIGNATURE_BYTES = 256
    private const val CHALLENGE_BYTES = 32
    private val MAGIC = "HS2PAIR!".toByteArray(Charsets.US_ASCII)
    private const val RESPONDER_PURPOSE = "HUBSYNC2-RESPONDER-ACCEPT"
    private const val INITIATOR_PURPOSE = "HUBSYNC2-INITIATOR-CONFIRM"

    fun createInvitation(
        initiator: PairingLocalIdentity,
        random: SecureRandom = SecureRandom()
    ): PairingInvitation? {
        if (!isValidIdentity(initiator.asPeer())) return null
        val sessionBytes = ByteArray(16).also { random.nextBytes(it) }
        val challenge = ByteArray(CHALLENGE_BYTES).also { random.nextBytes(it) }
        val sessionId = sessionBytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        sessionBytes.fill(0)
        return PairingInvitation(sessionId, challenge, initiator.asPeer())
    }

    fun createResponse(
        invitation: PairingInvitation,
        responder: PairingLocalIdentity
    ): PairingResponse? {
        if (!isValidInvitation(invitation) || !isValidIdentity(responder.asPeer())) return null
        if (invitation.initiator.deviceId == responder.deviceId) return null
        val proof = proof(
            invitation.sessionId, invitation.challenge,
            responder.asPeer(), invitation.initiator, RESPONDER_PURPOSE
        )
        val signature = DeviceIdentityProtocol.sign(proof, responder.privateKey) ?: return null
        return PairingResponse(
            invitation.sessionId, invitation.challenge.copyOf(),
            invitation.initiator.deviceId, invitation.initiator.fingerprint,
            responder.asPeer(), signature
        )
    }

    fun verifyResponse(invitation: PairingInvitation, response: PairingResponse): Boolean {
        if (!isValidInvitation(invitation) || !isValidResponse(response)) return false
        if (response.sessionId != invitation.sessionId ||
            !response.challenge.contentEquals(invitation.challenge) ||
            response.initiatorDeviceId != invitation.initiator.deviceId ||
            response.initiatorFingerprint != invitation.initiator.fingerprint
        ) return false
        val statement = proof(
            response.sessionId, response.challenge,
            response.responder, invitation.initiator, RESPONDER_PURPOSE
        )
        return DeviceIdentityProtocol.verify(
            statement, response.responder.publicKeyEncoded, response.signature
        )
    }

    fun createConfirmation(
        invitation: PairingInvitation,
        response: PairingResponse,
        initiator: PairingLocalIdentity
    ): PairingConfirmation? {
        if (!verifyResponse(invitation, response) ||
            !isValidIdentity(initiator.asPeer()) ||
            initiator.deviceId != invitation.initiator.deviceId ||
            initiator.fingerprint != invitation.initiator.fingerprint ||
            !initiator.publicKeyEncoded.contentEquals(invitation.initiator.publicKeyEncoded)
        ) return null
        val statement = proof(
            invitation.sessionId, invitation.challenge,
            initiator.asPeer(), response.responder, INITIATOR_PURPOSE
        )
        val signature = DeviceIdentityProtocol.sign(statement, initiator.privateKey) ?: return null
        return PairingConfirmation(
            invitation.sessionId, invitation.challenge.copyOf(),
            initiator.deviceId, initiator.fingerprint,
            response.responder.deviceId, response.responder.fingerprint,
            signature
        )
    }

    fun verifyConfirmation(
        invitation: PairingInvitation,
        response: PairingResponse,
        confirmation: PairingConfirmation
    ): Boolean {
        if (!verifyResponse(invitation, response) || !isValidConfirmation(confirmation)) return false
        if (confirmation.sessionId != invitation.sessionId ||
            !confirmation.challenge.contentEquals(invitation.challenge) ||
            confirmation.initiatorDeviceId != invitation.initiator.deviceId ||
            confirmation.initiatorFingerprint != invitation.initiator.fingerprint ||
            confirmation.responderDeviceId != response.responder.deviceId ||
            confirmation.responderFingerprint != response.responder.fingerprint
        ) return false
        val statement = proof(
            confirmation.sessionId, confirmation.challenge,
            invitation.initiator, response.responder, INITIATOR_PURPOSE
        )
        return DeviceIdentityProtocol.verify(
            statement, invitation.initiator.publicKeyEncoded, confirmation.signature
        )
    }

    fun encodeInvitation(value: PairingInvitation): String? =
        if (isValidInvitation(value)) encode(TYPE_INVITATION) { out ->
            writeString(out, value.sessionId)
            writeBytes(out, value.challenge)
            writeIdentity(out, value.initiator)
        } else null

    fun encodeResponse(value: PairingResponse): String? =
        if (isValidResponse(value)) encode(TYPE_RESPONSE) { out ->
            writeString(out, value.sessionId)
            writeBytes(out, value.challenge)
            writeString(out, value.initiatorDeviceId)
            writeString(out, value.initiatorFingerprint)
            writeIdentity(out, value.responder)
            writeBytes(out, value.signature)
        } else null

    fun encodeConfirmation(value: PairingConfirmation): String? =
        if (isValidConfirmation(value)) encode(TYPE_CONFIRMATION) { out ->
            writeString(out, value.sessionId)
            writeBytes(out, value.challenge)
            writeString(out, value.initiatorDeviceId)
            writeString(out, value.initiatorFingerprint)
            writeString(out, value.responderDeviceId)
            writeString(out, value.responderFingerprint)
            writeBytes(out, value.signature)
        } else null

    fun decodeInvitation(code: String): PairingInvitation? = decode(code, TYPE_INVITATION) { input ->
        PairingInvitation(readString(input, 64), readBytes(input, CHALLENGE_BYTES), readIdentity(input))
    }?.takeIf(::isValidInvitation)

    fun decodeResponse(code: String): PairingResponse? = decode(code, TYPE_RESPONSE) { input ->
        PairingResponse(
            readString(input, 64), readBytes(input, CHALLENGE_BYTES),
            readString(input, 32), readString(input, 64),
            readIdentity(input), readBytes(input, MAX_SIGNATURE_BYTES)
        )
    }?.takeIf(::isValidResponse)

    fun decodeConfirmation(code: String): PairingConfirmation? = decode(code, TYPE_CONFIRMATION) { input ->
        PairingConfirmation(
            readString(input, 64), readBytes(input, CHALLENGE_BYTES),
            readString(input, 32), readString(input, 64),
            readString(input, 32), readString(input, 64),
            readBytes(input, MAX_SIGNATURE_BYTES)
        )
    }?.takeIf(::isValidConfirmation)

    private fun proof(
        sessionId: String,
        challenge: ByteArray,
        signer: PairingPeerIdentity,
        peer: PairingPeerIdentity,
        purpose: String
    ) = DeviceIdentityProof(
        sessionId, challenge.copyOf(), signer.deviceId, signer.fingerprint,
        peer.deviceId, peer.fingerprint, purpose
    )

    private fun PairingLocalIdentity.asPeer() =
        PairingPeerIdentity(deviceId, fingerprint, publicKeyEncoded.copyOf())

    private fun isValidIdentity(identity: PairingPeerIdentity): Boolean {
        if (!identity.deviceId.matches(Regex("[0-9a-f]{32}")) ||
            !identity.fingerprint.matches(Regex("[0-9a-f]{64}")) ||
            identity.publicKeyEncoded.isEmpty() ||
            identity.publicKeyEncoded.size > MAX_PUBLIC_KEY_BYTES
        ) return false
        val fingerprint = DeviceIdentityProtocol.fingerprint(identity.publicKeyEncoded) ?: return false
        return fingerprint == identity.fingerprint &&
            DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint) == identity.deviceId
    }

    private fun isValidInvitation(value: PairingInvitation): Boolean =
        isValidSession(value.sessionId) && value.challenge.size == CHALLENGE_BYTES &&
            isValidIdentity(value.initiator)

    private fun isValidResponse(value: PairingResponse): Boolean =
        isValidSession(value.sessionId) && value.challenge.size == CHALLENGE_BYTES &&
            value.initiatorDeviceId.matches(Regex("[0-9a-f]{32}")) &&
            value.initiatorFingerprint.matches(Regex("[0-9a-f]{64}")) &&
            isValidIdentity(value.responder) &&
            value.signature.size in 8..MAX_SIGNATURE_BYTES

    private fun isValidConfirmation(value: PairingConfirmation): Boolean =
        isValidSession(value.sessionId) && value.challenge.size == CHALLENGE_BYTES &&
            value.initiatorDeviceId.matches(Regex("[0-9a-f]{32}")) &&
            value.initiatorFingerprint.matches(Regex("[0-9a-f]{64}")) &&
            value.responderDeviceId.matches(Regex("[0-9a-f]{32}")) &&
            value.responderFingerprint.matches(Regex("[0-9a-f]{64}")) &&
            value.signature.size in 8..MAX_SIGNATURE_BYTES

    private fun isValidSession(value: String): Boolean =
        value.length in 16..64 && value.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' }

    private fun encode(type: Int, write: (DataOutputStream) -> Unit): String? {
        return try {
            val bytes = ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.write(MAGIC)
                    out.writeByte(VERSION)
                    out.writeByte(type)
                    write(out)
                }
                buffer.toByteArray()
            }
            if (bytes.size > MAX_CODE_CHARS) null
            else (PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes))
                .takeIf { it.length <= MAX_CODE_CHARS }
        } catch (_: Exception) {
            null
        }
    }

    private fun <T> decode(code: String, expectedType: Int, read: (DataInputStream) -> T): T? {
        if (code.length !in (PREFIX.length + 1)..MAX_CODE_CHARS || !code.startsWith(PREFIX)) return null
        val encoded = code.substring(PREFIX.length)
        val bytes = try { Base64.getUrlDecoder().decode(encoded) } catch (_: Exception) { return null }
        if (bytes.isEmpty() || bytes.size > MAX_CODE_CHARS ||
            Base64.getUrlEncoder().withoutPadding().encodeToString(bytes) != encoded
        ) return null
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val magic = ByteArray(MAGIC.size)
                input.readFully(magic)
                if (!magic.contentEquals(MAGIC) || input.readUnsignedByte() != VERSION ||
                    input.readUnsignedByte() != expectedType
                ) return null
                val value = read(input)
                if (input.read() != -1) return null
                value
            }
        } catch (_: Exception) {
            null
        } finally {
            bytes.fill(0)
        }
    }

    private fun writeIdentity(out: DataOutputStream, identity: PairingPeerIdentity) {
        writeString(out, identity.deviceId)
        writeString(out, identity.fingerprint)
        writeBytes(out, identity.publicKeyEncoded)
    }

    private fun readIdentity(input: DataInputStream) = PairingPeerIdentity(
        readString(input, 32), readString(input, 64), readBytes(input, MAX_PUBLIC_KEY_BYTES)
    )

    private fun writeString(out: DataOutputStream, value: String) =
        writeBytes(out, value.toByteArray(Charsets.UTF_8))

    private fun readString(input: DataInputStream, maxBytes: Int): String {
        val bytes = readBytes(input, maxBytes)
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } finally {
            bytes.fill(0)
        }
    }

    private fun writeBytes(out: DataOutputStream, value: ByteArray) {
        out.writeInt(value.size)
        out.write(value)
    }

    private fun readBytes(input: DataInputStream, maxBytes: Int): ByteArray {
        val size = input.readInt()
        if (size !in 1..maxBytes) throw IllegalArgumentException("Invalid field length")
        return ByteArray(size).also { input.readFully(it) }
    }
}
