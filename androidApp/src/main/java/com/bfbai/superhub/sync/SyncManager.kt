// Built with BFB.AI — Built For Benefits, by AI
package com.bfbai.superhub.sync

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Base64
import com.bfbai.superhub.service.tr
import com.bfbai.superhub.service.ShelfItem
import com.bfbai.superhub.utils.DiagLog
import com.bfbai.superhub.utils.PersonalNotesRepository
import com.bfbai.superhub.utils.HistoryRepository
import com.bfbai.superhub.utils.HistorySyncEligibility
import com.bfbai.superhub.utils.ItemKind
import com.bfbai.superhub.utils.PrivacyPolicy
import com.bfbai.superhub.utils.SecureStore
import com.bfbai.superhub.utils.SmartDetector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

const val DEFAULT_RELAY = "https://ntfy.sh"

internal data class PendingRelayReceipt(
    val messageId: String,
    val encryptedPayload: String,
    val createdAtMillis: Long
)

/** إعدادات المزامنة (محلية على الجهاز، وسر الربط مشفّر بـ Keystore) */
object SyncPrefs {
    private var p: SharedPreferences? = null

    @Volatile
    private var secretCache: String? = null

    @Synchronized
    fun init(ctx: Context) {
        if (p == null) p = ctx.applicationContext.getSharedPreferences("hubsync_sync", Context.MODE_PRIVATE)
    }

    private fun s(k: String, d: String): String = p?.getString(k, d) ?: d
    private fun b(k: String, d: Boolean): Boolean = p?.getBoolean(k, d) ?: d
    private fun putS(k: String, v: String) { p?.edit()?.putString(k, v)?.apply() }
    private fun putB(k: String, v: Boolean) { p?.edit()?.putBoolean(k, v)?.apply() }

    var enabled: Boolean
        get() = b("enabled", false)
        set(v) = putB("enabled", v)

    var lan: Boolean
        get() = b("lan", true)
        set(v) = putB("lan", v)

    var relay: Boolean
        get() = b("relay", true)
        set(v) = putB("relay", v)

    var images: Boolean
        get() = b("images", true)
        set(v) = putB("images", v)

    // لما يوصل نص من جهاز تاني، يتحط في الحافظة كمان
    var setClipboard: Boolean
        get() = b("set_clipboard", false)
        set(v) = putB("set_clipboard", v)

    var relayUrl: String
        get() = s("relay_url", DEFAULT_RELAY)
        set(v) {
            if (v != relayUrl) {
                putS("relay_url", v)
                // ntfy message IDs are scoped to a server/topic stream.
                cursor = ""
                receiptCursor = ""
            } else {
                putS("relay_url", v)
            }
        }

    var deviceName: String
        get() = s("device_name", Build.MODEL ?: "Device")
        set(v) = putS("device_name", v)

    // آخر رسالة اتعالجت من السيرفر الوسيط ("" = أول مرة)
    var cursor: String
        get() = s("cursor", "")
        set(v) = putS("cursor", v)

    /** Independent opaque ntfy cursor for authenticated delivery receipts. */
    var receiptCursor: String
        get() = s("receipt_cursor", "")
        set(v) = putS("receipt_cursor", v)

    val deviceId: String
        @Synchronized get() {
            var v = s("device_id", "")
            if (v.isEmpty()) {
                val bytes = ByteArray(4)
                SecureRandom().nextBytes(bytes)
                v = bytes.joinToString("") { "%02x".format(it) }
                putS("device_id", v)
            }
            return v
        }

    // ---------- سر الربط (مشفّر بـ Keystore) ----------

    private fun writeSecret(v: String, clearConsumedIds: Boolean = true): Boolean {
        val sp = p ?: return false
        if (v.isEmpty()) {
            // Pairing-scoped deduplication state is cleared atomically with unpair.
            return sp.edit().remove("secret_enc").remove("secret")
                .remove("consumed_message_ids").remove("received_content_message_ids")
                .remove("pending_relay_receipts").remove("receipt_cursor").commit()
        }
        val enc = SecureStore.encrypt(v)
        return if (enc != null) {
            // A new pairing must not inherit message IDs from the previous peer.
            // Legacy-secret migration preserves the existing pairing's deduplication window.
            val editor = sp.edit().putString("secret_enc", enc).remove("secret")
            if (clearConsumedIds) {
                editor.remove("consumed_message_ids")
                    .remove("received_content_message_ids")
                    .remove("pending_relay_receipts")
                    .remove("receipt_cursor")
            }
            editor.commit()
        } else {
            DiagLog.d("sync", "keystore unavailable; refusing plaintext secret storage")
            false
        }
    }

    private fun isValidPairingSecret(value: String): Boolean {
        if (value.isEmpty()) return true
        return try {
            val bytes = Base64.decode(value, Base64.NO_WRAP or Base64.URL_SAFE)
            try {
                bytes.size == 32
            } finally {
                bytes.fill(0)
            }
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    @Synchronized
    fun setSecret(v: String): Boolean {
        if (!isValidPairingSecret(v)) {
            DiagLog.d("sync", "refusing invalid pairing secret")
            return false
        }
        if (!writeSecret(v)) {
            // Preserve the previous in-memory value on failure. In particular, a
            // failed unpair must not look successful and then resurrect after restart.
            return false
        }
        secretCache = v
        // Invalidate any previously derived material immediately on every successful
        // secret replacement/removal; the next crypto operation derives from the new value.
        clearDerivedKey()
        return true
    }

    var secret: String
        @Synchronized get() {
            secretCache?.let { return it }
            val sp = p ?: return ""
            val enc = sp.getString("secret_enc", null)
            if (enc != null) {
                // An encrypted value that cannot be decrypted is not silently replaced
                // with a legacy/plaintext value.
                // A null result can mean Android Keystore is temporarily unavailable.
                // Do not cache that transient failure as an unpaired state: allow a later
                // read in this process to retry decryption when Keystore recovers.
                val decrypted = SecureStore.decrypt(enc) ?: return ""
                val valid = if (isValidPairingSecret(decrypted)) decrypted else ""
                secretCache = valid
                if (valid.isEmpty()) {
                    DiagLog.d("sync", "stored encrypted pairing secret is invalid")
                }
                return valid
            }

            val legacy = sp.getString("secret", "") ?: ""
            if (legacy.isEmpty()) {
                secretCache = ""
                return ""
            }

            // Fail closed: malformed legacy data remains on disk for diagnosis/recovery,
            // but is never migrated or used as an active pairing secret.
            if (!isValidPairingSecret(legacy)) {
                DiagLog.d("sync", "legacy pairing secret is invalid; sync remains unpaired")
                secretCache = ""
                return ""
            }

            // Keep valid legacy data on disk for a later retry, but do not use it
            // until Keystore migration has been durably committed.
            if (!writeSecret(legacy, clearConsumedIds = false)) {
                DiagLog.d("sync", "legacy pairing secret migration pending; sync remains unpaired")
                return ""
            }
            secretCache = legacy
            return legacy
        }
        set(v) {
            setSecret(v)
        }

    /**
     * Load the bounded, ordered set of message IDs whose payloads were durably consumed.
     * This is persisted separately from transport cursors so LAN and Relay share dedup state.
     */
    @Synchronized
    fun loadConsumedMessageIds(): List<String> {
        val raw = p?.getString("consumed_message_ids", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val ids = LinkedHashSet<String>()
            for (index in 0 until array.length()) {
                val id = array.optString(index, "")
                if (SyncMessagePolicy.isValidLanMessageId(id)) {
                    ids.add(id)
                    while (ids.size > 500) ids.remove(ids.first())
                }
            }
            ids.toList()
        } catch (_: Exception) {
            DiagLog.d("sync", "stored consumed-message ID cache is invalid")
            emptyList()
        }
    }

    /** Commit a consumed ID before acknowledging it to a LAN sender or advancing Relay. */
    @Synchronized
    fun persistConsumedMessageId(id: String): Boolean {
        if (!SyncMessagePolicy.isValidLanMessageId(id)) return false
        val ids = LinkedHashSet(loadConsumedMessageIds())
        ids.add(id)
        while (ids.size > 500) ids.remove(ids.first())
        val array = JSONArray()
        ids.forEach { array.put(it) }
        return p?.edit()?.putString("consumed_message_ids", array.toString())?.commit() ?: false
    }

    /** IDs whose actual content has been durably stored; distinct from consumed/rejected IDs. */
    @Synchronized
    fun loadReceivedContentMessageIds(): List<String> {
        val raw = p?.getString("received_content_message_ids", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val ids = LinkedHashSet<String>()
            for (index in 0 until array.length()) {
                val id = array.optString(index, "")
                if (SyncMessagePolicy.isValidLanMessageId(id)) {
                    ids.add(id)
                    while (ids.size > 500) ids.remove(ids.first())
                }
            }
            ids.toList()
        } catch (_: Exception) {
            DiagLog.d("sync", "stored received-content ID cache is invalid")
            emptyList()
        }
    }

    /** Commit the content-persisted marker before emitting a recipient receipt. */
    @Synchronized
    fun persistReceivedContentMessageId(id: String): Boolean {
        if (!SyncMessagePolicy.isValidLanMessageId(id)) return false
        val ids = LinkedHashSet(loadReceivedContentMessageIds())
        ids.add(id)
        while (ids.size > 500) ids.remove(ids.first())
        val array = JSONArray()
        ids.forEach { array.put(it) }
        return p?.edit()?.putString("received_content_message_ids", array.toString())?.commit() ?: false
    }

    private const val MAX_PENDING_RELAY_RECEIPTS = 100

    /** Small encrypted receipts are journaled before publication so transient outages survive process death. */
    @Synchronized
    internal fun loadPendingRelayReceipts(): List<PendingRelayReceipt> {
        val raw = p?.getString("pending_relay_receipts", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val byId = LinkedHashMap<String, PendingRelayReceipt>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index)
                    ?: throw IllegalStateException("Invalid pending receipt entry")
                val messageId = item.optString("messageId", "")
                val payload = item.optString("payload", "")
                val createdAt = item.optLong("createdAt", 0L)
                if (!SyncMessagePolicy.isValidLanMessageId(messageId) ||
                    payload.isEmpty() || payload.length > 2048 || createdAt <= 0L
                ) throw IllegalStateException("Invalid pending receipt fields")
                if (byId.put(messageId, PendingRelayReceipt(messageId, payload, createdAt)) != null) {
                    throw IllegalStateException("Duplicate pending receipt ID")
                }
                if (byId.size > MAX_PENDING_RELAY_RECEIPTS) {
                    throw IllegalStateException("Pending receipt journal exceeds configured limit")
                }
            }
            byId.values.toList()
        } catch (e: Exception) {
            DiagLog.d("sync", "pending Relay receipt journal is invalid; preserving it")
            throw IllegalStateException("Pending Relay receipt journal is corrupt", e)
        }
    }

