// Built with BFB.AI
package com.bfbai.superhub.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.quicksettings.TileService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast
import com.bfbai.superhub.sync.SyncManager
import com.bfbai.superhub.utils.DiagLog
import com.bfbai.superhub.utils.HistoryRepository
import com.bfbai.superhub.utils.ImageStore
import com.bfbai.superhub.utils.PrivacyPolicy
import com.bfbai.superhub.utils.ShelfBehavior
import kotlin.math.abs
import java.util.ArrayDeque

private class CaptureReq(
    val manual: Boolean,
    val passive: Boolean,
    val expectChange: Boolean,
    val maxAttempts: Int,
    // Snapshot captured at the event edge. Keeping it in the queue prevents later
    // clipboard writes from replacing an earlier copy while focus is being acquired.
    val snapshot: ClipSnap? = null,
    val sourcePkg: String? = null
)

private enum class Res { DONE, RETRY, WAITING }

class ClipboardAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: ClipboardAccessibilityService? = null

        // مدة اعتبار ضغطة النسخ مصدراً للنص (ملي ثانية)
        private const val TRIGGER_WINDOW = 2500L
        private const val MAX_FOREGROUND_AGE = 10_000L
        private const val CLIPBOARD_POLL_INTERVAL_MS = 400L
    }

    private lateinit var clipboardManager: ClipboardManager
    private val handler = Handler(Looper.getMainLooper())
    private var shelf: ShelfController? = null
    private var clipListener: ClipboardManager.OnPrimaryClipChangedListener? = null

    // خط زمني للتطبيق الأمامي: (الوقت، الحزمة) والحزمة null معناها مصدر مجهول (تطبيق بيعمّي الإتاحة)
    private val fg = ArrayList<Pair<Long, String?>>()

    // سجل محدود لأحداث النسخ الفعلية؛ يحتفظ بالمصدر الصحيح عند الانتقال السريع بين التطبيقات.
    private val copyTriggers = ArrayList<Pair<Long, String>>()

    private var ignoreClipUntil: Long = 0L

    // طابور طلبات حقيقي: لا نستبدل طلبًا سابقًا بطلب أحدث عند النسخ المتتابع.
    // حد أقصى لحماية الذاكرة إذا علّق النظام في إتاحة الحافظة.
    private var captureBusy: Boolean = false
    private var captureToken: Int = 0
    private var captureTimeoutToken: Int = 0
    private var captureTimeoutRunnable: Runnable? = null
    // Clipboard listener snapshots are immutable and cheap to enqueue. Keep enough headroom for rapid bursts.
    private val captureQueue = ClipboardCaptureQueue<CaptureReq>(maxPending = MAX_PENDING_CAPTURE_REQUESTS)

    // آخر نسخة اتعالجت (ختم وقتها من النظام)
    private var lastClipTs: Long = 0L
    // Rejected snapshots have no text/URI, so remember their timestamp separately to stop poll retries.
    private var lastSkippedClipTs: Long = 0L
    // Exact in-memory identity of the last source-policy-blocked snapshot; never persisted/logged.
    private var lastPrivacyBlockedClipTs: Long = 0L
    private var lastPrivacyBlockedText: String? = null
    private var lastPrivacyBlockedUri: String? = null
    private var lastEvtPkg: String? = null
    private var lastCaptured: String? = null
    private var lastHandledClipElapsed: Long = 0L

    // آخر نص لصقناه إحنا من الرف: لو رجع من الحافظة في التقاط سلبي بنتجاهله
    private var lastInsertedText: String? = null

    // آخر تطبيق حصل فيه تحديد نص (لو خرجت منه بعدها، بنفحص الحافظة)
    private var selectionPkg: String? = null
    private var selectionAt: Long = 0L

    // Polling is a fallback for apps/ROMs that omit clipboard-change callbacks.
    // A 400ms cadence reduces missed intermediate copies without busy-looping.
    // قفل الشاشة والفحص الدوري للحافظة
    private var lockReceiver: BroadcastReceiver? = null
    private var pollNullCount = 0

    private val pollRunnable: Runnable = object : Runnable {
        override fun run() {
            try {
                pollClipboard()
            } catch (e: Exception) {
            }
            handler.postDelayed(this, CLIPBOARD_POLL_INTERVAL_MS)
        }
    }

    private val copyTokens = setOf("copy", "نسخ", "انسخ")
    private val copyIdRe = Regex("(^|[_.:/\\-])copy([_.:/\\-]|\$)", RegexOption.IGNORE_CASE)
    private val splitRe = Regex("[^\\p{L}\\p{N}]+")

    private val homePackage: String? by lazy {
        try {
            val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        } catch (e: Exception) {
            null
        }
    }

    val shelfShown: Boolean get() = shelf?.isShown == true

    fun toggleShelf(): Boolean {
        if (shelf?.isShown == true) shelf?.hide() else shelf?.show()
        return shelfShown
    }

    // بتتنادى من شاشة المشاركة بعد ما تحفظ حاجة
    fun popShelf() {
        shelf?.popOpen()
    }

    // التقاط يدوي للحافظة (ممكن يتنادى من أي زرار أو إشعار)
    fun pasteFromShelf() {
        requestCapture(manual = true, passive = true, expectChange = false, maxAttempts = 2)
    }

    private fun dbg(msg: String) {
        DiagLog.d("svc", msg)
        if (ShelfStyle.debug) Toast.makeText(this, "HubSync: $msg", Toast.LENGTH_SHORT).show()
    }

    // ---------- قفل الشاشة ----------

    private fun isLockedNow(): Boolean =
        try {
            (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        } catch (e: Exception) {
            false
        }

    private fun registerLockReceiver() {
        if (lockReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                when (i?.action) {
                    Intent.ACTION_SCREEN_OFF -> shelf?.setLocked(true)
                    Intent.ACTION_USER_PRESENT -> shelf?.setLocked(false)
                    Intent.ACTION_SCREEN_ON -> shelf?.setLocked(isLockedNow())
                }
            }
        }
        val f = IntentFilter()
        f.addAction(Intent.ACTION_SCREEN_OFF)
        f.addAction(Intent.ACTION_SCREEN_ON)
        f.addAction(Intent.ACTION_USER_PRESENT)
        registerReceiver(r, f)
        lockReceiver = r
    }

    // ---------- فحص دوري للحافظة (بيصطاد النسخ اللي النظام ما بلّغناش بيها) ----------

    private fun pollClipboard() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (!pm.isInteractive || isLockedNow()) return
        if (!ShelfBehavior.autoCapture) return
        val ignoring = System.currentTimeMillis() < maxOf(ignoreClipUntil, HistoryRepository.ignoreClipUntil)
        val snap = readClipSnap()
        if (snap == null) {
            pollNullCount++
            if (pollNullCount == 4) DiagLog.d("poll", "clipboard not readable without focus")
            return
        }
        pollNullCount = 0
        val sourcePkg = sourceAt(snap.ts.takeIf { it > 0L } ?: System.currentTimeMillis())
        if (ClipboardPrivacyBlockPolicy.isDuplicate(
                timestamp = snap.ts,
                lastTimestamp = lastPrivacyBlockedClipTs,
                text = snap.text,
                uri = snap.uri?.toString(),
                lastText = lastPrivacyBlockedText,
                lastUri = lastPrivacyBlockedUri
            )) return
        if (snap.ts <= 0L || ClipboardPollPolicy.isDuplicate(
                timestamp = snap.ts,
                skipped = snap.skipped,
                lastClipTimestamp = lastClipTs,
                lastSkippedTimestamp = lastSkippedClipTs,
                hasImage = snap.uri != null,
                text = snap.text,
                lastCapturedText = lastCaptured
            )) return
        // نسخة إحنا اللي عملناها (لصق من الرف أو مزامنة): نعتبرها اتعالجت من غير ما نسجلها
        if (ignoring) {
            lastClipTs = snap.ts
            return
        }
        if (!PrivacyPolicy.allowsCapture(sourcePkg)) {
            rememberPrivacyBlockedSnapshot(snap)
            if (snap.ts > 0L) lastClipTs = snap.ts
            DiagLog.d("poll", "snapshot blocked by source privacy policy")
            return
        }
        DiagLog.d("poll", "new clip ts=${snap.ts}")
        requestCapture(
            manual = false,
            passive = true,
            expectChange = false,
            maxAttempts = 0,
            snapshot = snap,
            sourcePkg = sourcePkg
        )
    }

    private fun rememberPrivacyBlockedSnapshot(snap: ClipSnap) {
        lastPrivacyBlockedClipTs = snap.ts
        lastPrivacyBlockedText = snap.text
        lastPrivacyBlockedUri = snap.uri?.toString()
    }

    // ---------- تمييز التطبيقات ----------

    private fun isSystemNoise(p: String): Boolean =
        p == packageName || p == "com.android.systemui" ||
            p.contains("inputmethod") || p.contains("keyboard")

    private fun isLauncher(p: String): Boolean =
        p.contains("launcher") || (homePackage != null && p == homePackage)

    private fun isIgnored(p: String): Boolean = isSystemNoise(p) || isLauncher(p)

    private fun labelFor(p: String): String {
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString()
        } catch (e: Exception) {
            p.substringAfterLast('.')
        }
    }

    private fun nameOf(pkg: String?): String = if (pkg != null) labelFor(pkg) else tr("تطبيق", "App")

    // وقت الحدث بالساعة العادية
    private fun wall(eventTime: Long): Long =
        if (eventTime > 0L) {
            System.currentTimeMillis() - (SystemClock.uptimeMillis() - eventTime)
        } else {
            System.currentTimeMillis()
        }

    private fun pushFg(t: Long, pkg: String?) {
        val last = fg.lastOrNull()
        // حدّث ختم الوقت حتى لو ظل المستخدم داخل التطبيق نفسه؛ وإلا يصبح سجل الواجهة قديماً.
        if (last != null && last.second == pkg) {
            fg[fg.lastIndex] = Pair(t, pkg)
            return
        }
        fg.add(Pair(t, pkg))
        if (fg.size > 200) fg.removeAt(0)
    }

    // بنشوف التطبيق اللي نافذته نشطة دلوقتي. لو ما قدرناش نقرا اسمه (بيعمّي الإتاحة) نسجله "مجهول"
    private fun evalForeground(t: Long) {
        try {
            val apps = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            val w = apps.firstOrNull { it.isActive }
            if (w == null) {
                pushFg(t, null)
                return
            }
            val p = w.root?.packageName?.toString()
            if (p != null) {
                if (!isSystemNoise(p)) pushFg(t, p)
            } else {
                val last = fg.lastOrNull()
                val recentKnown = last != null && last.second != null && t - last.first < 800L
                if (!recentKnown) pushFg(t, null)
            }
        } catch (e: Exception) {
        }
    }

    private fun markTrigger(pkg: String, eventWallTime: Long = System.currentTimeMillis()) {
        val at = eventWallTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        copyTriggers.removeAll { at - it.first > MAX_FOREGROUND_AGE || it.first - at > MAX_FOREGROUND_AGE }
        copyTriggers.add(at to pkg)
        while (copyTriggers.size > 32) copyTriggers.removeAt(0)
    }

    // ClipDescription.timestamp يستخدم currentTimeMillis، لذلك نقارن به أوقات الأحداث بعد تحويلها إلى wall time.
    // نختار أقرب حدث نسخ زمنيًا، لا آخر حدث وصل؛ وإذا لم توجد أدلة كافية فالمصدر مجهول.
    private fun sourceAt(ts: Long): String? {
        val t = ts.takeIf { it > 0L } ?: System.currentTimeMillis()
        val trigger = copyTriggers.minByOrNull { abs(t - it.first) }
        if (trigger != null && abs(t - trigger.first) <= TRIGGER_WINDOW) return trigger.second
        for (i in fg.indices.reversed()) {
            val e = fg[i]
            val age = t - e.first
            if (age in -250L..MAX_FOREGROUND_AGE) return e.second
        }
        return null
    }

    private fun noteSelection(pkg: String) {
        val now = SystemClock.uptimeMillis()
        val first = selectionPkg != pkg || now - selectionAt > 5000
        selectionPkg = pkg
        selectionAt = now
        if (first) DiagLog.d("svc", "selection in $pkg")
    }

    // ---------- التشغيل ----------

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("ClipboardService", "Service Connected")

        ThemeEngine.init(this)
        PrivacyPolicy.init(this)
        HistoryRepository.init(this)
        SyncManager.start(this)
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        evalForeground(System.currentTimeMillis())

        if (shelf == null) {
            val s = ShelfController(this) { insertIntoFocused(it) }
            s.appNameProvider = { nameOf(sourceAt(System.currentTimeMillis())) }
            s.pkgProvider = { sourceAt(System.currentTimeMillis()) }
            s.onShownChanged = { shown ->
                updatePrefs(shown)
                SuperHubTileService.live?.refresh()
                TileService.requestListeningState(
                    this, ComponentName(this, SuperHubTileService::class.java)
                )
            }
            // لما تدوس على مقبض الرف: نقرا الحافظة (المسار اليدوي)
            s.onOpenedByUser = {
                requestCapture(manual = true, passive = true, expectChange = false, maxAttempts = 2)
            }
            shelf = s
            s.show()
            s.setLocked(isLockedNow())
        }

        clipListener?.let { clipboardManager.removePrimaryClipChangedListener(it) }

        val l = ClipboardManager.OnPrimaryClipChangedListener {
            DiagLog.d("svc", "clip listener fired")
            val until = maxOf(ignoreClipUntil, HistoryRepository.ignoreClipUntil)
            if (System.currentTimeMillis() < until) return@OnPrimaryClipChangedListener
            DiagLog.d("svc", "clip changed event")
            if (!ShelfBehavior.autoCapture) {
                DiagLog.d("svc", "auto capture is off")
                return@OnPrimaryClipChangedListener
            }
            // Read immediately at the clipboard callback edge and enqueue that immutable
            // snapshot. Never process it outside the queue: rapid callbacks must stay ordered.
            val edgeSnapshot = readClipSnap()
            val clipTs = edgeSnapshot?.ts ?: 0L
            val pkg = sourceAt(clipTs.takeIf { it > 0L } ?: System.currentTimeMillis())
            if (!PrivacyPolicy.allowsCapture(pkg)) {
                edgeSnapshot?.let(::rememberPrivacyBlockedSnapshot)
                dbg(tr("الالتقاط متوقف", "Capture blocked") + " [" + (pkg ?: "?") + "]")
                return@OnPrimaryClipChangedListener
            }
            requestCapture(
                manual = false,
                passive = false,
                expectChange = false,
                maxAttempts = if (edgeSnapshot == null || (!edgeSnapshot.skipped && edgeSnapshot.uri == null && edgeSnapshot.text.isNullOrBlank())) 2 else 0,
                snapshot = edgeSnapshot,
                sourcePkg = pkg
            )
        }
        clipListener = l
        clipboardManager.addPrimaryClipChangedListener(l)

        registerLockReceiver()
        readClipSnap()?.let { if (it.ts > 0L) lastClipTs = it.ts }
        handler.removeCallbacks(pollRunnable)
        handler.postDelayed(pollRunnable, CLIPBOARD_POLL_INTERVAL_MS)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        try {
            ThemeEngine.ensure(this)
            ShelfSettings.notifyChanged()
        } catch (e: Exception) {
        }
    }

    // ---------- قراءة الحافظة ----------

    // قراءة عادية بدون تركيز (بترجع null لو فاضية أو النظام منعها)
    private fun readClipSnap(): ClipSnap? {
        return try {
            val clip = clipboardManager.primaryClip ?: return null
            if (clip.itemCount == 0) return null
            val d = clip.description
            val ts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && d != null) d.timestamp else 0L
            val sensitive = ShelfBehavior.ignoreSensitive &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                d?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
            val items = (0 until clip.itemCount).map { clip.getItemAt(it) }
            val imageUri = items.firstNotNullOfOrNull { it.uri }
            val text = items.mapNotNull { item ->
                try { item.coerceToText(this)?.toString()?.takeIf { it.isNotBlank() } }
                catch (_: Exception) { null }
            }.distinct().joinToString("\n").takeIf { it.isNotBlank() }
            val imageMime = d?.hasMimeType("image/*") == true
            val textMime = d == null || d.mimeTypeCount == 0 ||
                (0 until d.mimeTypeCount).any { d.getMimeType(it).startsWith("text/") }
            when {
                sensitive -> ClipSnap(null, null, true, ts, "sensitive")
                imageMime && imageUri != null -> ClipSnap(null, imageUri, false, ts)
                textMime && text != null -> ClipSnap(text, null, false, ts)
                imageMime -> ClipSnap(null, null, true, ts, "image_unavailable")
                textMime -> ClipSnap(null, null, true, ts, "text_unavailable")
                else -> ClipSnap(null, null, true, ts, "unsupported_mime")
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * بيعالج نسخة اتقرت: يحدد مصدرها من ختم وقتها، ويطبق الخصوصية، ويتجاهل اللي اتعالج قبل كده.
     * RETRY معناها الحافظة لسه ما اتحدثتش (أو فاضية) ولسه فيه محاولات.
     */
    private fun processSnap(
        s: ClipSnap,
        req: CaptureReq,
        baseTs: Long,
        baseText: String?,
        attempt: Int,
        direct: Boolean
    ): Res {
        if (s.skipped) {
            if (s.ts > 0L) {
                lastClipTs = s.ts
                lastSkippedClipTs = s.ts
            }
            // Log only a fixed reason code; never include clipboard content or provider text.
            DiagLog.d("capture", "clipboard snapshot ignored: ${s.skipReason ?: "unsupported"}")
            dbg(tr("اتجاهلته (حساس أو مش نص ولا صورة)", "Ignored (sensitive or not text/image)"))
            return Res.DONE
        }
        val text = s.text
        val uri = s.uri
        val empty = uri == null && text.isNullOrBlank()
        if (empty) {
            if (attempt < req.maxAttempts) return Res.RETRY
            dbg(tr("الحافظة فاضية أو النظام منع القراءة", "Clipboard is empty or blocked"))
            if (req.manual) {
                Toast.makeText(
                    this,
                    tr("الحافظة فاضية أو النظام منع القراءة", "Clipboard is empty or blocked"),
                    Toast.LENGTH_SHORT
                ).show()
            }
            return Res.DONE
        }

        val ts = s.ts
        // النسخة لسه هي هي اللي كانت قبل الطلب: يعني التطبيق لسه ما حدّثش الحافظة
        val stale = if (ts > 0L) ts == baseTs else (text != null && text == baseText)
        if (req.expectChange && stale && attempt < req.maxAttempts) return Res.RETRY

        val pkg = req.sourcePkg ?: sourceAt(if (ts > 0L) ts else System.currentTimeMillis())
        if (!PrivacyPolicy.allowsCapture(pkg)) {
            DiagLog.d("svc", "blocked by privacy: pkg=${pkg ?: "?"} ts=$ts")
            dbg(
                tr("الالتقاط متوقف (وضع خاص أو تطبيق مستثنى أو مصدر مجهول)", "Capture blocked (private mode, excluded or unknown app)") +
                    " [" + (pkg ?: "?") + "]"
            )
            if (ts > 0L) lastClipTs = ts
            if (req.manual) {
                Toast.makeText(
                    this,
                    tr("النسخة دي جاية من تطبيق مستثنى أو مجهول، فاتجاهلتها", "This copy came from an excluded or unknown app, so it was ignored"),
                    Toast.LENGTH_LONG
                ).show()
            }
            return Res.DONE
        }

        if (ClipboardRepeatPolicy.shouldSuppress(
                samePayload = uri == null && text != null && text == lastCaptured,
                sameTimestamp = ts == lastClipTs,
                elapsedSinceHandledMs = SystemClock.elapsedRealtime() - lastHandledClipElapsed
            )) {
            DiagLog.d("svc", "same clipboard payload already handled ts=$ts")
            if (req.manual) shelf?.popOpen()
            return Res.DONE
        }

        if (uri != null) {
            val prev = lastClipTs
            if (ts > 0L) lastClipTs = ts
            // Keep the serialized capture queue occupied until the image has actually been
            // persisted. Otherwise a following text clip can overtake this image in History.
            val ownerToken = captureToken
            acceptImage(uri, pkg, req) { failed ->
                try {
                    if (failed) {
                        lastClipTs = prev
                        if (direct) requestCapture(manual = false, passive = false, expectChange = false, maxAttempts = 2)
                    }
                } finally {
                    // A retry enqueue must never prevent the image's owning request from
                    // releasing the serialized queue, even if a downstream callback throws.
                    finishCapture(ownerToken)
                }
            }
            return Res.WAITING
        }

        val t = text ?: return Res.DONE
        if (ts > 0L) lastClipTs = ts
        if (req.passive) {
            if (HistoryRepository.isDismissed(t)) {
                dbg(tr("النص ده اتمسح قبل كده، اتجاهلته", "That text was deleted before, ignored"))
                return Res.DONE
            }
            if (t == lastInsertedText) {
                dbg(tr("ده نص لسه لاصقه، سيبته في مكانه", "That is the text you just pasted, left in place"))
                return Res.DONE
            }
        }
        acceptText(t, pkg, req.passive)
        return Res.DONE
    }

    private fun acceptText(text: String, pkg: String?, passive: Boolean) {
        if (!passive) {
            HistoryRepository.forgetDismissed(text)
            lastInsertedText = null
        }
        lastCaptured = text
        lastHandledClipElapsed = SystemClock.elapsedRealtime()
        val name = nameOf(pkg)
        val targetShelf = shelf
        if (targetShelf != null) {
            targetShelf.add(text, name, true, pkg, captureEligible = true)
        } else {
            // Keep clipboard capture independent from the overlay lifecycle. If the shelf
            // view is temporarily unavailable, save directly to history instead of dropping it.
            HistoryRepository.add(text, name, pkg, captureEligible = true)
            DiagLog.d("capture", "saved text directly because shelf overlay is unavailable")
        }
        dbg(tr("اتسجل من $name", "Saved from $name"))
    }

    // بتحفظ الصورة. onFinished(true) معناها فشلت القراءة
    // Save the image and wait for the history snapshot to become durable before
    // releasing the serialized capture queue.
    private fun acceptImage(uri: Uri, pkg: String?, req: CaptureReq, onFinished: (Boolean) -> Unit) {
        val name = nameOf(pkg)
        DiagLog.d("svc", "image in clipboard, saving (from $name)")
        Thread {
            val path = ImageStore.saveFromUri(this, uri)
            val h = if (path != null) ImageStore.hashOf(path) else null
            var insertResult: HistoryRepository.ImageInsertResult? = null
            if (path != null && !(req.passive && HistoryRepository.isDismissedImage(h))) {
                insertResult = kotlinx.coroutines.runBlocking {
                    var result: HistoryRepository.ImageInsertResult =
                        HistoryRepository.ImageInsertResult.Rejected
                    repeat(3) { attempt ->
                        result = HistoryRepository.addImageAndAwait(path, name, pkg, captureEligible = true)
                        if (result != HistoryRepository.ImageInsertResult.RetryRetained) {
                            return@runBlocking result
                        }
                        if (attempt < 2) kotlinx.coroutines.delay(300L * (attempt + 1))
                    }
                    result
                }
            }

            val posted = handler.post {
                var failed = false
                try {
                    when {
                        path == null -> {
                            failed = true
                            dbg(tr("مقدرتش أقرا الصورة", "Could not read the image") + ": " + (ImageStore.lastError ?: "-"))
                        }
                        req.passive && HistoryRepository.isDismissedImage(h) -> {
                            ImageStore.delete(path)
                            dbg(tr("الصورة دي اتمسحت قبل كده، اتجاهلتها", "That image was deleted before, ignored"))
                        }
                        insertResult == HistoryRepository.ImageInsertResult.Persisted -> {
                            lastHandledClipElapsed = SystemClock.elapsedRealtime()
                            if (h != null) HistoryRepository.forgetDismissedImage(h)
                            shelf?.notifyNew(tr("صورة جديدة من $name", "new image from $name"))
                            dbg(tr("اتسجلت صورة من $name", "Image saved from $name"))
                        }
                        insertResult == HistoryRepository.ImageInsertResult.RetryRetained -> {
                            // The repository owns the in-memory item and file, but durable
                            // persistence could not be confirmed after bounded retries.
                            failed = true
                            dbg(tr("الصورة اتضافت مؤقتًا والحفظ الدائم محتاج إعادة محاولة", "Image added temporarily; durable save needs retry"))
                        }
                        else -> {
                            failed = true
                            ImageStore.delete(path)
                            dbg(tr("فشل حفظ الصورة في السجل", "Could not commit image to history"))
                        }
                    }
                } catch (e: Exception) {
                    failed = true
                    DiagLog.d("capture", "image history commit failed: ${e.javaClass.simpleName}")
                } finally {
                    // Completion is the queue's ownership hand-off; it must run on every path.
                    onFinished(failed)
                }
            }
            if (!posted) {
                // The main looper is no longer accepting callbacks. Do not report a
                // successful capture when the history hand-off could not be completed.
                onFinished(true)
            }
        }.start()
    }

    // ---------- الالتقاط بالتركيز (بطابور) ----------

    private fun requestCapture(
        manual: Boolean,
        passive: Boolean,
        expectChange: Boolean,
        maxAttempts: Int,
        snapshot: ClipSnap? = null,
        sourcePkg: String? = null
    ) {
        if (!manual && !ShelfBehavior.autoCapture) {
            DiagLog.d("svc", "auto capture is off")
            return
        }
        // بلاش نسرق التركيز لو الالتقاط ممنوع؛ استخدم ختم الحافظة الفعلي إن أمكن، لا وقت وصول الطلب.
        val initialSnapshot = snapshot ?: if (!manual) readClipSnap() else null
        val clipTs = initialSnapshot?.ts ?: 0L
        val sourceTime = clipTs.takeIf { it > 0L } ?: System.currentTimeMillis()
        val resolvedSource = sourcePkg ?: sourceAt(sourceTime)
        if (!manual && !PrivacyPolicy.allowsCapture(resolvedSource)) {
            initialSnapshot?.let(::rememberPrivacyBlockedSnapshot)
            DiagLog.d("svc", "capture skipped by privacy before focus")
            return
        }
        // Snapshot the clipboard now, before a later rapid copy can overwrite it.
        // If Android blocks this read, keep a queued focus-capture request as fallback.
        val snap = initialSnapshot?.takeIf { it.skipped || it.uri != null || !it.text.isNullOrBlank() }
        val snapPkg = sourcePkg ?: snap?.let { sourceAt(it.ts.takeIf { ts -> ts > 0L } ?: System.currentTimeMillis()) }
        val req = CaptureReq(manual, passive, expectChange, maxAttempts, snap, snapPkg)
        // Deduplicate by payload, not timestamp alone. Include the active request as well
        // as queued requests so overlapping listener/Accessibility callbacks cannot enqueue
        // a second copy while the first one is still being processed.
        val payloadKey = snap?.let { ClipboardPayloadKey(it.text, it.uri?.toString(), it.skipped, it.ts) }
        if (snap != null && ClipboardRepeatPolicy.shouldSuppress(
                samePayload = snap.uri == null && snap.text != null && snap.text == lastCaptured,
                sameTimestamp = snap.ts == lastClipTs,
                elapsedSinceHandledMs = SystemClock.elapsedRealtime() - lastHandledClipElapsed
            )) {
            DiagLog.d("capture", "same payload already captured; duplicate ignored")
            return
        }
        when (captureQueue.offer(req, payloadKey)) {
            ClipboardCaptureQueue.OfferResult.STARTED -> {
                DiagLog.d("capture", "started ts=${snap?.ts ?: 0L} pending=${captureQueue.pendingCount}")
                captureBusy = true
                runCaptureRequest(req)
            }
            ClipboardCaptureQueue.OfferResult.QUEUED ->
                DiagLog.d("capture", "queued ts=${snap?.ts ?: 0L} pending=${captureQueue.pendingCount}")
            ClipboardCaptureQueue.OfferResult.DUPLICATE ->
                DiagLog.d("capture", "identical payload already active or queued; duplicate ignored")
            ClipboardCaptureQueue.OfferResult.FULL ->
                DiagLog.d("capture", "queue full; request dropped")
        }
    }

    private fun runCaptureRequest(req: CaptureReq) {
        val snap = req.snapshot
        if (snap != null) {
            val result = processSnap(snap, req, lastClipTs, lastCaptured, 0, true)
            when {
                result == Res.RETRY && req.maxAttempts > 0 ->
                    startCapture(CaptureReq(req.manual, req.passive, req.expectChange, req.maxAttempts, null, req.sourcePkg))
                result == Res.WAITING -> Unit // async image persistence owns queue completion
                else -> finishCapture()
            }
            return
        }
        startCapture(req)
    }

    private fun startCapture(req: CaptureReq) {
        val s = shelf
        if (s == null) {
            finishCapture()
            return
        }
        val token = ++captureToken
        // Safety timeout protects only the focus/overlay response, not asynchronous image I/O.
        captureTimeoutRunnable?.let(handler::removeCallbacks)
        captureTimeoutToken = token
        val timeout = Runnable {
            if (captureToken == token && captureBusy) finishCapture(token)
        }
        captureTimeoutRunnable = timeout
        handler.postDelayed(timeout, 8000)
        captureLoop(s, 0, lastClipTs, lastCaptured, req, token)
    }

    /** Complete only the request that owns the current token; stale overlay callbacks must not
     * release a newer queued request after the safety timeout has advanced the queue. */
    private fun finishCapture(expectedToken: Int? = null) {
        if (expectedToken != null && (captureToken != expectedToken || !captureBusy)) return
        captureTimeoutRunnable?.let(handler::removeCallbacks)
        captureTimeoutRunnable = null
        captureTimeoutToken = 0
        captureToken++ // invalidate any outstanding callback and safety timeout
        captureBusy = false
        val next = captureQueue.complete()
        if (next != null) {
            captureBusy = true
            handler.postDelayed({
                if (captureBusy) runCaptureRequest(next.request)
            }, 20)
        }
    }

    private fun captureLoop(
        s: ShelfController,
        attempt: Int,
        baseTs: Long,
        baseText: String?,
        req: CaptureReq,
        token: Int
    ) {
        if (captureToken != token || !captureBusy) return
        s.captureClip { snap ->
            // The overlay can return after timeout. Never let an obsolete result mutate history
            // or finish the request currently being processed.
            if (captureToken != token || !captureBusy) return@captureClip
            when (processSnap(snap, req, baseTs, baseText, attempt, false)) {
                Res.RETRY -> handler.postDelayed({
                    if (captureToken == token && captureBusy) {
                        captureLoop(s, attempt + 1, baseTs, baseText, req, token)
                    }
                }, 250)
                Res.DONE -> finishCapture(token)
                Res.WAITING -> {
                    // The overlay response arrived; image persistence may legitimately take
                    // longer than the overlay timeout. Let its completion own queue advancement.
                    if (captureTimeoutToken == token) {
                        captureTimeoutRunnable?.let(handler::removeCallbacks)
                        captureTimeoutRunnable = null
                        captureTimeoutToken = 0
                    }
                }
            }
        }
    }

    // ---------- الأحداث ----------

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        val wt = wall(event.eventTime)
        if (pkg != lastEvtPkg) {
            lastEvtPkg = pkg
            DiagLog.d("evt", "pkg=$pkg type=${AccessibilityEvent.eventTypeToString(event.eventType)}")
        }
        // سجل حزمة الحدث نفسه؛ لا تنتظر حدث تبدّل النافذة فقط، فقد لا يصدره التطبيق عند النسخ.
        if (pkg != null && !isSystemNoise(pkg) && !isLauncher(pkg)) pushFg(wt, pkg)

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> evalForeground(wt)

            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg == null || isSystemNoise(pkg)) return
                pushFg(wt, pkg)

                // خرجت من تطبيق بعد ما حددت فيه نص: غالباً نسخت، نفحص الحافظة
                val sp = selectionPkg
                if (sp != null && pkg != sp && SystemClock.uptimeMillis() - selectionAt < 60_000) {
                    selectionPkg = null
                    markTrigger(sp, wall(selectionAt))
                    if (PrivacyPolicy.allowsCapture(sp)) {
                        // The clipboard listener is the authoritative event edge and snapshots
                        // each new clip immediately. A delayed read here can only see a later copy.
                        DiagLog.d("svc", "left $sp after selection; waiting for clipboard listener")
                    } else {
                        DiagLog.d("svc", "left excluded app $sp after selection, skipped")
                    }
                }
            }

            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (pkg == null || isSystemNoise(pkg)) return
                if (looksLikeCopy(event)) {
                    markTrigger(pkg, wt)
                    if (!PrivacyPolicy.allowsCapture(pkg)) {
                        dbg(tr("ضغطة نسخ في تطبيق مستثنى، اتجاهلتها", "Copy tap in an excluded app, ignored") + " [$pkg]")
                        return
                    }
                    // Do not read the clipboard after a delay: another rapid copy may already
                    // have replaced this value. The clipboard-change listener captures the
                    // immutable snapshot at the actual change edge; this event only attributes source.
                    DiagLog.d("svc", "copy tap in $pkg; awaiting clipboard-change snapshot")
                }
            }

            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> {
                if (pkg != null && !isIgnored(pkg)) noteSelection(pkg)
            }

            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> {
                if (pkg == null || isIgnored(pkg)) return
                // المؤشر لوحده مش تحديد
                if (event.fromIndex == event.toIndex) return
                noteSelection(pkg)
            }
        }
    }

    // هل الضغطة كانت على زرار "نسخ" أو "Copy"؟ أول كلمة لازم تكون "نسخ"/"copy"
    // ("نسخة احتياطية" و"Copyright" ما بيتحسبوش)
    private fun looksLikeCopy(e: AccessibilityEvent): Boolean {
        val texts = ArrayList<String>()
        var id: String? = null
        try {
            e.text?.forEach { texts.add(it.toString()) }
            e.contentDescription?.let { texts.add(it.toString()) }
            val n = e.source
            if (n != null) {
                n.text?.let { texts.add(it.toString()) }
                n.contentDescription?.let { texts.add(it.toString()) }
                id = n.viewIdResourceName
            }
        } catch (ex: Exception) {
        }
        for (t in texts) {
            val s = t.trim().lowercase()
            if (s.isEmpty() || s.length > 24) continue
            val tokens = s.split(splitRe).filter { it.isNotEmpty() }
            if (tokens.isNotEmpty() && tokens.size <= 3 && tokens[0] in copyTokens) return true
        }
        if (id != null && copyIdRe.containsMatchIn(id)) return true
        return false
    }

    private fun updatePrefs(isVisible: Boolean) {
        val prefs = getSharedPreferences("SuperHubPrefs", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("shelf_visible", isVisible).apply()
    }

    // بيلصق النص في الخانة المفتوحة: بيرجّع true لو نجح
    fun insertIntoFocused(text: String): Boolean {
        val node = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (node == null) {
            Toast.makeText(
                this,
                tr("اضغط على خانة الكتابة الأول", "Tap a text field first"),
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
        ignoreClipUntil = System.currentTimeMillis() + 2500
        // الحافظة هتبقى فيها النص ده، فنعتبره "اتلقط" وما نحركهوش من مكانه
        lastCaptured = text
        lastInsertedText = text
        clipboardManager.setPrimaryClip(ClipData.newPlainText("shelf", text))

        var ok = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        if (!ok) {
            val old = if (node.isShowingHintText) "" else node.text?.toString().orEmpty()
            val s = minOf(node.textSelectionStart.coerceAtLeast(0), old.length)
            val e = minOf(node.textSelectionEnd.coerceAtLeast(s), old.length)
            val merged = old.substring(0, s) + text + old.substring(e)

            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, merged)
            }
            ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
        return ok
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        handler.removeCallbacksAndMessages(null)
        try {
            lockReceiver?.let { unregisterReceiver(it) }
        } catch (e: Exception) {
        }
        lockReceiver = null
        SyncManager.stop()
        clipListener?.let { clipboardManager.removePrimaryClipChangedListener(it) }
        clipListener = null
        shelf?.destroy()
        shelf = null
        updatePrefs(false)
        super.onDestroy()
    }
}
