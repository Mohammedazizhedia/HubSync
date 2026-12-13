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

internal data class TrustedDeviceRecord(
    val deviceId: String,
    val fingerprint: String,
    val publicKeyEncoded: ByteArray,
    val approvedAtMillis: Long
)

/**
 * Small authenticated roster for peers explicitly approved by the user.
 *
 * The file is app-private and atomically replaced. Its integrity key is
 * Android-Keystore-backed; if the key disappears or verification fails, the
 * roster is not silently recreated or trusted.
 */
internal class TrustedDeviceStore(
    context: Context,
    private val macAlias: String = DEFAULT_MAC_ALIAS,
    fileName: String = TRUST_FILE_NAME
) {
    private val atomicFile = AtomicFile(
        File(context.noBackupFilesDir, fileName)
    )

    fun listTrusted(): List<TrustedDeviceRecord>? = synchronized(PROCESS_LOCK) {
        if (!hasStoredRoster()) return@synchronized emptyList()
        val key = loadMacKey(createIfMissing = false) ?: return@synchronized null
        val bytes = try {
            atomicFile.openRead().use { it.readBytesBounded(MAX_FILE_BYTES) }
        } catch (_: Exception) {
            return@synchronized null
        }
        decodeAndVerify(bytes, key)
    }

    /**
     * Call only after the caller has completed the explicit mutual-approval UI.
     * Replacing an existing device key is deliberately not implicit.
     */
    fun approvePeer(record: TrustedDeviceRecord): Boolean = synchronized(PROCESS_LOCK) {
        // Snapshot caller-owned mutable key bytes once; validate and persist this exact copy.
        val candidate = record.copy(publicKeyEncoded = record.publicKeyEncoded.copyOf())
        if (!isValidRecord(candidate)) return@synchronized false
        val key = loadMacKey(createIfMissing = true) ?: return@synchronized false
        val current = if (hasStoredRoster()) {
            val bytes = try {
                atomicFile.openRead().use { it.readBytesBounded(MAX_FILE_BYTES) }
            } catch (_: Exception) {
                return@synchronized false
            }
            decodeAndVerify(bytes, key) ?: return@synchronized false
        } else {
            emptyList()
        }

        val existing = current.firstOrNull { it.deviceId == candidate.deviceId }
        if (existing != null) {
            return@synchronized existing.fingerprint == candidate.fingerprint &&
                MessageDigest.isEqual(existing.publicKeyEncoded, candidate.publicKeyEncoded)
        }
        if (current.size >= MAX_PEERS) return@synchronized false
        persist(current + candidate, key)
    }

    fun revokePeer(deviceId: String): Boolean = synchronized(PROCESS_LOCK) {
        if (!isValidDeviceId(deviceId)) return@synchronized false
        if (!hasStoredRoster()) return@synchronized true
        val key = loadMacKey(createIfMissing = false) ?: return@synchronized false
        val bytes = try {
            atomicFile.openRead().use { it.readBytesBounded(MAX_FILE_BYTES) }
        } catch (_: Exception) {
            return@synchronized false
        }
        val current = decodeAndVerify(bytes, key) ?: return@synchronized false
        if (current.none { it.deviceId == deviceId }) return@synchronized true
        persist(current.filterNot { it.deviceId == deviceId }, key)
    }

    fun isTrusted(deviceId: String, fingerprint: String): Boolean = synchronized(PROCESS_LOCK) {
        if (!isValidDeviceId(deviceId) || !isValidFingerprint(fingerprint)) return@synchronized false
        listTrusted()?.any {
            it.deviceId == deviceId && it.fingerprint == fingerprint
        } == true
    }

    private fun persist(records: List<TrustedDeviceRecord>, key: SecretKey): Boolean {
        val payload = encodeRecords(records)
        val macBytes = try {
            Mac.getInstance(HMAC_ALGORITHM).run {
                init(key)
                doFinal(payload)
            }
        } catch (_: Exception) {
            payload.fill(0)
            return false
        }
        val envelope = try {
            ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.write(MAGIC)
                    out.writeInt(payload.size)
                    out.write(payload)
                    out.writeInt(macBytes.size)
                    out.write(macBytes)
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) {
            payload.fill(0)
            macBytes.fill(0)
            return false
        }
        payload.fill(0)
        macBytes.fill(0)
        if (envelope.size > MAX_FILE_BYTES) {
            envelope.fill(0)
            return false
        }
        var stream: FileOutputStream? = null
        return try {
            val output = atomicFile.startWrite()
            stream = output
            output.write(envelope)
            atomicFile.finishWrite(output)
            stream = null
            true
        } catch (_: Exception) {
            stream?.let { atomicFile.failWrite(it) }
            false
        } finally {
            envelope.fill(0)
        }
    }

    private fun decodeAndVerify(bytes: ByteArray, key: SecretKey): List<TrustedDeviceRecord>? {
        return try {
            DataInputStream(ByteArrayInputStream(bytes)).use { input ->
                val magic = ByteArray(MAGIC.size)
                input.readFully(magic)
                if (!MessageDigest.isEqual(magic, MAGIC)) return null
                val payloadSize = input.readInt()
                if (payloadSize !in 1..MAX_PAYLOAD_BYTES) return null
                val payload = ByteArray(payloadSize)
                input.readFully(payload)
                val macSize = input.readInt()
                if (macSize != MAC_BYTES) {
                    payload.fill(0)
                    return null
                }
                val suppliedMac = ByteArray(macSize)
                input.readFully(suppliedMac)
                if (input.read() != -1) {
                    payload.fill(0)
                    suppliedMac.fill(0)
                    return null
                }
                val expectedMac = Mac.getInstance(HMAC_ALGORITHM).run {
                    init(key)
                    doFinal(payload)
                }
                val authentic = MessageDigest.isEqual(expectedMac, suppliedMac)
                expectedMac.fill(0)
                suppliedMac.fill(0)
                if (!authentic) {
                    payload.fill(0)
                    return null
                }
                val records = decodeRecords(payload)
                payload.fill(0)
                records
            }
        } catch (_: Exception) {
            null
        } finally {
            bytes.fill(0)
        }
    }

    private fun encodeRecords(records: List<TrustedDeviceRecord>): ByteArray =
        ByteArrayOutputStream().use { buffer ->
            DataOutputStream(buffer).use { out ->
                out.writeInt(FORMAT_VERSION)
                val sorted = records.sortedBy { it.deviceId }
                out.writeInt(sorted.size)
                sorted.forEach { record ->
                    out.writeUTF(record.deviceId)
                    out.writeUTF(record.fingerprint)
                    out.writeInt(record.publicKeyEncoded.size)
                    out.write(record.publicKeyEncoded)
                    out.writeLong(record.approvedAtMillis)
                }
            }
            buffer.toByteArray()
        }

    private fun decodeRecords(payload: ByteArray): List<TrustedDeviceRecord>? =
        try {
            DataInputStream(ByteArrayInputStream(payload)).use { input ->
                if (input.readInt() != FORMAT_VERSION) return null
                val count = input.readInt()
                if (count !in 0..MAX_PEERS) return null
                val records = ArrayList<TrustedDeviceRecord>(count)
                repeat(count) {
                    val id = input.readUTF()
                    val fingerprint = input.readUTF()
                    val keySize = input.readInt()
                    if (keySize !in 1..MAX_PUBLIC_KEY_BYTES) return null
                    val publicKey = ByteArray(keySize)
                    input.readFully(publicKey)
                    val approvedAt = input.readLong()
                    val record = TrustedDeviceRecord(id, fingerprint, publicKey, approvedAt)
                    if (!isValidRecord(record) ||
                        records.any { it.deviceId == id }
                    ) return null
                    records += record
                }
                if (input.read() != -1) return null
                records
            }
        } catch (_: Exception) {
            null
        }

    private fun isValidRecord(record: TrustedDeviceRecord): Boolean {
        if (!isValidDeviceId(record.deviceId) ||
            !isValidFingerprint(record.fingerprint) ||
            record.approvedAtMillis <= 0 ||
            record.publicKeyEncoded.isEmpty() ||
            record.publicKeyEncoded.size > MAX_PUBLIC_KEY_BYTES
        ) return false
        val fingerprint = DeviceIdentityProtocol.fingerprint(record.publicKeyEncoded) ?: return false
        return fingerprint == record.fingerprint &&
            DeviceIdentityProtocol.deviceIdForFingerprint(fingerprint) == record.deviceId
    }

    private fun loadMacKey(createIfMissing: Boolean): SecretKey? {
        if (macAlias.isBlank() || macAlias.length > 128) return null
        return try {
            val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (store.containsAlias(macAlias)) {
                store.getKey(macAlias, null) as? SecretKey
            } else {
                if (!createIfMissing || hasStoredRoster()) return null
                val generator = KeyGenerator.getInstance(HMAC_ALGORITHM, ANDROID_KEYSTORE)
                generator.init(
                    KeyGenParameterSpec.Builder(
                        macAlias,
                        KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                    )
                        .setKeySize(256)
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                )
                generator.generateKey()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun hasStoredRoster(): Boolean {
        val base = atomicFile.baseFile
        return base.exists() ||
            File(base.path + ".bak").exists() ||
            File(base.path + ".new").exists()
    }

    private fun isValidDeviceId(value: String): Boolean =
        value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun isValidFingerprint(value: String): Boolean =
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun java.io.InputStream.readBytesBounded(maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val chunk = ByteArray(4096)
        var total = 0
        while (true) {
            val count = read(chunk)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw IllegalStateException("Trust store exceeds size limit")
            output.write(chunk, 0, count)
        }
        chunk.fill(0)
        return output.toByteArray()
    }

    private companion object {
        val PROCESS_LOCK = Any()
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val HMAC_ALGORITHM = "HmacSHA256"
        const val DEFAULT_MAC_ALIAS = "hubsync.trust.roster.hmac.v2"
        const val TRUST_FILE_NAME = "hubsync_trusted_devices.bin"
        const val FORMAT_VERSION = 1
        const val MAX_PEERS = 64
        const val MAX_PUBLIC_KEY_BYTES = 1024
        const val MAX_PAYLOAD_BYTES = 128 * 1024
        const val MAX_FILE_BYTES = 160 * 1024
        const val MAC_BYTES = 32
        val MAGIC = "HSTRUST1".toByteArray(Charsets.US_ASCII)
    }
}