    @Synchronized
    fun enqueuePendingRelayReceipt(messageId: String, encryptedPayload: String, createdAtMillis: Long): Boolean {
        if (!SyncMessagePolicy.isValidLanMessageId(messageId) ||
            encryptedPayload.isEmpty() || encryptedPayload.length > 2048 || createdAtMillis <= 0L
        ) return false
        val current = try {
            loadPendingRelayReceipts().toMutableList()
        } catch (_: Exception) {
            return false
        }
        val existing = current.firstOrNull { it.messageId == messageId }
        // Reuse the first durable ciphertext/nonce on duplicate delivery attempts.
        if (existing != null) return true
        if (current.size >= MAX_PENDING_RELAY_RECEIPTS) {
            DiagLog.d("sync", "pending Relay receipt journal is full")
            return false
        }
        current.add(PendingRelayReceipt(messageId, encryptedPayload, createdAtMillis))
        val array = JSONArray()
        current.forEach { receipt ->
            array.put(JSONObject().apply {
                put("messageId", receipt.messageId)
                put("payload", receipt.encryptedPayload)
                put("createdAt", receipt.createdAtMillis)
            })
        }
        return p?.edit()?.putString("pending_relay_receipts", array.toString())?.commit() ?: false
    }

    @Synchronized
    fun removePendingRelayReceipt(messageId: String, encryptedPayload: String): Boolean {
        val current = try {
            loadPendingRelayReceipts()
        } catch (_: Exception) {
            return false
        }
        val existing = current.firstOrNull { it.messageId == messageId } ?: return true
        if (existing.encryptedPayload != encryptedPayload) return false
        val array = JSONArray()
        current.filterNot { it.messageId == messageId }.forEach { receipt ->
            array.put(JSONObject().apply {
                put("messageId", receipt.messageId)
                put("payload", receipt.encryptedPayload)
                put("createdAt", receipt.createdAtMillis)
            })
        }
        return p?.edit()?.putString("pending_relay_receipts", array.toString())?.commit() ?: false
    }

    @Synchronized
    fun hasLegacySecretPendingMigration(): Boolean {
        val sp = p ?: return false
        return sp.getString("secret_enc", null) == null &&
            !sp.getString("secret", "").isNullOrEmpty()
    }

    // ---------- اشتقاق المفتاح واسم الغرفة (HKDF) ----------

    private var kFor = ""
    private var kKey = ByteArray(0)
    private var kRoom = ""

    private fun clearDerivedKey() {
        kKey.fill(0)
        kKey = ByteArray(0)
        kRoom = ""
        kFor = ""
    }

    @Synchronized
    private fun derive() {
        val sec = secret
        if (sec.isEmpty()) {
            clearDerivedKey()
            return
        }
        if (sec == kFor) return
        kKey.fill(0)
        kKey = ByteArray(0)
        kRoom = ""
        kFor = ""
        val ikm = try {
            Base64.decode(sec, Base64.NO_WRAP or Base64.URL_SAFE)
        } catch (_: IllegalArgumentException) {
            clearDerivedKey()
            DiagLog.d("sync", "invalid pairing secret; key derivation skipped")
            return
        }
        try {
            if (ikm.size != 32) {
                clearDerivedKey()
                DiagLog.d("sync", "invalid pairing secret length; key derivation skipped")
                return
            }
            val nextKey = SyncCrypto.hkdf(ikm, "key")
            val roomBytes = SyncCrypto.hkdf(ikm, "room")
            val nextRoom = try {
                roomBytes.copyOf(16).joinToString("") { "%02x".format(it) }
            } finally {
                roomBytes.fill(0)
            }
            kKey = nextKey
            kRoom = nextRoom
            kFor = sec
        } finally {
            ikm.fill(0)
        }
    }

    @Synchronized
    fun key(): ByteArray {
        derive()
        // Never expose the mutable cache: callers receive an independent key copy.
        return kKey.copyOf()
    }

    @Synchronized
    fun roomId(): String {
        derive()
        return kRoom
    }

    fun topic(): String = "hs-" + roomId()

    fun paired(): Boolean = secret.isNotEmpty()

    fun newSecret(): Boolean {
        val bytes = ByteArray(32)
        return try {
            SecureRandom().nextBytes(bytes)
            val saved = setSecret(Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE))
            if (saved) cursor = ""
            saved
        } finally {
            bytes.fill(0)
        }
    }

    fun pairingCode(): String {
        val currentSecret = secret
        if (currentSecret.isEmpty()) return ""
        val o = JSONObject()
        o.put("v", 1)
        o.put("s", currentSecret)
        o.put("r", relayUrl)
        return "HUBSYNC1:" + Base64.encodeToString(o.toString().toByteArray(), Base64.NO_WRAP or Base64.URL_SAFE)
    }

    fun applyPairingCode(code: String): Boolean {
        return try {
            val c = code.trim().replace("\\s".toRegex(), "")
            if (!c.startsWith("HUBSYNC1:")) return false
            val o = JSONObject(String(Base64.decode(c.removePrefix("HUBSYNC1:"), Base64.NO_WRAP or Base64.URL_SAFE)))
            if (o.optInt("v", -1) != 1) return false
            val sec = o.getString("s")
            // Reuse the validating decoder that also zeroes its temporary byte array.
            if (!isValidPairingSecret(sec)) return false
            // Do not mutate relay/cursor or report success until the secret is durable.
            if (!setSecret(sec)) return false
            val r = o.optString("r", "")
            if (r.startsWith("https://")) relayUrl = r
            cursor = ""
            true
        } catch (e: Exception) {
            false
        }
    }

    fun unpair(): Boolean {
        enabled = false
        cursor = ""
        return setSecret("")
    }
}

/** AES-256-GCM + HKDF-SHA256: المفتاح عند الأجهزة بس، والسيرفر بيشوف نص مشفّر */
object SyncCrypto {
    private val rnd = SecureRandom()
    private val AAD = "hubsync1".toByteArray()
    private val SALT = "hubsync-v1".toByteArray()

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val m = Mac.getInstance("HmacSHA256")
        m.init(SecretKeySpec(key, "HmacSHA256"))
        return m.doFinal(data)
    }

    // HKDF (extract + expand لبلوك واحد = 32 بايت)
    fun hkdf(ikm: ByteArray, info: String): ByteArray {
        val prk = hmac(SALT, ikm)
        return try {
            hmac(prk, info.toByteArray() + byteArrayOf(1))
        } finally {
            prk.fill(0)
        }
    }

    fun enc(plain: ByteArray): String {
        val iv = ByteArray(12)
        rnd.nextBytes(iv)
        val keyBytes = SyncPrefs.key()
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
            c.updateAAD(AAD)
            Base64.encodeToString(iv + c.doFinal(plain), Base64.NO_WRAP)
        } finally {
            keyBytes.fill(0)
        }
    }

    fun dec(line: String): ByteArray? {
        var keyBytes: ByteArray? = null
        return try {
            val all = Base64.decode(line.trim(), Base64.NO_WRAP)
            if (all.size < 29) return null
            val keyMaterial = SyncPrefs.key()
            keyBytes = keyMaterial
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(keyMaterial, "AES"),
                GCMParameterSpec(128, all.copyOfRange(0, 12))
            )
            c.updateAAD(AAD)
            c.doFinal(all.copyOfRange(12, all.size))
        } catch (e: Exception) {
            null
        } finally {
            keyBytes?.fill(0)
        }
    }
}

/**
 * المزامنة: نفس الواي فاي مباشرة (NSD + سوكيت) + عبر النت (ntfy) + حزمة يدوية.
 * شكل الرسالة المشفّرة: [4 بايت طول الترويسة][ترويسة JSON][المحتوى]
 */
object SyncManager {

    private const val MAX_IMAGE = 4 * 1024 * 1024
    private const val MAX_TEXT = 90_000
    // Covers the largest supported encrypted image envelope plus ntfy JSON framing.
    private const val MAX_RELAY_EVENT_LINE_CHARS = 8_000_000
    private const val MAX_RELAY_RECEIPT_LINE_CHARS = 64 * 1024

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    @Volatile
    private var outboxStore: DurableOutboxStore? = null
    private var backfillLedgerStore: LegacyBackfillLedgerStore? = null
    @Volatile
    private var started = false
    @Volatile
    private var lifecycleGeneration = 0L
    private val transportMutex = Mutex()
    private var watchJob: Job? = null
    private var pollJob: Job? = null
    private var receiptPollJob: Job? = null
    private var receiptPublishJob: Job? = null
    private var lanAcceptJob: Job? = null
    private val clientSockets = ConcurrentHashMap.newKeySet<Socket>()
    private val outgoingSockets = ConcurrentHashMap.newKeySet<Socket>()
    private val outgoingConnections = ConcurrentHashMap.newKeySet<HttpURLConnection>()
    private val attachmentConnections = ConcurrentHashMap.newKeySet<HttpURLConnection>()
    private val transportJobs = ConcurrentHashMap.newKeySet<Job>()

