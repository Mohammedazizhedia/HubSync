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
 * App-private AtomicFile journal authenticated by an Android-Keystore HMAC key.
 * IDs are persisted when first registered, before a handshake can proceed, so
 * a copied invitation cannot be registered again after process restart.
 */
internal class AndroidPairingSessionReplayJournal(
    context: Context,
    private val macAlias: String = DEFAULT_MAC_ALIAS,
    fileName: String = FILE_NAME
) : PairingSessionReplayJournal {
    private val atomicFile = AtomicFile(File(context.noBackupFilesDir, fileName))

    override fun loadSeenSessionIds(): Set<String>? = synchronized(PROCESS_LOCK) {
        if (!hasStoredJournal()) return@synchronized emptySet()
        val key = loadMacKey(createIfMissing = false) ?: return@synchronized null
        val bytes = try {
            atomicFile.openRead().use { it.readBounded(MAX_FILE_BYTES) }
        } catch (_: Exception) {
            return@synchronized null
        }
        decodeAndVerify(bytes, key)
    }

    override fun recordSeenSessionId(sessionId: String): Boolean = synchronized(PROCESS_LOCK) {
        if (!isValidSessionId(sessionId)) return@synchronized false
        val key = loadMacKey(createIfMissing = true) ?: return@synchronized false
        val current = if (hasStoredJournal()) {
            val bytes = try {
                atomicFile.openRead().use { it.readBounded(MAX_FILE_BYTES) }
            } catch (_: Exception) {
                return@synchronized false
            }
            decodeAndVerify(bytes, key) ?: return@synchronized false
        } else emptySet()
        if (sessionId in current) return@synchronized false
        // Never evict a previously seen ID: doing so would make an old,
        // still-copyable invitation admissible again after the replay window rolls.
        // When the bounded journal is full, fail closed and require an explicit
        // identity/replay-state reset workflow rather than silently weakening replay protection.
        if (current.size >= MAX_SESSIONS) return@synchronized false
        val updated = LinkedHashSet(current)
        updated.add(sessionId)
        persist(updated, key)
    }

    private fun persist(ids: Set<String>, key: SecretKey): Boolean {
        val payload = try {
            ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { out ->
                    out.writeInt(FORMAT_VERSION)
                    out.writeInt(ids.size)
                    ids.forEach(out::writeUTF)
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) {
            return false
        }
        val macBytes = try {
            Mac.getInstance(HMAC_ALGORITHM).run { init(key); doFinal(payload) }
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
            stream?.let(atomicFile::failWrite)
            false
        } finally {
            envelope.fill(0)
        }
    }

    private fun decodeAndVerify(bytes: ByteArray, key: SecretKey): Set<String>? =
        try {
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
                val expectedMac = Mac.getInstance(HMAC_ALGORITHM).run { init(key); doFinal(payload) }
                val authentic = MessageDigest.isEqual(expectedMac, suppliedMac)
                expectedMac.fill(0)
                suppliedMac.fill(0)
                if (!authentic) {
                    payload.fill(0)
                    return null
                }
                val decoded = DataInputStream(ByteArrayInputStream(payload)).use { data ->
                    if (data.readInt() != FORMAT_VERSION) return null
                    val count = data.readInt()
                    if (count !in 0..MAX_SESSIONS) return null
                    val ids = LinkedHashSet<String>(count)
                    repeat(count) {
                        val id = data.readUTF()
                        if (!isValidSessionId(id) || !ids.add(id)) return null
                    }
                    if (data.read() != -1) return null
                    ids
                }
                payload.fill(0)
                decoded
            }
        } catch (_: Exception) {
            null
        } finally {
            bytes.fill(0)
        }

    private fun loadMacKey(createIfMissing: Boolean): SecretKey? {
        if (macAlias.isBlank() || macAlias.length > 128) return null
        return try {
            val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (store.containsAlias(macAlias)) {
                store.getKey(macAlias, null) as? SecretKey
            } else {
                if (!createIfMissing || hasStoredJournal()) return null
                KeyGenerator.getInstance(HMAC_ALGORITHM, ANDROID_KEYSTORE).apply {
                    init(
                        KeyGenParameterSpec.Builder(
                            macAlias,
                            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
                        ).setKeySize(256).setDigests(KeyProperties.DIGEST_SHA256).build()
                    )
                }.generateKey()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun hasStoredJournal(): Boolean {
        val base = atomicFile.baseFile
        return base.exists() || File(base.path + ".bak").exists() || File(base.path + ".new").exists()
    }

    private fun isValidSessionId(value: String): Boolean =
        value.length == 32 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun java.io.InputStream.readBounded(maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val chunk = ByteArray(4096)
        var total = 0
        while (true) {
            val count = read(chunk)
            if (count < 0) break
            total += count
            if (total > maxBytes) throw IllegalStateException("Replay journal exceeds size limit")
            output.write(chunk, 0, count)
        }
        chunk.fill(0)
        return output.toByteArray()
    }

    private companion object {
        val PROCESS_LOCK = Any()
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val HMAC_ALGORITHM = "HmacSHA256"
        const val DEFAULT_MAC_ALIAS = "hubsync.pairing.replay.hmac.v2"
        const val FILE_NAME = "hubsync_pairing_replay_v2.bin"
        const val FORMAT_VERSION = 1
        const val MAX_SESSIONS = 256
        const val MAX_PAYLOAD_BYTES = 16 * 1024
        const val MAX_FILE_BYTES = 20 * 1024
        const val MAC_BYTES = 32
        val MAGIC = "HS2REPL1".toByteArray(Charsets.US_ASCII)
    }
}
