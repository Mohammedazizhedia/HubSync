package com.bfbai.superhub.sync

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** Signed proof that the initiator durably accepted one exact responder ACK. */
internal data class PairingAcknowledgementReceipt(
    val sessionId: String,
    val acknowledgementDigest: ByteArray,
    val initiatorDeviceId: String,
    val initiatorFingerprint: String,
    val signature: ByteArray
)

internal object PairingAcknowledgementReceiptProtocol {
    private const val PREFIX = "HUBSYNC3-ACK-RECEIPT:"
    private const val VERSION = 1
    private const val MAX_CODE_CHARS = 2048
    private const val MAX_SIGNATURE_BYTES = 256
    private const val PURPOSE = "HUBSYNC3-ACK-DURABLE-RECEIPT"
    private val MAGIC = "HS3RCPT!".toByteArray(Charsets.US_ASCII)
    private val DOMAIN = "hubsync-ack-receipt-v1".toByteArray(Charsets.US_ASCII)

    fun create(exactAckCode: String, initiator: PairingLocalIdentity): PairingAcknowledgementReceipt? {
        val ack = PairingApprovalAcknowledgementProtocol.decode(exactAckCode) ?: return null
        if (ack.initiatorDeviceId != initiator.deviceId ||
            ack.initiatorFingerprint != initiator.fingerprint ||
            ack.initiatorDeviceId != DeviceIdentityProtocol.deviceIdForFingerprint(initiator.fingerprint) ||
            DeviceIdentityProtocol.fingerprint(initiator.publicKeyEncoded) != initiator.fingerprint
        ) return null
        val digest = digest(exactAckCode) ?: return null
        val statement = statement(ack.sessionId, digest, initiator.deviceId, initiator.fingerprint)
        val signature = try {
            Signature.getInstance("SHA256withECDSA").run {
                initSign(initiator.privateKey)
                update(statement)
                sign()
            }
        } catch (_: Exception) {
            digest.fill(0)
            statement.fill(0)
            return null
        }
        statement.fill(0)
        if (signature.isEmpty() || signature.size > MAX_SIGNATURE_BYTES) {
            digest.fill(0)
            signature.fill(0)
            return null
        }
        return PairingAcknowledgementReceipt(
            ack.sessionId, digest, initiator.deviceId, initiator.fingerprint, signature
        )
    }

    fun verify(
        exactAckCode: String,
        receipt: PairingAcknowledgementReceipt,
        trustedInitiator: TrustedDeviceRecord
    ): Boolean {
        val ack = PairingApprovalAcknowledgementProtocol.decode(exactAckCode) ?: return false
        if (!isValid(receipt) || receipt.sessionId != ack.sessionId ||
            receipt.initiatorDeviceId != ack.initiatorDeviceId ||
            receipt.initiatorFingerprint != ack.initiatorFingerprint ||
            trustedInitiator.deviceId != ack.initiatorDeviceId ||
            trustedInitiator.fingerprint != ack.initiatorFingerprint
        ) return false
        val expectedDigest = digest(exactAckCode) ?: return false
        if (!MessageDigest.isEqual(expectedDigest, receipt.acknowledgementDigest)) {
            expectedDigest.fill(0)
            return false
        }
        expectedDigest.fill(0)
        val statement = statement(receipt.sessionId, receipt.acknowledgementDigest,
            receipt.initiatorDeviceId, receipt.initiatorFingerprint)
        return try {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(KeyFactory.getInstance("EC").generatePublic(
                    X509EncodedKeySpec(trustedInitiator.publicKeyEncoded)
                ))
                update(statement)
                verify(receipt.signature)
            }
        } catch (_: Exception) {
            false
        } finally {
            statement.fill(0)
        }
    }

    fun encode(value: PairingAcknowledgementReceipt): String? {
        if (!isValid(value)) return null
        return try {
            val bytes = ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.write(MAGIC)
                    out.writeByte(VERSION)
                    writeString(out, value.sessionId)
                    writeBytes(out, value.acknowledgementDigest)
                    writeString(out, value.initiatorDeviceId)
                    writeString(out, value.initiatorFingerprint)
                    writeBytes(out, value.signature)
                }
                buffer.toByteArray()
            }
            if (bytes.size > MAX_CODE_CHARS) null
            else (PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes))
                .takeIf { it.length <= MAX_CODE_CHARS }
        } catch (_: Exception) { null }
    }

    fun decode(code: String): PairingAcknowledgementReceipt? {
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
                val value = PairingAcknowledgementReceipt(
                    readString(input, 64), readBytes(input, 32),
                    readString(input, 32), readString(input, 64),
                    readBytes(input, MAX_SIGNATURE_BYTES)
                )
                if (input.read() != -1 || !isValid(value)) null else value
            }
        } catch (_: Exception) { null }
        finally { bytes.fill(0) }
    }

    private fun isValid(value: PairingAcknowledgementReceipt): Boolean =
        value.sessionId.length in 16..64 &&
            value.sessionId.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' } &&
            value.acknowledgementDigest.size == 32 &&
            value.initiatorFingerprint.matches(Regex("[0-9a-f]{64}")) &&
            value.initiatorDeviceId == DeviceIdentityProtocol.deviceIdForFingerprint(value.initiatorFingerprint) &&
            value.signature.size in 8..MAX_SIGNATURE_BYTES

    private fun digest(code: String): ByteArray? = try {
        MessageDigest.getInstance("SHA-256").digest(code.toByteArray(Charsets.US_ASCII))
    } catch (_: Exception) { null }

    private fun statement(sessionId: String, digest: ByteArray, deviceId: String, fingerprint: String): ByteArray =
        ByteArrayOutputStream().use { buffer ->
            DataOutputStream(buffer).use { out ->
                out.writeInt(DOMAIN.size)
                out.write(DOMAIN)
                out.writeInt(VERSION)
                writeString(out, PURPOSE)
                writeString(out, sessionId)
                writeBytes(out, digest)
                writeString(out, deviceId)
                writeString(out, fingerprint)
            }
            buffer.toByteArray()
        }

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
