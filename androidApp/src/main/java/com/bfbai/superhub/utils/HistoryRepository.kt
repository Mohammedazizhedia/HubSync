// Built with BFB.AI — Built For Benefits, by AI
package com.bfbai.superhub.utils

import android.content.Context
import com.bfbai.superhub.service.ShelfItem
import com.bfbai.superhub.service.ShelfSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * مصدر واحد للحقيقة: الرف وشاشة السجل بيقروا ويكتبوا من هنا بس.
 * الحفظ في الملف بيتم من مكان واحد، بعد ما التغييرات تهدى 300ms.
 */
object HistoryRepository {

    private const val MAX_TEXT_LENGTH = 100_000

    data class ManualGroup(val id: String, val name: String?)
    data class UndoInfo(val id: Long, val count: Int)

    sealed class ImageInsertResult {
        object Persisted : ImageInsertResult()
        object RetryRetained : ImageInsertResult()
        object Rejected : ImageInsertResult()
    }

    enum class TextInsertResult { PERSISTED, REJECTED, RETRY }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val persistenceLock = Mutex()
    @Volatile private var historyManager: HistoryManager? = null
    private val _items = MutableStateFlow<List<ShelfItem>>(emptyList())
    private val _loaded = MutableStateFlow(false)
    private val _manual = MutableStateFlow<ManualGroup?>(null)
    private val _undo = MutableStateFlow<UndoInfo?>(null)
    private var started = false
    private var lastTs = 0L
    private var groupSeq = 0L

    // Serializes image hash lookup + insertion so concurrent identical receives cannot duplicate.
    private val imageInsertLock = Any()

    @Volatile
    private var manualLastAt = 0L

    @Volatile
    private var undoBuf: List<ShelfItem> = emptyList()

    val items: StateFlow<List<ShelfItem>> = _items.asStateFlow()
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    val manualGroup: StateFlow<ManualGroup?> = _manual.asStateFlow()
    val undo: StateFlow<UndoInfo?> = _undo.asStateFlow()

    // لتجاهل صدى النسخ اللي بنعمله إحنا (مثلاً نسخ من السجل)
    @Volatile
    var ignoreClipUntil: Long = 0L