    @Volatile
    private var relayConn: HttpURLConnection? = null
    @Volatile
    private var receiptRelayConn: HttpURLConnection? = null

    private val seenKeys = HashSet<String>()
    private val seenIds = LinkedHashSet<String>()
    private val consumedIds = LinkedHashSet<String>()
    private val receivedContentIds = LinkedHashSet<String>()
    private val inFlightIds = ConcurrentHashMap.newKeySet<String>()
    private val remoteTexts = HashMap<String, Long>()
    private val peers = ConcurrentHashMap<String, String>()
    private val peerNames = LanPeerRoster()
    private val _lanPeers = MutableStateFlow<List<LanPeerInfo>>(emptyList())
    internal val lanPeers: StateFlow<List<LanPeerInfo>> = _lanPeers.asStateFlow()

    private fun publishLanPeers() {
        _lanPeers.value = peerNames.snapshot()
    }

    private fun rememberSeenId(id: String) {
        synchronized(seenIds) {
            seenIds.add(id)
            while (seenIds.size > 500) seenIds.remove(seenIds.first())
        }
    }

    /** Persist before treating an incoming message as consumed/acknowledgeable. */
    private fun consumeMessageId(id: String): SyncReceiveOutcome {
        synchronized(consumedIds) {
            if (id in consumedIds) {
                rememberSeenId(id)
                return SyncReceiveOutcome.CONSUMED
            }
            if (!SyncPrefs.persistConsumedMessageId(id)) {
                DiagLog.d("sync", "could not persist consumed message ID")
                return SyncReceiveOutcome.RETRY
            }
            consumedIds.add(id)
            while (consumedIds.size > 500) consumedIds.remove(consumedIds.first())
            rememberSeenId(id)
            return SyncReceiveOutcome.CONSUMED
        }
    }

    private var server: ServerSocket? = null
    private var nsd: NsdManager? = null
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null
    private val resolveQ = java.util.ArrayDeque<NsdServiceInfo>()
    private var resolving = false

    private var relayState = "-"
    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status.asStateFlow()

    private fun active(): Boolean = SyncPrefs.enabled && SyncPrefs.paired()

    fun refresh() {
        _status.value = when {
            !SyncPrefs.paired() -> tr("غير مربوط", "Not paired")
            !SyncPrefs.enabled -> tr("متوقفة", "Off")
            else -> "LAN: ${peers.size} • " + tr("النت", "Internet") + ": $relayState"
        }
    }

    @Synchronized
    fun start(ctx: Context) {
        // Keep the active store instance: replacing it while transport jobs are alive
        // would leave those jobs holding a different in-memory journal snapshot.
        if (started) return
        SyncPrefs.init(ctx)
        PersonalNotesRepository.init(ctx)
        scope.launch { runCatching { PersonalNotesRepository.load() } }
        app = ctx.applicationContext
        outboxStore = DurableOutboxStore(ctx.applicationContext)
        backfillLedgerStore = LegacyBackfillLedgerStore(ctx.applicationContext)
        synchronized(consumedIds) {
            consumedIds.clear()
            consumedIds.addAll(SyncPrefs.loadConsumedMessageIds())
        }
        synchronized(receivedContentIds) {
            receivedContentIds.clear()
            receivedContentIds.addAll(SyncPrefs.loadReceivedContentMessageIds())
        }
        lifecycleGeneration++
        started = true
        watchJob = scope.launch { watch() }
        restart()
    }

    @Synchronized
    fun stop() {
        lifecycleGeneration++
        started = false
        watchJob?.cancel()
        watchJob = null
        stopTransports()
    }

    @Synchronized
    fun restart() {
        if (!started) return
        // Invalidate callbacks and transport jobs from the previous configuration
        // before rebuilding transports under a fresh lifecycle generation.
        lifecycleGeneration++
        // Pairing may have changed while the process stayed alive. Refresh the
        // pairing-scoped journal and discard stale in-memory IDs before transports restart.
        synchronized(consumedIds) {
            consumedIds.clear()
            consumedIds.addAll(SyncPrefs.loadConsumedMessageIds())
        }
        synchronized(receivedContentIds) {
            receivedContentIds.clear()
            receivedContentIds.addAll(SyncPrefs.loadReceivedContentMessageIds())
        }
        synchronized(seenIds) { seenIds.clear() }
        val generation = lifecycleGeneration
        scope.launch { rebuild(generation) }
    }

    private suspend fun rebuild(generation: Long) {
        transportMutex.withLock {
            val previous = synchronized(this) {
                if (!started || generation != lifecycleGeneration) return@withLock
                val currentPolls = listOfNotNull(pollJob, receiptPollJob)
                val currentTransportJobs = transportJobs.toList()
                stopTransports()
                Pair(currentPolls, currentTransportJobs)
            }
            // Join cancelled transport writers before recovering IN_FLIGHT records;
            // otherwise a late HTTP completion could race the journal reset.
            previous.first.forEach { it.cancelAndJoin() }
            previous.second.forEach { it.cancelAndJoin() }
            synchronized(this) {
                // Recover any attempt interrupted by the previous transport generation.
                try {
                    outboxStore?.load()
                    if (outboxStore?.resetInFlight() == false) {
                        DiagLog.d("sync", "could not reset interrupted outbox attempts")
                    }
                } catch (e: Exception) {
                    DiagLog.d("sync", "outbox recovery failed: ${e.javaClass.simpleName}")
                }
                // Serialize the final generation check/start against stop() and start().
                if (started && generation == lifecycleGeneration && active()) {
                    startTransports()
                }
                refresh()
            }
        }
    }

    private fun startTransports() {
        if (SyncPrefs.lan) startLan()
        if (SyncPrefs.relay) {
            startRelay()
            drainOutboxRelay()
            drainPendingRelayReceipts(lifecycleGeneration)
        }
    }

    /** Re-publish persisted envelopes with their original message IDs after process restart. */
    private fun drainOutboxRelay() {
        val store = outboxStore ?: return
        val records = try { store.pending() } catch (e: Exception) {
            DiagLog.d("sync", "outbox relay recovery unavailable: ${e.javaClass.simpleName}")
            return
        }
        for (record in records) {
            if (!started || !active()) return
            val bytes = store.readPayload(record.messageId) ?: continue
            val line = try { String(bytes, Charsets.UTF_8) } catch (_: Exception) { continue }
            if (record.state == OutboxState.PENDING) {
                if (!store.transition(record.messageId, OutboxState.IN_FLIGHT)) continue
            }
            sendRelay(line, record.messageId)
        }
    }

    /** Send durable pending envelopes to a newly discovered LAN peer without disk I/O on NSD callbacks. */
    private fun drainOutboxLan() {
        val generation = lifecycleGeneration
        val job = scope.launch {
            val store = outboxStore ?: return@launch
            val records = try {
                store.load().filter {
                    it.state == OutboxState.PENDING ||
                        it.state == OutboxState.IN_FLIGHT ||
                        it.state == OutboxState.PUBLISHED_TO_RELAY
                }
            } catch (e: Exception) {
                DiagLog.d("sync", "outbox LAN recovery unavailable: ${e.javaClass.simpleName}")
                return@launch
            }
            for (record in records) {
                if (!started || generation != lifecycleGeneration || !active() || peers.isEmpty()) return@launch
                val bytes = store.readPayload(record.messageId) ?: continue
                val line = try { String(bytes, Charsets.UTF_8) } catch (_: Exception) { continue }
                if (record.state == OutboxState.PENDING) {
                    if (!store.transition(record.messageId, OutboxState.IN_FLIGHT)) continue
                }
                sendLan(
                    line = line,
                    messageId = record.messageId,
                    onAcknowledged = {
                        if (!commitLegacyBackfillDelivery(record.messageId)) {
                            DiagLog.d("sync", "legacy backfill recovery receipt retained until ledger commit")
                        } else {
                            try { store.transition(record.messageId, OutboxState.DELIVERED) }
                            catch (e: Exception) { DiagLog.d("sync", "outbox LAN recovery receipt failed: ${e.javaClass.simpleName}") }
                        }
                    },
                    onUnconfirmed = {
                        if (!SyncPrefs.relay || !active()) {
                            try { store.transition(record.messageId, OutboxState.PENDING) }
                            catch (e: Exception) { DiagLog.d("sync", "outbox LAN recovery pending reset failed: ${e.javaClass.simpleName}") }
                        }
                    }
                )
            }
        }
        transportJobs.add(job)
        job.invokeOnCompletion { transportJobs.remove(job) }
    }

    private fun stopTransports() {
        pollJob?.cancel()
        pollJob = null
        receiptPollJob?.cancel()
        receiptPollJob = null
        receiptPublishJob?.cancel()
        receiptPublishJob = null
        try { relayConn?.disconnect() } catch (e: Exception) { }
        relayConn = null
        try { receiptRelayConn?.disconnect() } catch (e: Exception) { }
        receiptRelayConn = null
        lanAcceptJob?.cancel()
        lanAcceptJob = null
        try { server?.close() } catch (e: Exception) { }
        server = null
        for (socket in clientSockets) {
            try { socket.close() } catch (e: Exception) { }
        }
        clientSockets.clear()
        for (socket in outgoingSockets) {
            try { socket.close() } catch (e: Exception) { }
        }
        outgoingSockets.clear()
        for (connection in outgoingConnections) {
            try { connection.disconnect() } catch (e: Exception) { }
        }
        outgoingConnections.clear()
        for (connection in attachmentConnections) {
            try { connection.disconnect() } catch (e: Exception) { }
        }
        attachmentConnections.clear()
        transportJobs.toList().forEach { it.cancel() }
        transportJobs.clear()
        val m = nsd
        if (m != null) {
            try { discListener?.let { m.stopServiceDiscovery(it) } } catch (e: Exception) { }
            try { regListener?.let { m.unregisterService(it) } } catch (e: Exception) { }
        }
        discListener = null
        regListener = null
        nsd = null
        peers.clear()
        peerNames.clear()
        publishLanPeers()
        synchronized(resolveQ) { resolveQ.clear(); resolving = false }
        relayState = "-"
    }

