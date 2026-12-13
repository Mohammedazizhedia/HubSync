package com.bfbai.superhub.sync

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Versioned, separately-keyed Relay recipient receipts.
 *
 * The receipt topic and encryption key use independent HKDF info labels. Receipts are
 * authenticated with AES-256-GCM and a receipt-specific AAD value; ordinary sync
 * envelopes and their wire format are unchanged.
 */
internal data class RelayReceipt(
    val version: Int,
    val messageId: String,
    val senderDeviceId: String,
    val recipientDeviceId: String,
    val issuedAtMillis: Long
)

internal object RelayReceiptProtocol {
    private const val VERSION = 1
    private const val MAX_ID_BYTES = 512
    private const val FUTURE_SKEW_MILLIS = 5L * 60 * 1000
    private const val ENQUEUE_CLOCK_SKEW_MILLIS = 5L * 60 * 1000
    private val aad = "hubsync-relay-receipt-v1".toByteArray(Charsets.UTF_8)
    private val random = SecureRandom()

    /** A dedicated topic, unlinkable to the ordinary message topic without the pairing secret. */
    fun topic(): String {
        val material = derive("hubsync-relay-receipt-topic-v1") ?: return ""
        val topicBytes = material.copyOfRange(0, 16)
        return try {
            "hsr-" + topicBytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        } finally {
            topicBytes.fill(0)
            material.fill(0)
        }
    }

    private fun derive(info: String): ByteArray? {
        val secret = SyncPrefs.secret
        if (secret.isEmpty()) return null
        val input = try {
            Base64.getUrlDecoder().decode(secret)
        } catch (_: IllegalArgumentException) {
            return null
        }
        return try {
            if (input.size != 32) null else SyncCrypto.hkdf(input, info)
        } finally {
            input.fill(0)
        }
    }

    fun isValid(receipt: RelayReceipt, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (receipt.version != VERSION || receipt.issuedAtMillis <= 0L) return false
        if (!SyncMessagePolicy.isValidLanMessageId(receipt.messageId)) return false
        if (!isDeviceId(receipt.senderDeviceId) || !isDeviceId(receipt.recipientDeviceId)) return false
        if (receipt.senderDeviceId == receipt.recipientDeviceId) return false
        if (receipt.messageId.substringBefore(':') != receipt.senderDeviceId) return false
        // Do not expire a legitimately delayed receipt: the sender additionally binds
        // it to an extant outbox record and requires issue time >= durable enqueue time.
        if (receipt.issuedAtMillis > nowMillis + FUTURE_SKEW_MILLIS) return false
        return true
    }

    private fun isDeviceId(value: String): Boolean =
        value.length == 8 && value.all { it in '0'..'9' || it in 'a'..'f' }

    /** Match a receipt to the exact locally queued message and reject receipts predating enqueue. */
    fun matchesOutboxRecord(
        receipt: RelayReceipt,
        record: OutboxRecord,
        localDeviceId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean =
        isValid(receipt, nowMillis) &&
            receipt.messageId == record.messageId &&
            receipt.senderDeviceId == localDeviceId &&
            receipt.recipientDeviceId != localDeviceId &&
            receipt.issuedAtMillis >= record.createdAtMillis - ENQUEUE_CLOCK_SKEW_MILLIS

    /** Stable bounded binary representation; all strings are strict UTF-8. */
    fun encodePayload(receipt: RelayReceipt, nowMillis: Long = System.currentTimeMillis()): ByteArray? {
        if (!isValid(receipt, nowMillis)) return null
        val id = receipt.messageId.toByteArray(Charsets.UTF_8)
        val sender = receipt.senderDeviceId.toByteArray(Charsets.UTF_8)
        val recipient = receipt.recipientDeviceId.toByteArray(Charsets.UTF_8)
        if (id.size !in 1..MAX_ID_BYTES || sender.size != 8 || recipient.size != 8) return null
        return ByteBuffer.allocate(1 + 8 + 2 + id.size + 1 + sender.size + 1 + recipient.size)
            .put(VERSION.toByte())
            .putLong(receipt.issuedAtMillis)
            .putShort(id.size.toShort())
            .put(id)
            .put(sender.size.toByte())
            .put(sender)
            .put(recipient.size.toByte())
            .put(recipient)
            .array()
    }

    fun decodePayload(bytes: ByteArray, nowMillis: Long = System.currentTimeMillis()): RelayReceipt? {
        if (bytes.size !in 30..(29 + MAX_ID_BYTES)) return null
        return try {
            val input = ByteBuffer.wrap(bytes)
            val version = input.get().toInt() and 0xff
            val issuedAt = input.long
            val idLength = input.short.toInt() and 0xffff
            if (idLength !in 1..MAX_ID_BYTES || input.remaining() < idLength + 1) return null
            val id = decodeUtf8(ByteArray(idLength).also { input.get(it) }) ?: return null
            val senderLength = input.get().toInt() and 0xff
            if (senderLength != 8 || input.remaining() < senderLength + 1) return null
            val sender = decodeUtf8(ByteArray(senderLength).also { input.get(it) }) ?: return null
            val recipientLength = input.get().toInt() and 0xff
            if (recipientLength != 8 || input.remaining() != recipientLength) return null
            val recipient = decodeUtf8(ByteArray(recipientLength).also { input.get(it) }) ?: return null
            RelayReceipt(version, id, sender, recipient, issuedAt).takeIf { isValid(it, nowMillis) }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeUtf8(bytes: ByteArray): String? = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (_: Exception) {
        null
    }

    /** Encrypts a validated receipt with a receipt-only HKDF key and receipt-specific AAD. */
    fun encrypt(receipt: RelayReceipt, nowMillis: Long = System.currentTimeMillis()): String? {
        val plain = encodePayload(receipt, nowMillis) ?: return null
        val key = derive("hubsync-relay-receipt-key-v1") ?: run {
            plain.fill(0)
            return null
        }
        return try {
            val iv = ByteArray(12).also(random::nextBytes)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
            cipher.updateAAD(aad)
            Base64.getUrlEncoder().withoutPadding().encodeToString(iv + cipher.doFinal(plain))
        } catch (_: Exception) {
            null
        } finally {
            key.fill(0)
            plain.fill(0)
        }
    }

    /** Rejects oversized, unauthenticated, malformed, future-dated, or wrong-version receipts. */
    fun decrypt(encoded: String, nowMillis: Long = System.currentTimeMillis()): RelayReceipt? {
        if (encoded.isEmpty() || encoded.length > 2048 ||
            encoded.any { !(it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_') }
        ) return null
        val all = try { Base64.getUrlDecoder().decode(encoded) } catch (_: IllegalArgumentException) { return null }
        if (Base64.getUrlEncoder().withoutPadding().encodeToString(all) != encoded || all.size < 29) return null
        val key = derive("hubsync-relay-receipt-key-v1") ?: return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, all.copyOfRange(0, 12)))
            cipher.updateAAD(aad)
            val plain = cipher.doFinal(all.copyOfRange(12, all.size))
            try {
                decodePayload(plain, nowMillis)
            } finally {
                plain.fill(0)
            }
        } catch (_: Exception) {
            null
        } finally {
            key.fill(0)
            all.fill(0)
        }
    }
}