    // عناصر وصلت من جهاز تاني (ما بتتبعتش تاني)
    private val remoteKeys: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet<String>())
    // Opaque SHA-256 deletion identities; values never contain clipboard text or image paths.
    private val deletionTombstones = HistoryTombstoneLedger()

    // آخر 64 نص و64 صورة المستخدم مسحهم: الالتقاط السلبي بيتجاهلهم
    private val dismissedTexts = ArrayDeque<String>()
    private val dismissedImages = ArrayDeque<String>()

    private fun rememberDismissed(t: String) {
        synchronized(dismissedTexts) {
            dismissedTexts.remove(t)
            dismissedTexts.addLast(t)
            while (dismissedTexts.size > 64) dismissedTexts.removeFirst()
        }
    }

    private fun rememberDismissedImage(h: String) {
        synchronized(dismissedImages) {
            dismissedImages.remove(h)
            dismissedImages.addLast(h)
            while (dismissedImages.size > 64) dismissedImages.removeFirst()
        }
    }

    fun isDismissed(text: String): Boolean = synchronized(dismissedTexts) { dismissedTexts.contains(text) }

    fun isDismissedImage(hash: String?): Boolean =
        hash != null && synchronized(dismissedImages) { dismissedImages.contains(hash) }

    fun forgetDismissed(text: String) {
        synchronized(dismissedTexts) { dismissedTexts.remove(text) }
    }

    fun forgetDismissedImage(hash: String) {
        synchronized(dismissedImages) { dismissedImages.remove(hash) }
    }

    // للتوافق مع الكود القديم
    var dismissedText: String?
        get() = synchronized(dismissedTexts) { dismissedTexts.lastOrNull() }
        set(v) {
            if (v == null) synchronized(dismissedTexts) { dismissedTexts.clear() } else rememberDismissed(v)
        }

    var dismissedImageHash: String?
        get() = synchronized(dismissedImages) { dismissedImages.lastOrNull() }
        set(v) {
            if (v == null) synchronized(dismissedImages) { dismissedImages.clear() } else rememberDismissedImage(v)
        }

    private val fileRe = Regex(
        """^[\w@\-./\\]*[\w\-]+\.(kt|kts|java|xml|json|gradle|md|txt|py|js|ts|tsx|jsx|html|css|yml|yaml|properties|sh|cpp|c|h|swift|dart|php|sql|toml|cfg)$""",
        RegexOption.IGNORE_CASE
    )

    fun fileNameOf(text: String): String? {
        val t = text.trim()
        if (t.isEmpty() || t.length > 200 || t.contains('\n')) return null
        if (!fileRe.matches(t)) return null
        return t.substringAfterLast('/').substringAfterLast('\\')
    }

    private fun isFileLike(text: String): Boolean = fileNameOf(text) != null

    fun isGarbage(text: String): Boolean {
        if (text.length > MAX_TEXT_LENGTH) return true
        val n = minOf(text.length, 2000)
        if (n == 0) return false
        var bad = 0
        for (i in 0 until n) {
            val c = text[i]
            if (c == '\uFFFD' || (c < ' ' && c != '\n' && c != '\r' && c != '\t')) bad++
        }
        return bad * 100 > n * 2
    }

    @Synchronized
    private fun nextTs(): Long {
        val t = System.currentTimeMillis()
        lastTs = if (t > lastTs) t else lastTs + 1
        return lastTs
    }

    @Synchronized
    private fun newGroupId(): String {
        groupSeq++
        return "g" + System.currentTimeMillis() + "_" + groupSeq
    }

    @Synchronized
    fun init(context: Context) {
        if (started) return
        started = true
        ShelfSettings.init(context)
        PrivacyPolicy.init(context)
        val manager = HistoryManager(context.applicationContext)
        historyManager = manager
        val days = PrivacyPolicy.autoWipeDays()
        val cutoff = if (days > 0) System.currentTimeMillis() - days * 86_400_000L else 0L
        scope.launch {
            val stored = manager.loadSnapshot()
            deletionTombstones.replace(stored.tombstones)
            val partition = HistoryRetentionPolicy.partition(stored.items, stored.tombstones)
            val deleted = partition.deleted
            val notDeleted = partition.retained
            HistoryRetentionPolicy.imagePathsToDelete(deleted, notDeleted).forEach(ImageStore::delete)
            val all = notDeleted.asSequence()
                .filterNot { isGarbage(it.text) }
                .filter { it.imagePath == null || File(it.imagePath).exists() }
                .toList()

            val kept = if (cutoff > 0L) {
                val old = all.filter { !it.isPinned && it.timestamp < cutoff }
                val retained = all.filter { it.isPinned || it.timestamp >= cutoff }
                // Persist expiry decisions as tombstones so a crash before the debounced
                // snapshot write cannot resurrect expired text rows on the next launch.
                deletionTombstones.markDeleted(old)
                HistoryRetentionPolicy.imagePathsToDelete(old, retained).forEach(ImageStore::delete)
                retained
            } else {
                all
            }
            val saved = normalize(kept)

            _items.update { current ->
                val known = current.map { it.text + "|" + it.timestamp }.toSet()
                current + saved.filter { (it.text + "|" + it.timestamp) !in known }
            }
            // Do not expose the repository as loaded until the migrated/retained
            // snapshot (including startup expiry tombstones) is durably written.
            // Keep retrying on transient storage failures; the old snapshot remains
            // recoverable until the new AtomicFile snapshot succeeds.
            while (!persistCurrent()) {
                DiagLog.d("history", "initial snapshot persistence failed; retrying before load")
                delay(1_000)
            }
            _loaded.value = true
            _items.collectLatest { list ->
                delay(300)
                persistCurrent()
            }
        }
    }

    /**
     * Serialize snapshots and read the latest StateFlow value only after acquiring
     * the lock, preventing an older delayed snapshot from overwriting a newer one.
     */
    private suspend fun persistCurrent(): Boolean {
        val manager = historyManager ?: return false
        return persistenceLock.withLock {
            val tombstones = deletionTombstones.snapshot()
            manager.saveHistory(_items.value, tombstones)
        }
    }

    /** Await a durable snapshot after an accepted incoming text mutation. */
    suspend fun persistPendingChanges(): Boolean = persistCurrent()

    private fun same(a: ShelfItem, b: ShelfItem): Boolean =
        a.text == b.text && a.timestamp == b.timestamp

    fun keyOf(i: ShelfItem): String =
        i.timestamp.toString() + "|" + (i.imagePath ?: i.text.hashCode().toString())

    fun setCustomName(item: ShelfItem, name: String?): Long {
        val value = name?.trim()?.take(48)?.takeIf { it.isNotEmpty() }
        val updatedAt = System.currentTimeMillis()
        _items.update { list -> list.map { current ->
            if (same(current, item)) current.copy(customName = value, customNameUpdatedAt = updatedAt) else current
        } }
        scope.launch { persistCurrent() }
        return updatedAt
    }

    suspend fun setSyncIdentityAndAwait(item: ShelfItem, originDeviceId: String, itemKey: String): Boolean =
        withContext(Dispatchers.IO) {
            if (!originDeviceId.matches(Regex("[0-9a-f]{8}")) || !itemKey.matches(Regex("[0-9a-f]{64}"))) return@withContext false
            _items.update { list -> list.map { current ->
                if (same(current, item)) current.copy(syncOriginDeviceId = originDeviceId, syncItemKey = itemKey) else current
            } }
            persistCurrent()
        }

    suspend fun setRemoteCustomNameAndAwait(originDeviceId: String, itemKey: String, name: String?, updatedAt: Long): Boolean =
        withContext(Dispatchers.IO) {
            if (!originDeviceId.matches(Regex("[0-9a-f]{8}")) || !itemKey.matches(Regex("[0-9a-f]{64}")) || updatedAt <= 0L) return@withContext false
            if (!_loaded.value) _loaded.first { it }
            var found = false
            _items.update { list -> list.map { current ->
                if (current.syncOriginDeviceId == originDeviceId && current.syncItemKey == itemKey) {
                    found = true
                    if (updatedAt < current.customNameUpdatedAt) current
                    else current.copy(customName = name, customNameUpdatedAt = updatedAt)
                } else current
            } }
            found && persistCurrent()
        }

    fun isRemote(i: ShelfItem): Boolean = remoteKeys.contains(keyOf(i))

    private fun isTombstoned(item: ShelfItem): Boolean = deletionTombstones.contains(item)

    /** Legacy rows have no capture-time privacy proof and must be reviewed explicitly. */
    fun legacyBackfillCandidates(): List<ShelfItem> =
        _items.value.filter { it.captureEligible == null && !isTombstoned(it) }

    private fun sameApp(a: ShelfItem, b: ShelfItem): Boolean {
        val pa = a.sourcePkg
        val pb = b.sourcePkg
        return if (pa != null && pb != null) pa == pb else a.source == b.source
    }

    // أي مجموعة فيها أقل من عنصرين بتتفك (إلا المجموعة اليدوية الشغالة)
    private fun normalize(list: List<ShelfItem>): List<ShelfItem> {
        val keep = _manual.value?.id
        val counts = HashMap<String, Int>()
        for (i in list) {
            val g = i.groupId
            if (g != null) counts[g] = (counts[g] ?: 0) + 1
        }
        var changed = false
        val out = list.map { i ->
            val g = i.groupId
            if (g != null && g != keep && (counts[g] ?: 0) < 2) {
                changed = true
                i.copy(groupId = null, groupName = null, groupNote = null)
            } else {
                i
            }
        }
        return if (changed) out else list
    }

    private fun placeNew(list: List<ShelfItem>, item: ShelfItem): List<ShelfItem> {
        val manual = _manual.value
        if (manual != null) {
            val idle = ShelfBehavior.manualIdleMin * 60_000L
            if (idle > 0L && item.timestamp - manualLastAt > idle) {
                _manual.value = null
            } else {
                manualLastAt = item.timestamp
                return listOf(item.copy(groupId = manual.id, groupName = manual.name)) + list
            }
        }

        if (!ShelfBehavior.autoGroup) return listOf(item) + list
        val last = list.firstOrNull() ?: return listOf(item)

        if (ShelfBehavior.groupSameApp && !sameApp(last, item)) return listOf(item) + list

        var window = ShelfBehavior.groupWindowSec * 1000L
        if (ShelfBehavior.groupCodeFile) {
            val g0 = last.groupId
            val hasFile = isFileLike(last.text) || isFileLike(item.text) ||
                (g0 != null && list.any { it.groupId == g0 && isFileLike(it.text) })
            if (hasFile) window = maxOf(window, 300_000L)
        }
        if (item.timestamp - last.timestamp > window) return listOf(item) + list

        val gid = last.groupId ?: newGroupId()
        val joined = item.copy(groupId = gid, groupName = last.groupName)
        val rest = if (last.groupId == null) {
            list.map { if (it === last) it.copy(groupId = gid) else it }
        } else {
            list
        }
        return listOf(joined) + rest
    }

    /** Adds text and reports whether it passed repository validation. */
    fun addIfAccepted(
        text: String, source: String, pkg: String? = null, remote: Boolean = false,
        captureEligible: Boolean? = null, remoteDeviceId: String? = null, remoteDeviceName: String? = null,
        syncOriginDeviceId: String? = null, syncItemKey: String? = null
    ): Boolean {
        val t = text.trim()
        if (t.isEmpty() || isGarbage(t)) return false
        _items.update { list ->
            val old = list.firstOrNull { it.imagePath == null && it.text == t }
            val rest = if (old != null) list.filterNot { it === old } else list
            val item = ShelfItem(
                text = t,
                source = source,
                timestamp = nextTs(),
                isPinned = old?.isPinned ?: false,
                sourcePkg = pkg,
                captureEligible = if (remote) false else captureEligible,
                remoteDeviceId = remoteDeviceId,
                remoteDeviceName = remoteDeviceName,
                syncOriginDeviceId = syncOriginDeviceId,
                syncItemKey = syncItemKey
            )
            if (remote) remoteKeys.add(keyOf(item))
            normalize(if (remote) listOf(item) + rest else placeNew(rest, item))
        }
        return true
    }

    fun add(
        text: String, source: String, pkg: String? = null, remote: Boolean = false,
        captureEligible: Boolean? = null
    ) {
        addIfAccepted(text, source, pkg, remote, captureEligible)
    }

    /** Wait for initial history hydration before accepting remote text, then acknowledge only durable writes. */
    suspend fun addRemoteTextAndAwait(
        text: String, source: String, remoteDeviceId: String? = null, remoteDeviceName: String? = null,
        syncOriginDeviceId: String? = null, syncItemKey: String? = null
    ): TextInsertResult = withContext(Dispatchers.IO) {
            if (!_loaded.value) _loaded.first { it }
            if (!addIfAccepted(text, source, null, true, false, remoteDeviceId, remoteDeviceName, syncOriginDeviceId, syncItemKey)) {
                TextInsertResult.REJECTED
            } else if (persistCurrent()) {
                TextInsertResult.PERSISTED
            } else {
                TextInsertResult.RETRY
            }
        }

    /**
     * Inserts an image and waits for its history snapshot to be persisted.
     * RetryRetained means the in-memory item owns the file, but durable save failed.
     */
    suspend fun addImageAndAwait(
        path: String, source: String, pkg: String? = null, remote: Boolean = false,
        captureEligible: Boolean? = null, remoteDeviceId: String? = null, remoteDeviceName: String? = null,
        syncOriginDeviceId: String? = null, syncItemKey: String? = null
    ): ImageInsertResult = withContext(Dispatchers.IO) {
        if (historyManager == null) return@withContext ImageInsertResult.Rejected
        // Do not persist an image snapshot before startup history has been loaded;
        // otherwise an early relay receive could overwrite older saved entries.
        if (!_loaded.value) _loaded.first { it }

        val file = File(path)
        if (!file.isFile || !file.canRead()) return@withContext ImageInsertResult.Rejected
        val hash = ImageStore.hashOf(path) ?: return@withContext ImageInsertResult.Rejected

        synchronized(imageInsertLock) {
            val existing = _items.value.firstOrNull { it.imagePath != null && it.imageHash == hash }
            val reusableExisting = existing?.takeIf { candidate ->
                candidate.imagePath?.let { candidatePath ->
                    val candidateFile = File(candidatePath)
                    candidateFile.isFile && candidateFile.canRead()
                } == true
            }
            if (reusableExisting != null) {
                if (reusableExisting.imagePath != path) ImageStore.delete(path)
                _items.update { list ->
                    val rest = list.filterNot { same(it, reusableExisting) }
                    val bumped = reusableExisting.copy(
                        timestamp = nextTs(),
                        groupId = null,
                        groupName = null,
                        pastedAt = 0L,
                        captureEligible = if (remote) false else captureEligible ?: reusableExisting.captureEligible,
                        remoteDeviceId = remoteDeviceId ?: reusableExisting.remoteDeviceId,
                        remoteDeviceName = remoteDeviceName ?: reusableExisting.remoteDeviceName,
                        syncOriginDeviceId = syncOriginDeviceId ?: reusableExisting.syncOriginDeviceId,
                        syncItemKey = syncItemKey ?: reusableExisting.syncItemKey
                    )
                    if (remote) remoteKeys.add(keyOf(bumped))
                    normalize(if (remote) listOf(bumped) + rest else placeNew(rest, bumped))
                }
            } else {
                _items.update { list ->
                    val rest = if (existing != null) list.filterNot { same(it, existing) } else list
                    val item = ShelfItem(
                        text = "",
                        source = source,
                        timestamp = nextTs(),
                        isPinned = existing?.isPinned ?: false,
                        imagePath = path,
                        imageHash = hash,
                        sourcePkg = pkg,
                        captureEligible = if (remote) false else captureEligible,
                        remoteDeviceId = remoteDeviceId,
                        remoteDeviceName = remoteDeviceName,
                        syncOriginDeviceId = syncOriginDeviceId,
                        syncItemKey = syncItemKey
                    )
                    if (remote) remoteKeys.add(keyOf(item))
                    normalize(if (remote) listOf(item) + rest else placeNew(rest, item))
                }
            }
        }

        if (persistCurrent()) ImageInsertResult.Persisted else ImageInsertResult.RetryRetained
    }

    /** Backward-compatible fire-and-forget API for existing callers. */
    fun addImage(
        path: String, source: String, pkg: String? = null, remote: Boolean = false,
        captureEligible: Boolean? = null
    ) {
        scope.launch { addImageAndAwait(path, source, pkg, remote, captureEligible) }
    }

    fun togglePin(item: ShelfItem) {
        _items.update { list ->
            list.map { if (same(it, item)) it.copy(isPinned = !it.isPinned) else it }
        }
    }

    fun setPinned(targets: List<ShelfItem>, pinned: Boolean) {
        _items.update { list ->
            list.map { i -> if (targets.any { same(i, it) }) i.copy(isPinned = pinned) else i }
        }
    }

    // علامة "اتلصق/اتنسخت": ما بتغيّرش الترتيب
    fun markPasted(item: ShelfItem, pasted: Boolean) {
        val t = if (pasted) System.currentTimeMillis() else 0L
        _items.update { list ->
            list.map { if (same(it, item)) it.copy(pastedAt = t) else it }
        }
    }

    // ---------- الحذف مع التراجع ----------

    // Keep deleted items and their image files available for Undo for 20 seconds.
    private fun stash(removed: List<ShelfItem>) {
        if (removed.isEmpty()) return
        val undoId = nextTs()
        synchronized(imageInsertLock) {
            undoBuf = removed
            _undo.value = UndoInfo(undoId, removed.size)
        }
        deletionTombstones.markDeleted(removed)
        for (r in removed) {
            if (r.imagePath == null) rememberDismissed(r.text) else r.imageHash?.let { rememberDismissedImage(it) }
        }
        // Persist the tombstone with the reduced item list; startup filters tombstoned rows
        // even if a previous snapshot write was interrupted.
        scope.launch { persistCurrent() }
        val imgs = removed.mapNotNull { it.imagePath }
        scope.launch {
            delay(20_000)
            synchronized(imageInsertLock) {
                // Expire only this Undo generation; a newer deletion may have replaced it.
                if (_undo.value?.id == undoId) {
                    undoBuf = emptyList()
                    _undo.value = null
                }
                // Include any newer Undo buffer when deciding which files are still owned.
                val keep = _items.value.mapNotNull { it.imagePath }.toSet() +
                    undoBuf.mapNotNull { it.imagePath }
                for (p in imgs) if (p !in keep) ImageStore.delete(p)
            }
        }
    }

    fun undo() {
        synchronized(imageInsertLock) {
            val back = undoBuf
            if (back.isEmpty()) return
            undoBuf = emptyList()
            _undo.value = null
            deletionTombstones.restore(back)
            for (b in back) {
                if (b.imagePath == null) forgetDismissed(b.text) else b.imageHash?.let { forgetDismissedImage(it) }
            }
            _items.update { list ->
                val have = list.map { keyOf(it) }.toSet()
                val merged = list + back.filter { keyOf(it) !in have }
                normalize(merged.sortedByDescending { it.timestamp })
            }
            scope.launch { persistCurrent() }
        }
    }

    fun remove(item: ShelfItem) {
        synchronized(imageInsertLock) {
            var gone = false
            _items.update { list ->
                val n = list.filterNot { same(it, item) }
                gone = n.size != list.size
                normalize(n)
            }
            if (gone) stash(listOf(item))
        }
    }

    fun removeMany(targets: List<ShelfItem>) {
        if (targets.isEmpty()) return
        synchronized(imageInsertLock) {
            val gone = _items.value.filter { i -> targets.any { same(i, it) } }
            _items.update { list -> normalize(list.filterNot { i -> targets.any { same(i, it) } }) }
            stash(gone)
        }
    }

    fun clearUnpinned() {
        removeMany(_items.value.filter { !it.isPinned })
    }

    fun clearPasted() {
        removeMany(_items.value.filter { !it.isPinned && it.pastedAt > 0L })
    }

    fun clearImages() {
        removeMany(_items.value.filter { !it.isPinned && it.imagePath != null })
    }

    fun cleanOlderThan(days: Int) {
        if (days <= 0) return
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        removeMany(_items.value.filter { !it.isPinned && it.timestamp < cutoff })
    }

    // ---------- المجموعات ----------

    fun createGroup(targets: List<ShelfItem>, name: String?): String {
        val id = newGroupId()
        val nm = name?.trim()?.takeIf { it.isNotEmpty() }
        _items.update { list ->
            normalize(
                list.map { i ->
                    if (targets.any { same(i, it) }) i.copy(groupId = id, groupName = nm, groupNote = null) else i
                }
            )
        }
        DiagLog.d("repo", "createGroup id=$id targets=${targets.size}")
        return id
    }

    // السحب داخل الرف: ضم كارت لكارت (أو لمجموعته)
    fun dropOn(src: ShelfItem, target: ShelfItem) {
        if (same(src, target)) return
        _items.update { list ->
            val cur = list.firstOrNull { same(it, src) } ?: return@update list
            val tgt = list.firstOrNull { same(it, target) } ?: return@update list
            val gid = tgt.groupId ?: newGroupId()
            val name = tgt.groupName
            val note = if (tgt.groupId == null) null else list.firstOrNull {
                it.groupId == tgt.groupId && !it.groupNote.isNullOrBlank()
            }?.groupNote
            normalize(
                list.map { i ->
                    when {
                        same(i, cur) -> i.copy(groupId = gid, groupName = name, groupNote = note)
                        same(i, tgt) && tgt.groupId == null -> i.copy(groupId = gid, groupName = null, groupNote = null)
                        else -> i
                    }
                }
            )
        }
    }

    /** Add selected items to an existing group without duplicating membership or changing item identity. */
    fun addToGroup(targets: List<ShelfItem>, groupId: String, groupName: String?) {
        if (targets.isEmpty() || groupId.isBlank()) return
        _items.update { list ->
            val note = list.firstOrNull { it.groupId == groupId && !it.groupNote.isNullOrBlank() }?.groupNote
            normalize(
                list.map { item ->
                    if (targets.any { same(item, it) }) item.copy(groupId = groupId, groupName = groupName, groupNote = note)
                    else item
                }
            )
        }
        DiagLog.d("repo", "addToGroup id=$groupId targets=${targets.size}")
    }

    fun removeFromGroup(targets: List<ShelfItem>) {
        _items.update { list ->
            normalize(
                list.map { i ->
                    if (targets.any { same(i, it) }) i.copy(groupId = null, groupName = null, groupNote = null) else i
                }
            )
        }
    }

    fun ungroup(groupId: String) {
        if (_manual.value?.id == groupId) _manual.value = null
        _items.update { list ->
            list.map { if (it.groupId == groupId) it.copy(groupId = null, groupName = null, groupNote = null) else it }
        }
    }

    // بيمسح عناصر المجموعة (المثبّت بيفضل لوحده)
    fun removeGroup(groupId: String) {
        synchronized(imageInsertLock) {
            if (_manual.value?.id == groupId) _manual.value = null
            val gone = _items.value.filter { it.groupId == groupId && !it.isPinned }
            _items.update { list ->
                normalize(
                    list.filterNot { it.groupId == groupId && !it.isPinned }
                        .map { if (it.groupId == groupId) it.copy(groupId = null, groupName = null, groupNote = null) else it }
                )
            }
            stash(gone)
        }
    }

    fun setGroupName(groupId: String, name: String?) {
        val nm = name?.trim()?.takeIf { it.isNotEmpty() }
        _items.update { list ->
            list.map { if (it.groupId == groupId) it.copy(groupName = nm) else it }
        }
        val m = _manual.value
        if (m != null && m.id == groupId) _manual.value = ManualGroup(m.id, nm)
    }

    /** Store a local-only note on all group members so it survives reorder and restart. */
    fun setGroupNote(groupId: String, note: String?) {
        if (groupId.isBlank()) return
        val value = note?.trim()?.take(240)?.takeIf { it.isNotEmpty() }
        _items.update { list ->
            list.map { item -> if (item.groupId == groupId) item.copy(groupNote = value) else item }
        }
    }

    // ---------- المجموعة اليدوية ----------

    fun startManualGroup(name: String?): String {
        val id = newGroupId()
        val nm = name?.trim()?.takeIf { it.isNotEmpty() }
        _manual.value = ManualGroup(id, nm)
        manualLastAt = System.currentTimeMillis()
        return id
    }

    fun endManualGroup() {
        _manual.value = null
        _items.update { list -> normalize(list) }
    }
}
