package com.bfbai.superhub.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.Signature
import java.util.Base64

/**
 * Version-3 final responder approval acknowledgement.
 *
 * This is an isolated wire primitive. It does not enroll trust, persist pending
 * state, or activate transport. Callers must persist the exact acknowledgement
 * before reporting responder approval as complete.
 */
internal data class PairingApprovalAcknowledgement(
    val sessionId: String,
    val challenge: ByteArray,
    val initiatorDeviceId: String,
    val initiatorFingerprint: String,
    val responderDeviceId: String,
    val responderFingerprint: String,
    val confirmationDigest: ByteArray,
    val signature: ByteArray
)

internal object PairingApprovalAcknowledgementProtocol {
    private const val PREFIX = "HUBSYNC3-ACK:"
    private const val VERSION = 3
    private const val MAX_CODE_CHARS = 4096
    private const val MAX_SIGNATURE_BYTES = 256
    private const val PURPOSE = "HUBSYNC3-RESPONDER-APPROVAL-ACK"
    private val MAGIC = "HS3ACK!!".toByteArray(Charsets.US_ASCII)
    private val DOMAIN = "hubsync-mutual-approval-ack-v3".toByteArray(Charsets.US_ASCII)

    fun create(
        invitation: PairingInvitation,
        response: PairingResponse,
        confirmation: PairingConfirmation,
        responder: PairingLocalIdentity
    ): PairingApprovalAcknowledgement? {
        if (!PairingHandshakeProtocol.verifyConfirmation(invitation, response, confirmation) ||
            responder.deviceId != response.responder.deviceId ||
            responder.fingerprint != response.responder.fingerprint ||
            !responder.publicKeyEncoded.contentEquals(response.responder.publicKeyEncoded)
        ) return null
        val digest = confirmationDigest(confirmation) ?: return null
        val statement = canonicalStatement(invitation, response, confirmation, digest) ?: return null
        val signature = try {
            Signature.getInstance("SHA256withECDSA").run {
                initSign(responder.privateKey)
                update(statement)
                sign()
            }
        } catch (_: Exception) {
            statement.fill(0)
            digest.fill(0)
            return null
        } finally {
            statement.fill(0)
        }
        if (signature.isEmpty() || signature.size > MAX_SIGNATURE_BYTES) {
            digest.fill(0)
            signature.fill(0)
            return null
        }
        return PairingApprovalAcknowledgement(
            invitation.sessionId, invitation.challenge.copyOf(),
            invitation.initiator.deviceId, invitation.initiator.fingerprint,
            response.responder.deviceId, response.responder.fingerprint,
            digest, signature
        )
    }