    // ---------- مراقبة العناصر الجديدة وإرسالها ----------

    private suspend fun watch() {
        var baselined = false
        combine(HistoryRepository.items, HistoryRepository.loaded) { a, b -> Pair(a, b) }
            .collect { (list, loaded) ->
                if (!loaded) return@collect
                if (!baselined) {
                    baselined = true
                    for (item in list) seenKeys.add(HistoryRepository.keyOf(item))
                    return@collect
                }
                val now = System.currentTimeMillis()
                for (item in list) {
                    if (!seenKeys.add(HistoryRepository.keyOf(item))) continue
                    if (!HistorySyncEligibility.shouldAutoSync(
                            captureEligible = item.captureEligible,
                            remote = HistoryRepository.isRemote(item),
                            active = active(),
                            privateMode = PrivacyPolicy.isPrivateMode()
                        )) continue

                    val generation = lifecycleGeneration
                    if (!started || !active()) continue
                    val path = item.imagePath
                    if (path != null) {
                        if (SyncPrefs.images) {
                            val imageJob = scope.launch { sendImage(item, generation) }
                            transportJobs.add(imageJob)
                            imageJob.invokeOnCompletion { transportJobs.remove(imageJob) }
                        }
                        continue
                    }
                    if (item.text.length > MAX_TEXT) continue
                    // أكواد التحقق ما بتتزامنش أبداً
                    if (item.text.length <= 1000 && SmartDetector.detect(item.text).kind == ItemKind.OTP) continue
                    val rt = synchronized(remoteTexts) { remoteTexts[item.text] }
                    if (rt != null && now - rt < 60_000L) continue
                    val body = item.text.toByteArray(Charsets.UTF_8)
                    val originId = SyncPrefs.deviceId
                    val itemKey = CardSyncIdentity.create(originId, item.timestamp, "txt", body)
                    if (!HistoryRepository.setSyncIdentityAndAwait(item, originId, itemKey)) continue
                    dispatch("txt", item.source, item.timestamp, body, null, generation, originId, itemKey)
                }
            }
    }