    fun verify(
        invitation: PairingInvitation,
        response: PairingResponse,
        confirmation: PairingConfirmation,
        acknowledgement: PairingApprovalAcknowledgement
    ): Boolean {
        if (!PairingHandshakeProtocol.verifyConfirmation(invitation, response, confirmation) ||
            !isValidShape(acknowledgement) ||
            acknowledgement.sessionId != invitation.sessionId ||
            !acknowledgement.challenge.contentEquals(invitation.challenge) ||
            acknowledgement.initiatorDeviceId != invitation.initiator.deviceId ||
            acknowledgement.initiatorFingerprint != invitation.initiator.fingerprint ||
            acknowledgement.responderDeviceId != response.responder.deviceId ||
            acknowledgement.responderFingerprint != response.responder.fingerprint
        ) return false
        val expectedDigest = confirmationDigest(confirmation) ?: return false
        if (!MessageDigest.isEqual(expectedDigest, acknowledgement.confirmationDigest)) {
            expectedDigest.fill(0)
            return false
        }
        val statement = canonicalStatement(invitation, response, confirmation, expectedDigest)
            ?: run { expectedDigest.fill(0); return false }
        expectedDigest.fill(0)
        return try {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(java.security.KeyFactory.getInstance("EC").generatePublic(
                    java.security.spec.X509EncodedKeySpec(response.responder.publicKeyEncoded)
                ))
                update(statement)
                verify(acknowledgement.signature)
            }
        } catch (_: Exception) {
            false
        } finally {
            statement.fill(0)
        }
    }

    fun encode(value: PairingApprovalAcknowledgement): String? {
        if (!isValidShape(value)) return null
        return try {
            val bytes = ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.write(MAGIC)
                    out.writeByte(VERSION)
                    writeString(out, value.sessionId)
                    writeBytes(out, value.challenge)
                    writeString(out, value.initiatorDeviceId)
                    writeString(out, value.initiatorFingerprint)
                    writeString(out, value.responderDeviceId)
                    writeString(out, value.responderFingerprint)
                    writeBytes(out, value.confirmationDigest)
                    writeBytes(out, value.signature)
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

    fun decode(code: String): PairingApprovalAcknowledgement? {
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
                if (!MessageDigest.isEqual(magic, MAGIC) || input.readUnsignedByte() != VERSION) return null
                val value = PairingApprovalAcknowledgement(
                    readString(input, 64), readBytes(input, 32),
                    readString(input, 32), readString(input, 64),
                    readString(input, 32), readString(input, 64),
                    readBytes(input, 32), readBytes(input, MAX_SIGNATURE_BYTES)
                )
                if (input.read() != -1 || !isValidShape(value)) null else value
            }
        } catch (_: Exception) {
            null
        } finally {
            bytes.fill(0)
        }
    }

    private fun canonicalStatement(
        invitation: PairingInvitation,
        response: PairingResponse,
        confirmation: PairingConfirmation,
        digest: ByteArray
    ): ByteArray? {
        if (digest.size != 32) return null
        return try {
            ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.writeInt(DOMAIN.size)
                    out.write(DOMAIN)
                    out.writeInt(VERSION)
                    writeString(out, PURPOSE)
                    writeString(out, invitation.sessionId)
                    writeBytes(out, invitation.challenge)
                    writeString(out, invitation.initiator.deviceId)
                    writeString(out, invitation.initiator.fingerprint)
                    writeString(out, response.responder.deviceId)
                    writeString(out, response.responder.fingerprint)
                    writeBytes(out, digest)
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun confirmationDigest(value: PairingConfirmation): ByteArray? {
        val code = PairingHandshakeProtocol.encodeConfirmation(value) ?: return null
        return try { MessageDigest.getInstance("SHA-256").digest(code.toByteArray(Charsets.US_ASCII)) }
        catch (_: Exception) { null }
    }

    private fun isValidShape(value: PairingApprovalAcknowledgement): Boolean =
        value.sessionId.length in 16..64 &&
            value.sessionId.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' } &&
            value.challenge.size == 32 &&
            value.initiatorFingerprint.matches(Regex("[0-9a-f]{64}")) &&
            value.responderFingerprint.matches(Regex("[0-9a-f]{64}")) &&
            value.initiatorDeviceId == DeviceIdentityProtocol.deviceIdForFingerprint(value.initiatorFingerprint) &&
            value.responderDeviceId == DeviceIdentityProtocol.deviceIdForFingerprint(value.responderFingerprint) &&
            value.initiatorDeviceId != value.responderDeviceId &&
            value.confirmationDigest.size == 32 &&
            value.signature.size in 8..MAX_SIGNATURE_BYTES

    private fun writeString(out: DataOutputStream, value: String) = writeBytes(out, value.toByteArray(Charsets.UTF_8))
    private fun writeBytes(out: DataOutputStream, value: ByteArray) { out.writeInt(value.size); out.write(value) }
    private fun readString(input: DataInputStream, max: Int): String =
        Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(readBytes(input, max))).toString()
    private fun readBytes(input: DataInputStream, max: Int): ByteArray {
        val size = input.readInt()
        if (size !in 1..max) throw IllegalArgumentException("Invalid field length")
        return ByteArray(size).also(input::readFully)
    }
}