    private suspend fun sendImage(item: ShelfItem, generation: Long) {
        try {
            if (!started || generation != lifecycleGeneration || !active()) return
            val path = item.imagePath ?: return
            val f = File(path)
            if (!f.exists()) return
            if (f.length() > MAX_IMAGE) {
                DiagLog.d("sync", "image too big to sync: ${f.length()}")
                return
            }
            val ext = f.extension.lowercase().let { if (it in setOf("jpg", "png", "webp", "gif")) it else "jpg" }
            val body = f.readBytes()
            // Recheck after file I/O: stop/unpair may have happened while reading.
            if (!started || generation != lifecycleGeneration || !active()) return
            val originId = SyncPrefs.deviceId
            val itemKey = CardSyncIdentity.create(originId, item.timestamp, "img", body)
            if (!HistoryRepository.setSyncIdentityAndAwait(item, originId, itemKey)) return
            dispatch("img", item.source, item.timestamp, body, ext, generation, originId, itemKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            DiagLog.d("sync", "image send failed: ${e.javaClass.simpleName}")
        }
    }

    private fun pack(header: JSONObject, body: ByteArray): String {
        val h = header.toString().toByteArray()
        val buf = ByteBuffer.allocate(4 + h.size + body.size)
        buf.putInt(h.size)
        buf.put(h)
        buf.put(body)
        return SyncCrypto.enc(buf.array())
    }

    /** Commit a legacy backfill delivery marker before allowing the transient outbox row to be removed. */
    private fun commitLegacyBackfillDelivery(messageId: String): Boolean {
        if (!messageId.contains(":legacy:")) return true
        val ledger = backfillLedgerStore ?: return false
        return try {
            val entry = ledger.load().firstOrNull { it.messageId == messageId } ?: return false
            ledger.markDelivered(entry.itemKey)
        } catch (e: Exception) {
            DiagLog.d("sync", "legacy backfill delivery ledger unavailable: ${e.javaClass.simpleName}")
            false
        }
    }
    private fun dispatch(
        kind: String, source: String, ts: Long, body: ByteArray, ext: String?,
        generation: Long = lifecycleGeneration,
        syncOriginDeviceId: String? = null, syncItemKey: String? = null
    ) {
        // Never start a new send from a stale watcher/image task or after unpair.
        if (!started || generation != lifecycleGeneration || !active()) return
        // The timestamp remains the freshness clock; a random nonce makes the opaque
        // message ID unique even if two events share a millisecond or the wall clock rolls back.
        val id = SyncMessagePolicy.messageId(SyncPrefs.deviceId, ts, UUID.randomUUID().toString())
        val h = JSONObject()
        h.put("i", id)
        h.put("d", SyncPrefs.deviceId)
        h.put("n", SyncPrefs.deviceName)
        h.put("t", ts)
        h.put("k", kind)
        h.put("s", source)
        if (ext != null) h.put("e", ext)
        if (syncOriginDeviceId != null && syncItemKey != null && CardSyncIdentity.isValidDeviceId(syncOriginDeviceId) && CardSyncIdentity.isValidItemKey(syncItemKey)) {
            h.put("o", syncOriginDeviceId); h.put("q", syncItemKey)
        }
        val line = pack(h, body)
        val generationAtEnqueue = generation
        // Disk persistence happens on the IO-backed scope before either transport starts.
        // A failed enqueue is a hard stop: never send an envelope that cannot be retried.
        val enqueueJob = scope.launch {
            if (!started || generationAtEnqueue != lifecycleGeneration || !active()) return@launch
            val store = outboxStore ?: return@launch
            val record = try {
                store.enqueue(id, line.toByteArray(Charsets.UTF_8), System.currentTimeMillis())
            } catch (e: Exception) {
                DiagLog.d("sync", "outbox enqueue failed: ${e.javaClass.simpleName}")
                null
            }
            if (record == null) {
                DiagLog.d("sync", "outbox full or persistence failed; send withheld")
                return@launch
            }
            rememberSeenId(id)
            val useLan = SyncPrefs.lan
            val useRelay = SyncPrefs.relay
            DiagLog.d("sync", "queued $kind ${body.size}B before transport lan=$useLan relay=$useRelay")
            if (!useLan && !useRelay) return@launch
            store.transition(id, OutboxState.IN_FLIGHT)
            if (!started || generationAtEnqueue != lifecycleGeneration || !active()) return@launch
            if (useLan && peers.isNotEmpty()) sendLan(
                line = line,
                messageId = id,
                onAcknowledged = {
                    // A matching LAN ACK confirms the peer persisted this message.
                    if (!commitLegacyBackfillDelivery(id)) {
                        DiagLog.d("sync", "legacy backfill LAN receipt retained until ledger commit")
                    } else {
                        try { store.transition(id, OutboxState.DELIVERED) }
                        catch (e: Exception) { DiagLog.d("sync", "outbox LAN receipt persist failed: ${e.javaClass.simpleName}") }
                    }
                },
                onUnconfirmed = {
                    // Preserve a concurrent Relay publication state.
                    if (!SyncPrefs.relay || !active()) {
                        try { store.transition(id, OutboxState.PENDING) }
                        catch (e: Exception) { DiagLog.d("sync", "outbox LAN pending reset failed: ${e.javaClass.simpleName}") }
                    }
                }
            )
            if (useRelay) sendRelay(line, id)
        }
        transportJobs.add(enqueueJob)
        enqueueJob.invokeOnCompletion { transportJobs.remove(enqueueJob) }
    }

    fun sendTest() {
        val t = "HubSync test " + java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        dispatch("txt", "test", System.currentTimeMillis(), t.toByteArray(), null, lifecycleGeneration)
    }

    fun sendCardName(item: ShelfItem, name: String?, updatedAt: Long): Boolean {
        if (!started || !active()) return false
        val originId = item.syncOriginDeviceId ?: return false
        val itemKey = item.syncItemKey ?: return false
        if (!CardSyncIdentity.isValidDeviceId(originId) || !CardSyncIdentity.isValidItemKey(itemKey) || updatedAt <= 0L) return false
        val label = name?.trim()?.take(48)?.takeIf { it.isNotEmpty() }.orEmpty()
        dispatch("name", "card-name", updatedAt, label.toByteArray(Charsets.UTF_8), null, lifecycleGeneration, originId, itemKey)
        return true
    }

    /** Explicit user action: send a typed note envelope to paired HubSync peers, never to clipboard history. */
    fun sendPersonalNote(title: String, body: String, createdAt: Long, modifiedAt: Long): Boolean {
        if (!started || !active()) return false
        val payload = PersonalNoteTransferProtocol.encode(title, body, createdAt, modifiedAt) ?: return false
        dispatch("note", "personal-note", System.currentTimeMillis(), payload, null, lifecycleGeneration)
        payload.fill(0)
        return true
    }

    // ---------- الاستقبال ----------

    private sealed class RemoteImageSaveResult {
        data class Saved(val path: String) : RemoteImageSaveResult()
        object Invalid : RemoteImageSaveResult()
        object Retry : RemoteImageSaveResult()
    }

    private sealed class AttachmentDownloadResult {
        data class Downloaded(val body: String) : AttachmentDownloadResult()
        object Rejected : AttachmentDownloadResult()
        object Retry : AttachmentDownloadResult()
    }

    private suspend fun handleLine(
        line: String,
        viaLan: Boolean,
        onMessageId: (String) -> Unit = {},
        onPersistedMessage: (String, String) -> Boolean = { _, _ -> true }
    ): SyncReceiveOutcome {
        val raw = SyncCrypto.dec(line) ?: return SyncReceiveOutcome.CONSUMED
        if (raw.size < 6) return SyncReceiveOutcome.CONSUMED
        val hl = ByteBuffer.wrap(raw).getInt(0)
        if (hl <= 0 || hl > 4096 || 4 + hl > raw.size) return SyncReceiveOutcome.CONSUMED
        val h = try { JSONObject(String(raw, 4, hl)) } catch (e: Exception) {
            return SyncReceiveOutcome.CONSUMED
        }
        val body = raw.copyOfRange(4 + hl, raw.size)

        val id = h.optString("i")
        if (!SyncMessagePolicy.isValidLanMessageId(id)) return SyncReceiveOutcome.CONSUMED
        onMessageId(id)
        val senderDeviceId = h.optString("d")
        val attributedSenderDeviceId = DeviceAttributionPolicy.sanitizeDeviceId(senderDeviceId)
        // Old peers remain able to sync content. Only receipt generation requires the
        // current device-ID format and the message-ID/sender binding.
        val receiptIdentityValid = senderDeviceId.matches(Regex("[0-9a-f]{8}")) &&
            id.startsWith("$senderDeviceId:")
        if (senderDeviceId == SyncPrefs.deviceId) return consumeMessageId(id)
        if (!inFlightIds.add(id)) return SyncReceiveOutcome.RETRY

        try {
            // A receipt may have been lost after durable history persistence. The separate
            // content marker lets a duplicate safely regenerate that receipt without
            // acknowledging messages that were merely rejected/consumed.
            val contentWasPersisted = synchronized(receivedContentIds) { id in receivedContentIds }
            if (contentWasPersisted) {
                val outcome = consumeMessageId(id)
                if (outcome == SyncReceiveOutcome.CONSUMED && receiptIdentityValid &&
                    !onPersistedMessage(id, senderDeviceId)
                ) return SyncReceiveOutcome.RETRY
                return outcome
            }

            val maxAge = if (viaLan) 10 * 60_000L else 24 * 3_600_000L
            if (!SyncMessagePolicy.isFresh(h.optLong("t", 0L), System.currentTimeMillis(), maxAge)) {
                return consumeMessageId(id)
            }
            synchronized(seenIds) {
                if (id in seenIds) return SyncReceiveOutcome.CONSUMED
            }
            synchronized(consumedIds) {
                if (id in consumedIds) return SyncReceiveOutcome.CONSUMED
            }

            val senderName = DeviceAttributionPolicy.sanitizeDeviceName(h.optString("n"))
            var result = SyncReceiveOutcome.CONSUMED
            var contentPersisted = false
            try {
                val src = "↔ " + h.optString("n", "?")
                when (h.optString("k")) {
                    "txt" -> {
                        val text = SyncMessagePolicy.decodeText(body, MAX_TEXT)
                            ?: return consumeMessageId(id)
                        when (HistoryRepository.addRemoteTextAndAwait(text, src, attributedSenderDeviceId, senderName,
                            h.optString("o").takeIf { CardSyncIdentity.isValidDeviceId(it) } ?: attributedSenderDeviceId,
                            h.optString("q").takeIf { CardSyncIdentity.isValidItemKey(it) })) {
                            HistoryRepository.TextInsertResult.REJECTED -> return consumeMessageId(id)
                            HistoryRepository.TextInsertResult.RETRY -> {
                                result = SyncReceiveOutcome.RETRY
                                return result
                            }
                            HistoryRepository.TextInsertResult.PERSISTED -> {
                                contentPersisted = true
                                synchronized(remoteTexts) {
                                    remoteTexts[text] = System.currentTimeMillis()
                                    if (remoteTexts.size > 200) remoteTexts.clear()
                                }
                                DiagLog.d("sync", "received text ${text.length} chars")
                                if (SyncPrefs.setClipboard && active()) {
                                    main.post { if (active()) setClip(text) }
                                }
                            }
                        }
                    }
                    "name" -> {
                        val originId = h.optString("o")
                        val itemKey = h.optString("q")
                        val name = CardNameSyncPolicy.decodeName(body) ?: return consumeMessageId(id)
                        if (!CardSyncIdentity.isValidDeviceId(originId) || !CardSyncIdentity.isValidItemKey(itemKey)) return consumeMessageId(id)
                        val saved = HistoryRepository.setRemoteCustomNameAndAwait(originId, itemKey, name.takeIf { it.isNotEmpty() }, h.optLong("t", 0L))
                        if (!saved) { result = SyncReceiveOutcome.RETRY; return result }
                        contentPersisted = true
                        DiagLog.d("sync", "received and persisted a card-name revision")
                    }
                    "note" -> {
                        val note = PersonalNoteTransferProtocol.decode(body)
                            ?: return consumeMessageId(id)
                        val saved = try {
                            PersonalNotesRepository.addSharedNote(
                                note.title, note.body, note.createdAt, note.modifiedAt
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            DiagLog.d("sync", "received note persistence failed: ${e.javaClass.simpleName}")
                            false
                        }
                        if (!saved) {
                            result = SyncReceiveOutcome.RETRY
                            return result
                        }
                        contentPersisted = true
                        DiagLog.d("sync", "received and stored an explicitly shared personal note")
                    }
                    "img" -> {
                        if (!SyncPrefs.images || body.isEmpty() || body.size > MAX_IMAGE + 1024) {
                            return consumeMessageId(id)
                        }
                        when (val saved = saveRemoteImage(body, h.optString("e", "jpg"))) {
                            is RemoteImageSaveResult.Invalid -> return consumeMessageId(id)
                            RemoteImageSaveResult.Retry -> {
                                result = SyncReceiveOutcome.RETRY
                                return result
                            }
                            is RemoteImageSaveResult.Saved -> {
                                val insertResult = try {
                                    HistoryRepository.addImageAndAwait(
                                        path = saved.path, source = src, remote = true,
                                        remoteDeviceId = attributedSenderDeviceId, remoteDeviceName = senderName,
                                        syncOriginDeviceId = h.optString("o").takeIf { CardSyncIdentity.isValidDeviceId(it) } ?: attributedSenderDeviceId,
                                        syncItemKey = h.optString("q").takeIf { CardSyncIdentity.isValidItemKey(it) }
                                    )
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    DiagLog.d("sync", "image repository insert failed: ${e.javaClass.simpleName}")
                                    HistoryRepository.ImageInsertResult.RetryRetained
                                }
                                when (insertResult) {
                                    HistoryRepository.ImageInsertResult.Persisted -> {
                                        contentPersisted = true
                                        DiagLog.d("sync", "received and persisted image ${body.size}B")
                                    }
                                    HistoryRepository.ImageInsertResult.RetryRetained -> {
                                        result = SyncReceiveOutcome.RETRY
                                        return result
                                    }
                                    HistoryRepository.ImageInsertResult.Rejected -> {
                                        File(saved.path).delete()
                                        result = SyncReceiveOutcome.RETRY
                                        return result
                                    }
                                }
                            }
                        }
                    }
                    else -> return consumeMessageId(id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DiagLog.d("sync", "message handling failed: ${e.javaClass.simpleName}")
                result = SyncReceiveOutcome.RETRY
            }

            if (result != SyncReceiveOutcome.CONSUMED) return result
            if (contentPersisted) {
                // Persist this marker before the general consumed-ID journal. If the latter
                // fails, a later duplicate can complete consumption and re-emit the receipt.
                if (!SyncPrefs.persistReceivedContentMessageId(id)) {
                    DiagLog.d("sync", "could not persist received-content receipt marker")
                    return SyncReceiveOutcome.RETRY
                }
                synchronized(receivedContentIds) {
                    receivedContentIds.add(id)
                    while (receivedContentIds.size > 500) receivedContentIds.remove(receivedContentIds.first())
                }
            }
            val consumed = consumeMessageId(id)
            if (consumed == SyncReceiveOutcome.CONSUMED && contentPersisted && receiptIdentityValid &&
                !onPersistedMessage(id, senderDeviceId)
            ) return SyncReceiveOutcome.RETRY
            return consumed
        } finally {
            inFlightIds.remove(id)
        }
    }

    // Valid image data is distinguished from transient storage failures.
    private fun saveRemoteImage(body: ByteArray, ext: String): RemoteImageSaveResult {
        val c = app ?: return RemoteImageSaveResult.Retry
        val e = if (ext in setOf("jpg", "png", "webp", "gif")) ext else "jpg"
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(body, 0, body.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0 ||
            options.outWidth.toLong() * options.outHeight > 40_000_000L
        ) return RemoteImageSaveResult.Invalid

        var file: File? = null
        return try {
            val dir = File(c.filesDir, "hubsync_images")
            if (!dir.exists() && !dir.mkdirs()) return RemoteImageSaveResult.Retry
            val target = File(dir, "img_" + System.currentTimeMillis() + "_" +
                (Math.random() * 10000).toInt() + "." + e)
            file = target
            target.writeBytes(body)
            if (!target.isFile || target.length() != body.size.toLong()) {
                target.delete()
                RemoteImageSaveResult.Retry
            } else {
                RemoteImageSaveResult.Saved(target.absolutePath)
            }
        } catch (ex: Exception) {
            try { file?.delete() } catch (_: Exception) { }
            DiagLog.d("sync", "image save failed: ${ex.javaClass.simpleName}")
            RemoteImageSaveResult.Retry
        }
    }

    private fun setClip(text: String) {
        val c = app ?: return
        try {
            HistoryRepository.ignoreClipUntil = System.currentTimeMillis() + 4000
            val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("hubsync-sync", text))
        } catch (e: Exception) {
        }
    }

    // ---------- نفس الواي فاي ----------

    private fun stopLanIfCurrent(
        generation: Long,
        expectedServer: ServerSocket,
        expectedManager: NsdManager?
    ) {
        synchronized(this) {
            if (!started || generation != lifecycleGeneration || server !== expectedServer) return
            if (expectedManager != null && nsd !== expectedManager) return

            lanAcceptJob?.cancel()
            lanAcceptJob = null
            try { expectedServer.close() } catch (_: Exception) { }
            server = null

            val manager = nsd
            if (manager != null) {
                try { discListener?.let { manager.stopServiceDiscovery(it) } } catch (_: Exception) { }
                try { regListener?.let { manager.unregisterService(it) } } catch (_: Exception) { }
            }
            discListener = null
            regListener = null
            nsd = null
            peers.clear()
            peerNames.clear()
            publishLanPeers()
            synchronized(resolveQ) { resolveQ.clear(); resolving = false }
            refresh()
        }
    }

    private fun startLan() {
        val ctx = app ?: return
        val generation = lifecycleGeneration
        var openedServer: ServerSocket? = null
        var manager: NsdManager? = null
        try {
            val ss = ServerSocket(0)
            openedServer = ss
            server = ss
            lanAcceptJob = scope.launch {
                while (isActive && !ss.isClosed) {
                    try {
                        val socket = ss.accept()
                        clientSockets.add(socket)
                        // Recheck after publishing ownership: stopTransports() may have
                        // closed the server between accept() and this insertion.
                        if (!isActive || ss.isClosed || !started) {
                            clientSockets.remove(socket)
                            try { socket.close() } catch (_: Exception) { }
                            break
                        }
                        val serveGeneration = lifecycleGeneration
                        val serveJob = scope.launch(start = CoroutineStart.LAZY) {
                            serve(socket, serveGeneration)
                        }
                        // Register before starting so stopTransports() can always cancel
                        // an accepted connection, including while receive handling suspends.
                        transportJobs.add(serveJob)
                        serveJob.invokeOnCompletion { transportJobs.remove(serveJob) }
                        serveJob.start()
                    } catch (e: Exception) {
                        if (!isActive || ss.isClosed) break
                        DiagLog.d("sync", "lan accept failed: ${e.javaClass.simpleName}")
                        break
                    }
                }
            }
            val mgr = ctx.getSystemService(Context.NSD_SERVICE) as NsdManager
            manager = mgr
            nsd = mgr
            val tag = SyncPrefs.roomId().take(8)
            val me = SyncPrefs.deviceId

            val info = NsdServiceInfo()
            info.serviceName = "hubsync-$tag-$me"
            info.serviceType = "_hubsync._tcp."
            info.port = ss.localPort
            // Optional TXT metadata: old clients ignore it; new clients can display a friendly name.
            info.setAttribute("dn", DeviceAttributionPolicy.sanitizeDeviceName(SyncPrefs.deviceName))
            info.setAttribute("di", SyncPrefs.deviceId)

            val reg = object : NsdManager.RegistrationListener {
                private fun current() = started && generation == lifecycleGeneration && nsd === mgr && server === ss
                override fun onRegistrationFailed(i: NsdServiceInfo?, c: Int) {
                    if (current()) {
                        DiagLog.d("sync", "nsd register failed $c")
                        stopLanIfCurrent(generation, ss, mgr)
                    }
                }
                override fun onUnregistrationFailed(i: NsdServiceInfo?, c: Int) { }
                override fun onServiceRegistered(i: NsdServiceInfo?) { if (current()) DiagLog.d("sync", "nsd registered") }
                override fun onServiceUnregistered(i: NsdServiceInfo?) { }
            }
            regListener = reg
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, reg)

            val disc = object : NsdManager.DiscoveryListener {
                private fun current() = started && generation == lifecycleGeneration && nsd === mgr && server === ss
                override fun onStartDiscoveryFailed(t: String?, c: Int) {
                    if (current()) {
                        DiagLog.d("sync", "nsd discovery failed $c")
                        stopLanIfCurrent(generation, ss, mgr)
                    }
                }
                override fun onStopDiscoveryFailed(t: String?, c: Int) { }
                override fun onDiscoveryStarted(t: String?) { }
                override fun onDiscoveryStopped(t: String?) { }
                override fun onServiceFound(si: NsdServiceInfo) {
                    if (!current()) return
                    val n = si.serviceName ?: return
                    if (n.startsWith("hubsync-$tag-") && !n.contains("-$me")) enqueueResolve(si)
                }

                override fun onServiceLost(si: NsdServiceInfo) {
                    if (!current()) return
                    peers.remove(si.serviceName)
                    peerNames.remove(si.serviceName)
                    publishLanPeers()
                    refresh()
                }
            }
            discListener = disc
            mgr.discoverServices("_hubsync._tcp.", NsdManager.PROTOCOL_DNS_SD, disc)
        } catch (e: Exception) {
            DiagLog.d("sync", "lan start failed: ${e.javaClass.simpleName} ${e.message}")
            openedServer?.let { stopLanIfCurrent(generation, it, manager) }
        }
    }

    private fun enqueueResolve(si: NsdServiceInfo) {
        if (!started || nsd == null) return
        synchronized(resolveQ) {
            if (!started || nsd == null) return
            resolveQ.add(si)
        }
        pumpResolve()
    }

    private fun pumpResolve() {
        val mgr = nsd ?: return
        val generation = lifecycleGeneration
        if (!started) return
        var next: NsdServiceInfo? = null
        synchronized(resolveQ) {
            if (!resolving) {
                next = resolveQ.poll()
                if (next != null) resolving = true
            }
        }
        val target = next ?: return
        val done = {
            if (started && generation == lifecycleGeneration && nsd === mgr) {
                synchronized(resolveQ) { resolving = false }
                main.postDelayed({
                    if (started && generation == lifecycleGeneration && nsd === mgr) pumpResolve()
                }, 200)
            }
        }
        try {
            mgr.resolveService(target, object : NsdManager.ResolveListener {
                override fun onResolveFailed(s: NsdServiceInfo?, e: Int) { done() }
                override fun onServiceResolved(s: NsdServiceInfo) {
                    if (started && generation == lifecycleGeneration && nsd === mgr) {
                        val h = s.host?.hostAddress
                        if (h != null) {
                            peers[s.serviceName] = h + ":" + s.port
                            val advertisedId = s.attributes?.get("di")?.toString(Charsets.UTF_8)
                            val peerId = DeviceAttributionPolicy.deviceIdFromDnsSd(advertisedId, s.serviceName)
                            if (peerId != null) {
                                val advertisedName = s.attributes?.get("dn")?.toString(Charsets.UTF_8)
                                peerNames.upsert(s.serviceName, LanPeerInfo(
                                    peerId,
                                    DeviceAttributionPolicy.sanitizeDeviceName(advertisedName, "Device ${peerId.take(6)}")
                                ))
                                publishLanPeers()
                            }
                            DiagLog.d("sync", "peer found ${s.serviceName}")
                            // The first discovered peer drains messages queued while LAN had
                            // no destination. sendLan fans out to the currently known peer set.
                            if (peers.size == 1) drainOutboxLan()
                            refresh()
                        }
                    }
                    done()
                }
            })
        } catch (e: Exception) {
            done()
        }
    }

    private suspend fun serve(s: Socket, generation: Long) {
        try {
            if (!started || generation != lifecycleGeneration || !active()) return
            s.soTimeout = 20_000
            val writer = BufferedWriter(OutputStreamWriter(s.getOutputStream(), Charsets.UTF_8))
            BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8)).use { r ->
                while (started && generation == lifecycleGeneration && active()) {
                    // Bound the incoming line while reading; readLine() could allocate
                    // without limit before the old post-read length check was reached.
                    val l = readBoundedLanLine(r, 8_000_000) ?: break
                    if (!started || generation != lifecycleGeneration || !active()) break
                    var receivedId: String? = null
                    val outcome = handleLine(l, true, onMessageId = { receivedId = it })
                    val id = receivedId
                    if (id != null && started && generation == lifecycleGeneration && active()) {
                        val responseType = if (outcome == SyncReceiveOutcome.CONSUMED) {
                            LanResponseType.ACK
                        } else {
                            LanResponseType.RETRY
                        }
                        val response = SyncMessagePolicy.encodeLanResponse(responseType, id)
                        if (response != null) {
                            // The receive result is already committed; response I/O failure
                            // must not undo it (legacy senders may close immediately).
                            try {
                                writer.write(response)
                                writer.newLine()
                                writer.flush()
                            } catch (_: Exception) {
                                break
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
        } finally {
            clientSockets.remove(s)
            try { s.close() } catch (e: Exception) { }
        }
    }

    private fun sendLan(
        line: String,
        messageId: String,
        onAcknowledged: () -> Unit = {},
        onUnconfirmed: () -> Unit = {}
    ) {
        val generation = lifecycleGeneration
        for (addr in peers.values) {
            if (!started || generation != lifecycleGeneration) return
            val job = scope.launch {
                var delivered = false
                var backoff = 500L
                // Retry the immutable envelope while this discovered peer remains available.
                while (isActive && started && generation == lifecycleGeneration &&
                    active() && peers.containsValue(addr)
                ) {
                    var socket: Socket? = null
                    try {
                        val i = addr.lastIndexOf(':')
                        val host = addr.substring(0, i)
                        val port = addr.substring(i + 1).toInt()
                        val outgoing = Socket()
                        socket = outgoing
                        outgoingSockets.add(outgoing)
                        if (!started || generation != lifecycleGeneration || !active()) break
                        outgoing.connect(InetSocketAddress(host, port), 2_000)
                        if (!started || generation != lifecycleGeneration || !active()) break
                        outgoing.soTimeout = 20_000
                        val writer = BufferedWriter(OutputStreamWriter(outgoing.getOutputStream(), Charsets.UTF_8))
                        writer.write(line)
                        writer.newLine()
                        writer.flush()

                        val reader = BufferedReader(InputStreamReader(outgoing.getInputStream(), Charsets.UTF_8))
                        val responseLine = readLanResponseLine(reader)
                        val response = responseLine?.let { SyncMessagePolicy.decodeLanResponse(it) }
                        if (SyncMessagePolicy.matchesLanResponse(response, messageId)) {
                            if (response?.type == LanResponseType.ACK) {
                                delivered = true
                                DiagLog.d("sync", "lan delivery acknowledged")
                                onAcknowledged()
                                break
                            }
                            if (response?.type == LanResponseType.RETRY) {
                                DiagLog.d("sync", "lan peer requested retry")
                            }
                        } else if (responseLine != null) {
                            DiagLog.d("sync", "lan response did not match sent message")
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (started && generation == lifecycleGeneration) {
                            DiagLog.d("sync", "lan publish attempt failed: ${e.javaClass.simpleName}")
                        }
                    } finally {
                        socket?.let {
                            outgoingSockets.remove(it)
                            try { it.close() } catch (_: Exception) { }
                        }
                    }
                    if (!delivered && isActive && started &&
                        generation == lifecycleGeneration && active() && peers.containsValue(addr)
                    ) {
                        delay(backoff)
                        backoff = minOf(backoff * 2, 60_000L)
                    }
                }
                if (!delivered && started && generation == lifecycleGeneration) {
                    DiagLog.d("sync", "lan delivery remains pending; peer unavailable or sync inactive")
                    onUnconfirmed()
                }
            }
            transportJobs.add(job)
            job.invokeOnCompletion { transportJobs.remove(job) }
        }
    }

    /** Read a bounded UTF-8 protocol line without allowing an untrusted peer to grow memory indefinitely. */
    private fun readBoundedLanLine(reader: BufferedReader, maxChars: Int): String? {
        val line = StringBuilder()
        while (true) {
            val value = reader.read()
            if (value < 0) return if (line.isEmpty()) null else line.toString().removeSuffix("\r")
            if (value == '\n'.code) return line.toString().removeSuffix("\r")
            if (line.length >= maxChars) throw IOException("LAN line exceeds limit")
            line.append(value.toChar())
        }
    }

    /** Read at most 1024 characters so an untrusted peer cannot stream an unbounded response line. */
    private fun readLanResponseLine(reader: BufferedReader): String? {
        val line = StringBuilder()
        while (line.length <= 1024) {
            val value = reader.read()
            if (value < 0) return if (line.isEmpty()) null else line.toString()
            if (value == '\n'.code) return line.toString().removeSuffix("\r")
            if (value != '\r'.code) line.append(value.toChar())
        }
        return null
    }


    // ---------- عبر النت (ntfy: اتصال مفتوح لاستقبال فوري) ----------

    private fun relayBase(): String? {
        val b = SyncPrefs.relayUrl.trim().trimEnd('/')
        return if (b.startsWith("https://")) b else null
    }

    private fun sendRelay(line: String, messageId: String) {
        val base = relayBase()
        if (base == null) {
            // A configuration failure must not strand an otherwise durable message in
            // IN_FLIGHT; a later transport rebuild can retry it from PENDING.
            try { outboxStore?.transition(messageId, OutboxState.PENDING) }
            catch (e: Exception) { DiagLog.d("sync", "outbox relay reset failed: ${e.javaClass.simpleName}") }
            relayState = tr("HTTPS بس", "HTTPS only")
            refresh()
            return
        }
        val url = "$base/${SyncPrefs.topic()}"
        val generation = lifecycleGeneration
        val job = scope.launch {
            // Retry transient publish failures with capped exponential backoff while this
            // Relay generation remains active. The encrypted envelope and message ID never
            // change, so a lost HTTP response can only cause an idempotent duplicate.
            var published = false
            var backoff = 1_000L
            while (isActive && started && generation == lifecycleGeneration &&
                active() && SyncPrefs.relay
            ) {
                if (httpPost(url, line, line.length > 3900, generation)) {
                    published = true
                    // Relay acceptance is publication only, never recipient delivery.
                    try { outboxStore?.transition(messageId, OutboxState.PUBLISHED_TO_RELAY) }
                    catch (e: Exception) { DiagLog.d("sync", "outbox relay state persist failed: ${e.javaClass.simpleName}") }
                    break
                }
                DiagLog.d("sync", "relay publish attempt failed; retrying with capped backoff")
                delay(backoff)
                backoff = minOf(backoff * 2, 60_000L)
            }
            if (!published && started && generation == lifecycleGeneration) {
                // Relay was disabled or this loop ended without a confirmed publish.
                // Keep the durable record retryable instead of leaving it stuck IN_FLIGHT.
                try { outboxStore?.transition(messageId, OutboxState.PENDING) }
                catch (e: Exception) { DiagLog.d("sync", "outbox relay pending reset failed: ${e.javaClass.simpleName}") }
            }
            if (started && generation == lifecycleGeneration) {
                relayState = if (published) "ok" else tr("فشل الإرسال", "send failed")
                if (!published) DiagLog.d("sync", "relay publish remains pending for a later retry")
                refresh()
            }
        }
        transportJobs.add(job)
        job.invokeOnCompletion { transportJobs.remove(job) }
    }

    private fun startRelay() {
        val ctx = app ?: return
        val base = relayBase()
        if (base == null) {
            relayState = tr("HTTPS بس", "HTTPS only")
            return
        }
        val topic = SyncPrefs.topic()
        val generation = lifecycleGeneration
        if (pollJob?.isActive != true) {
            pollJob = scope.launch {
                val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
                var backoff = 3000L
                while (isActive && started && generation == lifecycleGeneration && active()) {
                    if (!pm.isInteractive) {
                        delay(3000)
                        continue
                    }
                    val since = SyncPrefs.cursor.ifEmpty { (System.currentTimeMillis() / 1000).toString() }
                    var c: HttpURLConnection? = null
                    try {
                        c = URL("$base/$topic/json?since=$since").openConnection() as HttpURLConnection
                        relayConn = c
                        c.connectTimeout = 10_000
                        c.readTimeout = 100_000
                        if (c.responseCode !in 200..299) throw IOException("http ${c.responseCode}")
                        relayState = "ok"
                        refresh()
                        backoff = 3000L
                        c.inputStream.bufferedReader().use { r ->
                            while (isActive && started && generation == lifecycleGeneration && active()) {
                                val l = when (val read = readBoundedLine(r, MAX_RELAY_EVENT_LINE_CHARS)) {
                                    is BoundedLineResult.Line -> read.value
                                    BoundedLineResult.Oversized -> {
                                        DiagLog.d("sync", "oversized Relay event line discarded")
                                        continue
                                    }
                                    BoundedLineResult.EndOfInput -> break
                                }
                                if (!pm.isInteractive) break
                                if (l.isNotBlank() && handleEvent(base, l, generation)) break
                            }
                        }
                        delay(1000)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (!isActive) break
                        relayState = tr("خطأ اتصال", "connection error")
                        refresh()
                        delay(backoff)
                        backoff = minOf(backoff * 2, 60_000L)
                    } finally {
                        try { c?.disconnect() } catch (_: Exception) { }
                        if (relayConn === c) relayConn = null
                    }
                }
            }
        }
        startRelayReceiptPoller(ctx, base, generation)
    }

    /** Independently polls the secret-derived receipt topic; its cursor never moves the message cursor. */
    private fun startRelayReceiptPoller(ctx: Context, base: String, generation: Long) {
        if (receiptPollJob?.isActive == true) return
        val topic = RelayReceiptProtocol.topic()
        if (topic.isEmpty()) {
            DiagLog.d("sync", "receipt topic unavailable while pairing secret is unavailable")
            return
        }
        receiptPollJob = scope.launch {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            var backoff = 3000L
            while (isActive && started && generation == lifecycleGeneration && active()) {
                if (!pm.isInteractive) {
                    delay(3000)
                    continue
                }
                val since = SyncPrefs.receiptCursor.ifEmpty {
                    ((System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000) / 1000).toString()
                }
                var c: HttpURLConnection? = null
                try {
                    c = URL("$base/$topic/json?since=$since").openConnection() as HttpURLConnection
                    receiptRelayConn = c
                    c.connectTimeout = 10_000
                    c.readTimeout = 100_000
                    if (c.responseCode !in 200..299) throw IOException("receipt http ${c.responseCode}")
                    backoff = 3000L
                    c.inputStream.bufferedReader().use { reader ->
                        while (isActive && started && generation == lifecycleGeneration && active()) {
                            val event = when (val read = readBoundedLine(reader, MAX_RELAY_RECEIPT_LINE_CHARS)) {
                                is BoundedLineResult.Line -> read.value
                                BoundedLineResult.Oversized -> {
                                    DiagLog.d("sync", "oversized Relay receipt line discarded")
                                    continue
                                }
                                BoundedLineResult.EndOfInput -> break
                            }
                            if (!pm.isInteractive) break
                            if (event.isNotBlank() && handleRelayReceiptEvent(event, generation)) break
                        }
                    }
                    delay(1000)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isActive) break
                    DiagLog.d("sync", "receipt poll failed: ${e.javaClass.simpleName}")
                    delay(backoff)
                    backoff = minOf(backoff * 2, 60_000L)
                } finally {
                    try { c?.disconnect() } catch (_: Exception) { }
                    if (receiptRelayConn === c) receiptRelayConn = null
                }
            }
        }
    }

    /** true means a matching receipt could not be committed and must be retried from this cursor. */
    private suspend fun handleRelayReceiptEvent(line: String, generation: Long): Boolean {
        if (!started || generation != lifecycleGeneration || !active()) return false
        val event = try { JSONObject(line) } catch (_: Exception) { return false }
        if (event.optString("event") != "message") return false
        val eventId = event.optString("id")
        if (eventId.isEmpty()) return false
        if (event.has("attachment")) {
            SyncPrefs.receiptCursor = eventId
            return false
        }
        val receipt = RelayReceiptProtocol.decrypt(event.optString("message"))
        if (receipt == null ||
            receipt.senderDeviceId != SyncPrefs.deviceId ||
            receipt.recipientDeviceId == SyncPrefs.deviceId
        ) {
            // Invalid, forged, stale, or unrelated receipts are consumed as events but
            // can never delete an outbox payload.
            SyncPrefs.receiptCursor = eventId
            return false
        }
        val store = outboxStore ?: return true
        val record = try {
            store.load().firstOrNull { it.messageId == receipt.messageId }
        } catch (e: Exception) {
            DiagLog.d("sync", "outbox receipt lookup failed: ${e.javaClass.simpleName}")
            return true
        }
        if (record == null) {
            // Replayed receipts are idempotent: a delivered record is already absent.
            SyncPrefs.receiptCursor = eventId
            return false
        }
        if (!RelayReceiptProtocol.matchesOutboxRecord(receipt, record, SyncPrefs.deviceId)) {
            // A receipt must post-date the durable enqueue of this exact message.
            SyncPrefs.receiptCursor = eventId
            DiagLog.d("sync", "receipt did not match the queued message identity/time")
            return false
        }
        if (!commitLegacyBackfillDelivery(receipt.messageId)) {
            DiagLog.d("sync", "authenticated Relay receipt retained until backfill ledger commit")
            return true
        }
        if (!store.transition(receipt.messageId, OutboxState.DELIVERED)) {
            DiagLog.d("sync", "could not persist authenticated Relay delivery receipt")
            return true
        }
        SyncPrefs.receiptCursor = eventId
        DiagLog.d("sync", "authenticated Relay receipt committed for ${receipt.messageId}")
        return false
    }

    /** Persist the encrypted receipt before attempting Relay publication. */
    private fun publishRelayReceipt(messageId: String, senderDeviceId: String, generation: Long): Boolean {
        if (!started || generation != lifecycleGeneration || !active()) return false
        val payload = RelayReceiptProtocol.encrypt(
            RelayReceipt(
                version = 1,
                messageId = messageId,
                senderDeviceId = senderDeviceId,
                recipientDeviceId = SyncPrefs.deviceId,
                issuedAtMillis = System.currentTimeMillis()
            )
        ) ?: return false
        if (!SyncPrefs.enqueuePendingRelayReceipt(messageId, payload, System.currentTimeMillis())) {
            DiagLog.d("sync", "could not durably queue Relay receipt for $messageId")
            return false
        }
        if (SyncPrefs.relay) drainPendingRelayReceipts(generation)
        return true
    }

    /** Retry queued receipts with capped backoff until Relay accepts or lifecycle stops. */
    private fun drainPendingRelayReceipts(generation: Long) {
        if (!started || generation != lifecycleGeneration || !active() || !SyncPrefs.relay) return
        val base = relayBase() ?: return
        val topic = RelayReceiptProtocol.topic()
        if (topic.isEmpty()) return
        synchronized(this) {
            if (receiptPublishJob?.isActive == true) return
            val job = scope.launch(start = CoroutineStart.LAZY) {
                var backoff = 3_000L
                while (isActive && started && generation == lifecycleGeneration &&
                    active() && SyncPrefs.relay
                ) {
                    val queuedReceipts = try {
                        SyncPrefs.loadPendingRelayReceipts()
                    } catch (e: Exception) {
                        DiagLog.d("sync", "pending receipt recovery blocked: ${e.javaClass.simpleName}")
                        return@launch
                    }
                    if (queuedReceipts.isEmpty()) break
                    var blocked = false
                    for (receipt in queuedReceipts) {
                        if (!started || generation != lifecycleGeneration || !active() || !SyncPrefs.relay) {
                            blocked = true
                            break
                        }
                        if (!httpPost("$base/$topic", receipt.encryptedPayload, false, generation)) {
                            blocked = true
                            break
                        }
                        if (!SyncPrefs.removePendingRelayReceipt(receipt.messageId, receipt.encryptedPayload)) {
                            DiagLog.d("sync", "accepted receipt remains in local journal; retrying safely")
                            blocked = true
                            break
                        }
                        backoff = 3_000L
                        DiagLog.d("sync", "published queued Relay receipt for ${receipt.messageId}")
                    }
                    if (blocked) {
                        delay(backoff)
                        backoff = minOf(backoff * 2, 60_000L)
                    }
                }
            }
            receiptPublishJob = job
            transportJobs.add(job)
            job.invokeOnCompletion {
                transportJobs.remove(job)
                synchronized(this) {
                    if (receiptPublishJob === job) receiptPublishJob = null
                }
            }
            job.start()
        }
    }

    /** Returns true when this event must be retried before reading later events. */
    private suspend fun handleEvent(base: String, line: String, generation: Long): Boolean {
        // A line may already have been read when stop/unpair races with the poll loop.
        // Never process that stale event or advance its cursor.
        if (!started || generation != lifecycleGeneration || !active()) return false
        val o = try { JSONObject(line) } catch (e: Exception) { return false }
        if (o.optString("event") != "message") return false
        val id = o.optString("id")
        if (id.isEmpty()) return false
        var body = o.optString("message")
        val att = o.optJSONObject("attachment")
        if (att != null) {
            val u = att.optString("url")
            // A malformed/oversized attachment is a permanent rejection; a failed
            // download is transient and must block later cursor advancement.
            if (!SyncMessagePolicy.isAllowedAttachmentUrl(base, u) || att.optLong("size", 0L) !in 1L..12_000_000L) {
                SyncPrefs.cursor = id
                return false
            }
            when (val download = httpGet(u, 12_000_000, generation)) {
                is AttachmentDownloadResult.Downloaded -> body = download.body
                AttachmentDownloadResult.Rejected -> {
                    // Permanently invalid/unavailable attachment: consume this event so
                    // it cannot pin the relay cursor forever.
                    SyncPrefs.cursor = id
                    return false
                }
                AttachmentDownloadResult.Retry -> return true
            }
        }
        // Recheck immediately before handing the payload to the history repository.
        if (!started || generation != lifecycleGeneration || !active()) return false
        val outcome = handleLine(body, false, onPersistedMessage = { messageId, senderDeviceId ->
            publishRelayReceipt(messageId, senderDeviceId, generation)
        })
        if (SyncMessagePolicy.shouldAdvanceCursor(outcome)) {
            SyncPrefs.cursor = id
            return false
        }
        return SyncMessagePolicy.shouldRetryBeforeNextEvent(outcome)
    }

    private fun httpPost(url: String, body: String, asFile: Boolean, generation: Long): Boolean {
        var c: HttpURLConnection? = null
        return try {
            val bytes = body.toByteArray()
            c = URL(url).openConnection() as HttpURLConnection
            outgoingConnections.add(c)
            if (!started || generation != lifecycleGeneration) return false
            c.requestMethod = if (asFile) "PUT" else "POST"
            c.connectTimeout = 10_000
            c.readTimeout = 30_000
            c.doOutput = true
            c.setFixedLengthStreamingMode(bytes.size)
            c.setRequestProperty("Content-Type", "text/plain")
            if (asFile) c.setRequestProperty("Filename", "p.txt")
            c.outputStream.use { it.write(bytes) }
            c.responseCode in 200..299
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        } finally {
            c?.let {
                outgoingConnections.remove(it)
                it.disconnect()
            }
        }
    }

    /** Bounded download: never follows redirects or reads an unbounded response body. */
    private fun httpGet(url: String, maxBytes: Int, generation: Long): AttachmentDownloadResult {
        var c: HttpURLConnection? = null
        return try {
            c = URL(url).openConnection() as HttpURLConnection
            attachmentConnections.add(c)
            if (!started || generation != lifecycleGeneration) throw CancellationException("stale relay attachment request")
            c.instanceFollowRedirects = false
            c.connectTimeout = 10_000
            c.readTimeout = 30_000
            val status = c.responseCode
            if (status !in 200..299) {
                return if (status == 408 || status == 429 || status >= 500) {
                    AttachmentDownloadResult.Retry
                } else {
                    AttachmentDownloadResult.Rejected
                }
            }
            val declaredLength = c.contentLengthLong
            if (declaredLength > maxBytes) return AttachmentDownloadResult.Rejected
            val output = ByteArrayOutputStream(minOf(maxBytes, if (declaredLength > 0) declaredLength.toInt() else 8192))
            c.inputStream.use { input ->
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) return AttachmentDownloadResult.Rejected
                    output.write(buffer, 0, count)
                }
            }
            AttachmentDownloadResult.Downloaded(String(output.toByteArray(), Charsets.UTF_8))
        } catch (e: CancellationException) {
            // Preserve structured cancellation when the service or poll job is stopped.
            throw e
        } catch (e: Exception) {
            AttachmentDownloadResult.Retry
        } finally {
            c?.let {
                attachmentConnections.remove(it)
                it.disconnect()
            }
        }
    }

    // ---------- الحزمة اليدوية (احتياطي) ----------

    fun buildPack(): String {
        val arr = JSONArray()
        val items = HistoryRepository.items.value
            .filter { it.imagePath == null && !(it.text.length <= 1000 && SmartDetector.detect(it.text).kind == ItemKind.OTP) }
            .take(20)
        for (it in items) {
            val o = JSONObject()
            o.put("x", it.text)
            o.put("s", it.source)
            arr.put(o)
        }
        return "HUBSYNCPACK1:" + SyncCrypto.enc(arr.toString().toByteArray())
    }

    // بيرجّع عدد العناصر اللي اتضافت، أو -1 لو الحزمة مش صالحة
    fun importPack(text: String): Int {
        val t = text.trim()
        if (!t.startsWith("HUBSYNCPACK1:")) return -1
        val raw = SyncCrypto.dec(t.removePrefix("HUBSYNCPACK1:")) ?: return -1
        return try {
            val arr = JSONArray(String(raw))
            var n = 0
            for (i in arr.length() - 1 downTo 0) {
                val o = arr.getJSONObject(i)
                val x = o.optString("x")
                if (x.isBlank() || x.length > MAX_TEXT) continue
                synchronized(remoteTexts) { remoteTexts[x] = System.currentTimeMillis() }
                HistoryRepository.add(x, "↔ " + o.optString("s", "pack"), null, true)
                n++
            }
            n
        } catch (e: Exception) {
            -1
        }
    }
}
