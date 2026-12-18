// Built with BFB.AI — Built For Benefits, by AI
package com.bfbai.superhub.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.text.TextWatcher
import android.widget.EditText
import android.view.DragEvent
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.bfbai.superhub.R
import com.bfbai.superhub.ui.GroupNameActivity
import com.bfbai.superhub.ui.HistoryActivity
import com.bfbai.superhub.ui.PairingActivity
import com.bfbai.superhub.ui.NotesActivity
import com.bfbai.superhub.ui.SettingsActivity
import com.bfbai.superhub.utils.Detection
import com.bfbai.superhub.utils.DiagLog
import com.bfbai.superhub.utils.HistoryRepository
import com.bfbai.superhub.utils.ImageStore
import com.bfbai.superhub.utils.ItemKind
import com.bfbai.superhub.utils.PrivacyPolicy
import com.bfbai.superhub.utils.PersonalNote
import com.bfbai.superhub.utils.PersonalNotesRepository
import com.bfbai.superhub.utils.ShelfBehavior
import com.bfbai.superhub.utils.ShelfMenuDismissPolicy
import com.bfbai.superhub.utils.SmartDetector
import com.bfbai.superhub.utils.SourceIcons
import com.bfbai.superhub.utils.Thumbs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

data class ShelfItem(
    val text: String,
    val source: String,
    val timestamp: Long = System.currentTimeMillis(),
    var isPinned: Boolean = false,
    val imagePath: String? = null,
    val imageHash: String? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val pastedAt: Long = 0L,
    val sourcePkg: String? = null,
    // null = legacy/unprovenanced; true = capture passed source privacy checks; false = local-only.
    val captureEligible: Boolean? = null,
    val remoteDeviceId: String? = null,
    val remoteDeviceName: String? = null,
    // Local-only note attached to the containing group; legacy records default to null.
    val groupNote: String? = null
)

/** نتيجة قراءة الحافظة: النص أو الصورة، وهل اتجاهلناها، وختم وقت النسخ من النظام */
class ClipSnap(val text: String?, val uri: Uri?, val skipped: Boolean, val ts: Long, val skipReason: String? = null)

internal fun withAlpha(color: Int, alpha: Int): Int = (alpha shl 24) or (color and 0x00FFFFFF)

private val PRIVATE_COLOR: Int = Color.parseColor("#FF9800")
private val MANUAL_COLOR: Int = Color.parseColor("#B388FF")
private val GROUP_COLORS: IntArray = intArrayOf(
    Color.parseColor("#4DE1E1"),
    Color.parseColor("#FFB020"),
    Color.parseColor("#C792FF"),
    Color.parseColor("#3DDC97"),
    Color.parseColor("#4DA3FF"),
    Color.parseColor("#FF8FB1")
)

/** كل شكل الرف وسلوكه في مكان واحد. القيم بتتحمل من الإعدادات (ShelfSettings) */
object ShelfStyle {
    /** Independent opacity controls for collapsed and expanded shelf states. */
    var idleOpacity: Float = 0.28f
    var openOpacity: Float = 0.96f

    var panelColor: Int = Color.parseColor("#E60B1B3A")
    var panelGradient: Boolean = false
    var panelTop: Int = Color.parseColor("#D91A3563")
    var panelBottom: Int = Color.parseColor("#E60A1730")
    var panelStroke: Int = Color.parseColor("#334DE1E1")
    var handleColor: Int = Color.parseColor("#E60B1B3A")
    var accent: Int = Color.parseColor("#4DE1E1")
    var textColor: Int = Color.WHITE
    var subTextColor: Int = Color.parseColor("#9FB3D1")
    var metaColor: Int = Color.parseColor("#4DE1E1")
    var menuColor: Int = Color.parseColor("#F20E1F42")
    var boldText: Boolean = true
    var fontFamily: String = ""
    var textScale: Float = 1f

    var cornerDp: Float = 18f
    var cardCornerDp: Float = 14f

    var cardFillColor: Int = Color.parseColor("#1E3A6D")
    var cardFillAlpha: Int = 0x59
    var cardStrokeColor: Int = Color.parseColor("#4DE1E1")
    var cardStrokeAlpha: Int = 0x66
    var cardTintByKind: Boolean = false
    var cardGradient: Boolean = false
    var cardGradientEndAlpha: Int = 0x10
    var rotateTextColors: Boolean = false
    var neutralColor: Int = Color.parseColor("#B7C7E4")
    var imageColor: Int = Color.parseColor("#FF8FB1")

    var pastedAlpha: Float = 0.5f

    var blurEnabled: Boolean = true
    var blurRadiusDp: Float = 28f

    var closedWidthDp: Float = 38f
    var closedHeightDp: Float = 82f
    var freeClosedSquareDp: Float = 78f
    var freeClosedSquareEnabled: Boolean = true
    var menuWidthDp: Float = 210f
    var dropZoneSquareDp: Float = 148f
    var dropZoneSquareEnabled: Boolean = true
    var expandedWidthDp: Float = 280f
    var expandedHeightDp: Float = 560f
    var peekHeightDp: Float = 220f
    var dropZoneWidthDp: Float = 120f
    var dropZoneHeightDp: Float = 240f

    var snapThresholdDp: Float = 24f

    var autoCloseMs: Long = 10_000L
    var otpTtlMs: Long = 60_000L
    var previewChars: Int = 400

    var dragWakesShelf: Boolean = true

    var deleteColorStart: Int = Color.parseColor("#F28B82")
    var deleteColorEnd: Int = Color.WHITE
    var swipeThreshold: Float = 0.4f

    var throwEnabled: Boolean = true
    var throwAction: String = "hide"
    var throwMinSpeedDp: Float = 1200f

    var debug: Boolean = true

    val kindColors: Map<ItemKind, Int> = mapOf(
        ItemKind.OTP to Color.parseColor("#FFB020"),
        ItemKind.LINK to Color.parseColor("#4DA3FF"),
        ItemKind.PHONE to Color.parseColor("#3DDC97"),
        ItemKind.EMAIL to Color.parseColor("#C792FF")
    )

    var textPalette: List<Int> = listOf(
        Color.parseColor("#4DE1E1"),
        Color.parseColor("#B388FF"),
        Color.parseColor("#FF8FB1"),
        Color.parseColor("#B8E986")
    )

    fun tf(style: Int): Typeface {
        if (fontFamily.isEmpty()) return Typeface.defaultFromStyle(style)
        return try {
            Typeface.create(fontFamily, style)
        } catch (e: Exception) {
            Typeface.defaultFromStyle(style)
        }
    }

    private fun p(
        panel: String, handle: String, stroke: String, accentC: String, text: String,
        sub: String, meta: String, menu: String, card: String, cardA: Int,
        cardStrokeC: String, cardStrokeA: Int, bold: Boolean, blur: Float, neutral: String
    ) {
        panelColor = Color.parseColor(panel)
        // Keep optional gradient endpoints in sync with the selected preset.
        // Otherwise enabling the gradient after switching presets can resurrect stale colors.
        panelTop = panelColor
        panelBottom = panelColor
        handleColor = Color.parseColor(handle)
        panelStroke = Color.parseColor(stroke)
        accent = Color.parseColor(accentC)
        textColor = Color.parseColor(text)
        subTextColor = Color.parseColor(sub)
        metaColor = Color.parseColor(meta)
        menuColor = Color.parseColor(menu)
        cardFillColor = Color.parseColor(card)
        cardFillAlpha = cardA
        cardStrokeColor = Color.parseColor(cardStrokeC)
        cardStrokeAlpha = cardStrokeA
        boldText = bold
        blurRadiusDp = blur
        neutralColor = Color.parseColor(neutral)
    }

    // ستة قوالب احترافية، مع الإبقاء على أسماء القوالب القديمة للتوافق.
    fun applyPreset(name: String) {
        // Reset flags that are not part of p(); otherwise a previous preset can leak
        // saturated kind-tints, gradients, or rotating text colors into the next one.
        panelGradient = false
        cardGradient = false
        cardTintByKind = false
        rotateTextColors = false
        cardGradientEndAlpha = 0x18
        when (name.lowercase()) {
            "ocean", "glass" -> p(
                "#F20B2038", "#F2152D49", "#35FFFFFF", "#76BFCB", "#F1F6FA",
                "#A9BBCB", "#9BCBD2", "#F21A2B40", "#8299AD", 0x4A,
                "#91B8C7", 0x55, false, 22f, "#B4C4D2"
            )
            "graphite", "amoled" -> p(
                "#F2121720", "#F21B222D", "#32FFFFFF", "#AAB7C6", "#F0F3F6",
                "#A5AFBA", "#C0CAD4", "#F4161D27", "#8995A3", 0x48,
                "#AAB6C3", 0x55, false, 16f, "#AAB4C0"
            )
            "aurora" -> p(
                "#F2121428", "#F41A2038", "#3B9A91C8", "#B5A5D9", "#F5F3FA",
                "#C0B9D1", "#B8B0D9", "#F41B2038", "#8D83A8", 0x4A,
                "#B5A5D9", 0x55, false, 24f, "#D0C9DD"
            )
            "frost" -> p(
                "#F21B2A38", "#F4263A4A", "#3CFFFFFF", "#9CBAC8", "#F1F6F8",
                "#B1C2CB", "#A7C5CF", "#F41B2A38", "#91AAB5", 0x48,
                "#B4CDD5", 0x55, false, 26f, "#C3D1D8"
            )
            "emerald" -> p(
                "#F2102925", "#F41A3932", "#3986B9A5", "#8CC4AE", "#F0F6F2",
                "#ADC4B8", "#A3CDB8", "#F412302A", "#789B8C", 0x48,
                "#9CC8B4", 0x55, false, 21f, "#B7D0C3"
            )
            "professional" -> p(
                "#F51B2733", "#F5253544", "#3DFFFFFF", "#9DB8CC", "#F2F5F8",
                "#B3C0CB", "#AFC6D5", "#F51B2733", "#8799A8", 0x48,
                "#A9BBC8", 0x55, false, 20f, "#C3CFD8"
            )
            "day" -> {
                p("#F2F5F9", "#FFFFFFFF", "#B8C7D8", "#1769AA", "#172B40",
                    "#52677D", "#1769AA", "#F8FAFC", "#DCE6F0", 0x38,
                    "#8CA4BC", 0x55, false, 8f, "#52677D")
                panelTop = Color.parseColor("#F8FAFC")
                panelBottom = Color.parseColor("#EAF0F6")
                panelGradient = true
                cardFillAlpha = 0x58
                cardGradient = false
                cardTintByKind = false
                rotateTextColors = false
                textScale = 1.05f
            }
            "classic" -> p(
                "#E60B1B3A", "#E60B1B3A", "#334DE1E1", "#4DE1E1", "#FFFFFF",
                "#9FB3D1", "#4DE1E1", "#F20E1F42", "#1E3A6D", 0x59,
                "#4DE1E1", 0x66, true, 28f, "#B7C7E4"
            )
            else -> p(
                "#E60B1B3A", "#E60B1B3A", "#334DE1E1", "#4DE1E1", "#FFFFFF",
                "#9FB3D1", "#4DE1E1", "#F20E1F42", "#1E3A6D", 0x59,
                "#4DE1E1", 0x66, true, 28f, "#B7C7E4"
            )
        }
    }
}

private const val INTERNAL_DRAG = "hubsync-internal-drag"

private enum class Mode { BAR, PEEK, OPEN, DROP }

private sealed class Row {
    class Single(val item: ShelfItem) : Row()
    class Group(val id: String, val members: List<ShelfItem>) : Row()
}

/** أيقونة سلة محذوفات مرسومة بالكود، غطاها بيتفتح مع نسبة السحب */
private class TrashView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    var progress: Float = 0f
        set(value) {
            field = value
            alpha = value.coerceIn(0f, 1f)
            invalidate()
        }

    init {
        paint.color = Color.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        val s = width / 24f
        val p = progress.coerceIn(0f, 1f)
        paint.strokeWidth = 2f * s

        canvas.save()
        val scale = 0.7f + 0.3f * p
        canvas.scale(scale, scale, width / 2f, height / 2f)

        val body = Path()
        body.moveTo(6f * s, 9f * s)
        body.lineTo(7f * s, 20f * s)
        body.quadTo(7.1f * s, 21f * s, 8.2f * s, 21f * s)
        body.lineTo(15.8f * s, 21f * s)
        body.quadTo(16.9f * s, 21f * s, 17f * s, 20f * s)
        body.lineTo(18f * s, 9f * s)
        canvas.drawPath(body, paint)
        canvas.drawLine(10f * s, 12f * s, 10f * s, 18f * s, paint)
        canvas.drawLine(14f * s, 12f * s, 14f * s, 18f * s, paint)

        canvas.save()
        canvas.rotate(-28f * p, 19f * s, 6f * s)
        canvas.drawLine(4f * s, 6f * s, 20f * s, 6f * s, paint)
        canvas.drawLine(9.5f * s, 6f * s, 10.3f * s, 3.6f * s, paint)
        canvas.drawLine(10.3f * s, 3.6f * s, 13.7f * s, 3.6f * s, paint)
        canvas.drawLine(13.7f * s, 3.6f * s, 14.5f * s, 6f * s, paint)
        canvas.restore()

        canvas.restore()
    }
}

/** حاوية بتتحرك فيها الواجهة الأمامية (الكارت) مع السحب الأفقي، والخلفية بتظهر تدريجياً */
private class SwipeLayout(ctx: Context) : FrameLayout(ctx) {
    var swipeEnabled: Boolean = true
    var thresholdFraction: Float = 0.4f
    var onProgress: ((Float, Int) -> Unit)? = null
    var onDismiss: (() -> Unit)? = null

    private val slop: Int = ViewConfiguration.get(ctx).scaledTouchSlop
    private val density: Float = ctx.resources.displayMetrics.density
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var tracker: VelocityTracker? = null

    private fun front(): View? = if (childCount > 0) getChildAt(childCount - 1) else null

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!swipeEnabled) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                dragging = false
                tracker?.recycle()
                tracker = VelocityTracker.obtain()
                tracker?.addMovement(ev)
            }
            MotionEvent.ACTION_MOVE -> {
                tracker?.addMovement(ev)
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (!dragging && abs(dx) > slop * 1.2f && abs(dx) > abs(dy) * 1.2f) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) {
                    tracker?.recycle()
                    tracker = null
                }
            }
        }
        return dragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!dragging) return super.onTouchEvent(event)
        tracker?.addMovement(event)
        val f = front() ?: return true
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                f.translationX = dx
                val p = (abs(dx) / (width * thresholdFraction).coerceAtLeast(1f)).coerceIn(0f, 1f)
                onProgress?.invoke(p, if (dx >= 0) 1 else -1)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tracker?.computeCurrentVelocity(1000)
                val vx = tracker?.xVelocity ?: 0f
                tracker?.recycle()
                tracker = null
                dragging = false
                val dx = f.translationX
                val fast = abs(vx) > 900f * density && abs(dx) > 40f * density && ((vx > 0) == (dx > 0))
                val past = abs(dx) > width * thresholdFraction || fast
                if (event.actionMasked == MotionEvent.ACTION_UP && past) {
                    val dir = if (dx >= 0) 1f else -1f
                    f.animate()
                        .translationX(dir * width)
                        .alpha(0f)
                        .setDuration(160)
                        .withEndAction { onDismiss?.invoke() }
                        .start()
                } else {
                    f.animate().translationX(0f).setDuration(180).start()
                    onProgress?.invoke(0f, 1)
                }
            }
        }
        return true
    }
}

/** ScrollView بارتفاع أقصى (للقايمة الطويلة) */
private class MaxHeightScroll(ctx: Context, private val maxPx: Int) : ScrollView(ctx) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = MeasureSpec.makeMeasureSpec(maxPx, MeasureSpec.AT_MOST)
        super.onMeasure(widthMeasureSpec, h)
    }
}

@SuppressLint("ClickableViewAccessibility")
private data class ShelfMenuEntry(
    val label: String,
    val action: (() -> Unit)? = null,
    val color: Int? = null,
    val section: Boolean = false,
    val iconRes: Int? = null
)

class ShelfController(
    private val ctx: Context,
    private val onInsert: (String) -> Boolean
) {
    private val wm: WindowManager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val dp: Float = ctx.resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())

    private val items: ArrayList<ShelfItem> = ArrayList()
    private val shownItems: ArrayList<ShelfItem> = ArrayList()
    private val otpLabels: ArrayList<Pair<ShelfItem, TextView>> = ArrayList()
    private val detectCache: HashMap<String, Detection> = HashMap()
    private val selected: HashSet<String> = HashSet()
    private val expandedGroups: HashSet<String> = HashSet()
    private val collapsedGroups: HashSet<String> = HashSet()
    private var selectMode: Boolean = false
    private var categoryFilter: String = "all"
    private var manualInfo: HistoryRepository.ManualGroup? = null

    init {
        ShelfSettings.init(ctx)
        categoryFilter = ctx.getSharedPreferences("hubsync_style", Context.MODE_PRIVATE)
            .getString("shelf_category_filter", "all")
            ?.takeIf { it in CATEGORY_FILTERS }
            ?: "all"
    }

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)

    private var mode: Mode = Mode.BAR
    private var added: Boolean = false
    private var userHidden: Boolean = false
    private var dropActive: Boolean = false
    private var undoShown: Boolean = false
    private var locked: Boolean = false

    private var posX: Int = 0
    private var posY: Int = 0
    private var snapL: Boolean = false
    private var snapR: Boolean = true
    private var snapT: Boolean = false
    private var snapB: Boolean = false

    private var ignoreOutsideUntil: Long = 0L
    private var tracker: VelocityTracker? = null
    private var snapAnim: ValueAnimator? = null

    private var dragSource: ShelfItem? = null
    private var latestPersonalNote: PersonalNote? = null

    var onShownChanged: ((Boolean) -> Unit)? = null
    var appNameProvider: (() -> String)? = null
    var pkgProvider: (() -> String?)? = null
    var onOpenedByUser: (() -> Unit)? = null
    val isShown: Boolean get() = added && !userHidden

    private val headerPx: Int = (54 * dp).toInt()
    private val categoryBarPx: Int = (48 * dp).toInt()
    private val selectBarPx: Int = (46 * dp).toInt()

    private companion object {
        val CATEGORY_FILTERS = setOf("all", "text", "links", "codes", "images", "pinned")
    }

    private val list: LinearLayout = LinearLayout(ctx)
    private val scroll: ScrollView = ScrollView(ctx)
    private val root: FrameLayout = FrameLayout(ctx)
    private val topBar: LinearLayout = LinearLayout(ctx)
    private val titleTv: TextView = TextView(ctx)
    private val countTv: TextView = TextView(ctx)
    private val menuBtn: TextView = TextView(ctx)
    private val groupsBtn: TextView = TextView(ctx)
    private val notesBtn: TextView = TextView(ctx)
    private val settingsBtn: TextView = TextView(ctx)
    private val closeBtn: TextView = TextView(ctx)
    private val closedTile: LinearLayout = LinearLayout(ctx)
    private val closedIcon: ImageView = ImageView(ctx)
    private val closedCountTv: TextView = TextView(ctx)
    private val closedHintTv: TextView = TextView(ctx)
    private val grip: View = View(ctx)
    private val categoryBar: HorizontalScrollView = HorizontalScrollView(ctx)
    private val categoryRow: LinearLayout = LinearLayout(ctx)
    private val selectBar: LinearLayout = LinearLayout(ctx)
    private val selectCountTv: TextView = TextView(ctx)
    private val selectScroll: HorizontalScrollView = HorizontalScrollView(ctx)
    private val selectRow: LinearLayout = LinearLayout(ctx)
    private val undoBar: LinearLayout = LinearLayout(ctx)
    private val undoTv: TextView = TextView(ctx)
    private val dropTv: TextView = TextView(ctx)
    private var customMenu: View? = null
    private var menuOwnsWindowFocus: Boolean = false
    private var diagLayer: View? = null

    private val lp: WindowManager.LayoutParams = WindowManager.LayoutParams(
        (ShelfStyle.closedWidthDp * dp).toInt(),
        (ShelfStyle.closedHeightDp * dp).toInt(),
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
        PixelFormat.TRANSLUCENT
    )

    private val collapseRunnable: Runnable = Runnable {
        if (mode == Mode.OPEN || mode == Mode.PEEK) setMode(Mode.BAR)
    }

    private val driftRunnable: Runnable = Runnable { driftToEdge() }

    private val hideUndoRunnable: Runnable = Runnable { hideUndoBar() }

    private val ticker: Runnable = object : Runnable {
        override fun run() {
            val now = System.currentTimeMillis()
            var alive = false
            val expired = ArrayList<ShelfItem>()
            if (ShelfBehavior.otpAutoDelete) {
                for (item in shownItems) {
                    if (item.imagePath == null && !item.isPinned && detectOf(item.text).kind == ItemKind.OTP) {
                        if (now - item.timestamp >= ShelfStyle.otpTtlMs) expired.add(item) else alive = true
                    }
                }
            }
            for (item in expired) HistoryRepository.remove(item)
            for ((item, tv) in otpLabels) {
                val left = ((ShelfStyle.otpTtlMs - (now - item.timestamp)) / 1000).coerceAtLeast(0)
                tv.text = otpText(left)
            }
            if (alive) handler.postDelayed(this, 1000)
        }
    }

    private fun px(v: Int): Int = (v * dp).toInt()
    private fun px(v: Float): Int = (v * dp).toInt()
    private fun sz(v: Float): Float = v * ShelfStyle.textScale
    private fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()
    private fun otpText(left: Long): String = tr("ينتهي بعد ${left}ث", "expires in ${left}s")
    private fun fmtTime(ts: Long): String =
        SimpleDateFormat("hh:mm a", Locale(if (Lang.isAr()) "ar" else "en")).format(Date(ts))

    init {
        ShelfBehavior.init(ctx)
        ShelfSettings.init(ctx)
        PrivacyPolicy.init(ctx)
        HistoryRepository.init(ctx)
        PersonalNotesRepository.init(ctx)
        scope.launch { runCatching { PersonalNotesRepository.load() } }
        PersonalNotesRepository.notes
            .onEach { notes ->
                latestPersonalNote = notes.firstOrNull()
                if (mode == Mode.OPEN) render()
            }
            .launchIn(scope)

        val sp = ShelfBehavior.loadPosition()
        if (sp != null) {
            posX = sp.x
            posY = sp.y
            snapL = sp.snapL
            snapR = sp.snapR
            snapT = sp.snapT
            snapB = sp.snapB
        } else {
            posY = px(120)
            snapR = true
        }

        applyDirection()

        // قص المحتوى على زوايا الرف (من غير ركن مربّع)
        root.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (view.width <= 0 || view.height <= 0) {
                    outline.setEmpty()
                    return
                }
                val path = Path()
                path.addRoundRect(
                    RectF(0f, 0f, view.width.toFloat(), view.height.toFloat()),
                    cornerRadii(),
                    Path.Direction.CW
                )
                outline.setConvexPath(path)
            }
        }
        root.clipToOutline = true

        // آخر 200dp من الرف ما يتعارضوش مع إيماءات النظام (الرجوع والهوم)
        root.addOnLayoutChangeListener { v, l, t, r, b, _, _, _, _ ->
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    val h = b - t
                    val w = r - l
                    v.systemGestureExclusionRects = listOf(Rect(0, maxOf(0, h - px(200)), w, h))
                } catch (e: Exception) {
                }
            }
        }

        val pad = px(10)
        list.orientation = LinearLayout.VERTICAL
        list.setPadding(pad, pad, pad, px(64))

        scroll.addView(list)
        scroll.isVerticalScrollBarEnabled = false
        scroll.overScrollMode = View.OVER_SCROLL_NEVER
        scroll.setOnTouchListener { _, _ ->
            resetAutoClose()
            false
        }

        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        topBar.gravity = Gravity.CENTER_VERTICAL
        topBar.setPaddingRelative(px(14), px(6), px(6), 0)

        val titleBox = LinearLayout(ctx)
        titleBox.orientation = LinearLayout.VERTICAL
        titleBox.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        titleTv.text = "HubSync"
        titleTv.textSize = 16f
        countTv.textSize = 11f
        titleBox.addView(titleTv)
        titleBox.addView(countTv)

        groupsBtn.text = "▤"
        groupsBtn.textSize = 19f
        groupsBtn.gravity = Gravity.CENTER
        groupsBtn.setPadding(px(8), px(6), px(8), px(6))
        groupsBtn.contentDescription = tr("المجموعات", "Groups")
        groupsBtn.setOnClickListener { showGroupsMenu() }

        notesBtn.text = "✎"
        notesBtn.textSize = 19f
        notesBtn.gravity = Gravity.CENTER
        notesBtn.setPadding(px(8), px(6), px(8), px(6))
        notesBtn.contentDescription = tr("ملاحظاتي", "My Notes")
        notesBtn.setOnClickListener { openScreen(NotesActivity::class.java) }

        settingsBtn.text = "⚙"
        settingsBtn.textSize = 18f
        settingsBtn.gravity = Gravity.CENTER
        settingsBtn.setPadding(px(8), px(6), px(8), px(6))
        settingsBtn.contentDescription = tr("الإعدادات", "Settings")
        settingsBtn.setOnClickListener { openScreen(SettingsActivity::class.java) }

        closeBtn.text = "×"
        closeBtn.textSize = 23f
        closeBtn.gravity = Gravity.CENTER
        closeBtn.setPadding(px(8), px(6), px(8), px(6))
        closeBtn.contentDescription = tr("إغلاق الرف", "Close shelf")
        closeBtn.setOnClickListener { setMode(Mode.BAR) }

        menuBtn.text = "⋮"
        menuBtn.textSize = 22f
        menuBtn.gravity = Gravity.CENTER
        menuBtn.setPadding(px(12), px(6), px(12), px(6))
        menuBtn.setOnClickListener {
            if (customMenu != null) hideCustomMenu() else showCustomMenu()
        }
        topBar.addView(titleBox)
        // Keep the approved header sequence together; overflow remains a separate final control.
        topBar.addView(groupsBtn)
        topBar.addView(notesBtn)
        topBar.addView(settingsBtn)
        topBar.addView(closeBtn)
        topBar.addView(menuBtn)

        closedTile.orientation = LinearLayout.VERTICAL
        closedTile.gravity = Gravity.CENTER
        closedTile.setPadding(px(2), px(4), px(2), px(4))
        closedTile.isClickable = false
        closedTile.isFocusable = false
        val shelfIconId = ctx.resources.getIdentifier("ic_tile_shelf", "drawable", ctx.packageName)
        if (shelfIconId != 0) closedIcon.setImageResource(shelfIconId)
        closedIcon.scaleType = ImageView.ScaleType.FIT_CENTER
        closedIcon.layoutParams = LinearLayout.LayoutParams(px(20), px(20))
        closedTile.addView(closedIcon)
        closedCountTv.textSize = 10.5f
        closedCountTv.typeface = ShelfStyle.tf(Typeface.BOLD)
        closedCountTv.gravity = Gravity.CENTER
        closedCountTv.maxLines = 1
        closedCountTv.ellipsize = TextUtils.TruncateAt.END
        closedCountTv.includeFontPadding = false
        closedCountTv.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        closedTile.addView(closedCountTv)
        closedHintTv.text = tr("اسحب أو افتح", "Drag or view")
        closedHintTv.textSize = 8f
        closedHintTv.gravity = Gravity.CENTER
        closedHintTv.maxLines = 1
        closedTile.addView(closedHintTv)

        val gripBg = GradientDrawable()
        gripBg.cornerRadius = 3 * dp
        grip.background = gripBg

        categoryBar.isHorizontalScrollBarEnabled = false
        categoryBar.overScrollMode = View.OVER_SCROLL_NEVER
        categoryRow.orientation = LinearLayout.HORIZONTAL
        categoryRow.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        categoryRow.gravity = Gravity.CENTER_VERTICAL
        categoryRow.setPadding(px(10), px(2), px(10), px(2))
        categoryBar.addView(categoryRow)

        selectBar.orientation = LinearLayout.HORIZONTAL
        selectBar.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        selectBar.gravity = Gravity.CENTER_VERTICAL
        selectBar.setPaddingRelative(px(12), px(4), px(8), px(4))
        selectCountTv.textSize = 13f
        selectCountTv.setPaddingRelative(0, 0, px(8), 0)
        selectScroll.isHorizontalScrollBarEnabled = false
        selectRow.orientation = LinearLayout.HORIZONTAL
        selectRow.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

        undoBar.orientation = LinearLayout.HORIZONTAL
        undoBar.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        undoBar.gravity = Gravity.CENTER_VERTICAL
        undoBar.setPaddingRelative(px(14), px(8), px(8), px(8))
        undoBar.visibility = View.GONE

        dropTv.gravity = Gravity.CENTER
        dropTv.textSize = 15f
        dropTv.compoundDrawablePadding = px(10)

        // The old vertical grip looked like an accidental divider in the collapsed shelf.
        // Drag/touch handling remains on the shelf root, so the visual handle is unnecessary.
        grip.visibility = View.GONE
        root.addView(topBar, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, headerPx))
        val cbp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, categoryBarPx)
        cbp.topMargin = headerPx
        root.addView(categoryBar, cbp)
        val sbp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, selectBarPx)
        sbp.topMargin = headerPx
        root.addView(selectBar, sbp)
        root.addView(
            scroll,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        root.addView(
            dropTv,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        root.addView(
            closedTile,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        val ubp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        )
        ubp.setMargins(px(10), 0, px(10), px(10))
        root.addView(undoBar, ubp)

        // الإفلات على مساحة فاضية جوه الرف (للسحب الداخلي) بيطلّع الكارت من مجموعته
        list.setOnDragListener { _, e ->
            when (e.action) {
                DragEvent.ACTION_DRAG_STARTED ->
                    e.localState == INTERNAL_DRAG && dragSource != null && ShelfBehavior.dragToGroup
                DragEvent.ACTION_DROP -> {
                    val s = dragSource
                    if (s != null && s.groupId != null) {
                        HistoryRepository.removeFromGroup(listOf(s))
                        toast(tr("اتشال من المجموعة", "Removed from group"))
                    }
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    dragSource = null
                    resetAutoClose()
                    true
                }
                else -> true
            }
        }

        HistoryRepository.items
            .onEach { all ->
                items.clear()
                items.addAll(all)
                render()
            }
            .launchIn(scope)

        HistoryRepository.manualGroup
            .onEach { m ->
                manualInfo = m
                render()
            }
            .launchIn(scope)

        HistoryRepository.undo
            .onEach { info -> if (info == null) hideUndoBar() else showUndo(info.count) }
            .launchIn(scope)

        ShelfSettings.changes
            .onEach { onStyleChanged() }
            .launchIn(scope)

        root.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            private var dragging = false
            private var longPressed = false
            private val longPress = Runnable {
                longPressed = true
                animateDisappear()
            }

            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                if (event == null) return false
                if (userHidden || locked) return false

                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    if (SystemClock.uptimeMillis() < ignoreOutsideUntil) return true
                    if (dragSource != null) return true
                    if (customMenu != null || diagLayer != null) {
                        hideCustomMenu()
                        hideDiag()
                    } else if (mode == Mode.OPEN || mode == Mode.PEEK) {
                        if (!selectMode) setMode(Mode.BAR)
                    }
                    return true
                }

                // A tap on the open shelf surface outside the menu dismisses it.
                // Menu rows receive their own touch events and remain interactive.
                val openMenu = customMenu
                if (openMenu != null) {
                    if (event.action == MotionEvent.ACTION_DOWN) {
                        val menuBounds = Rect()
                        openMenu.getHitRect(menuBounds)
                        if (ShelfMenuDismissPolicy.shouldDismissMenu(
                                menuVisible = true,
                                touchInsideMenu = menuBounds.contains(event.x.toInt(), event.y.toInt())
                            )
                        ) {
                            hideCustomMenu()
                        }
                    }
                    return true
                }
                if (diagLayer != null) return false
                if (mode == Mode.DROP) return true

                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        snapAnim?.cancel()
                        handler.removeCallbacks(driftRunnable)
                        startX = lp.x
                        startY = lp.y
                        touchX = event.rawX
                        touchY = event.rawY
                        dragging = false
                        longPressed = false

                        tracker?.recycle()
                        tracker = VelocityTracker.obtain()
                        track(event)

                        resetAutoClose()
                        if (mode != Mode.PEEK) handler.postDelayed(longPress, 600)
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        track(event)
                        val dx = (event.rawX - touchX).toInt()
                        val dy = (event.rawY - touchY).toInt()

                        if (abs(dx) > 15 || abs(dy) > 15) {
                            if (!dragging) {
                                dragging = true
                                handler.removeCallbacks(longPress)
                                snapL = false
                                snapR = false
                                snapT = false
                                snapB = false
                                updateBackground()
                            }
                            lp.x = (startX + dx).coerceIn(0, maxOf(0, screenW() - lp.width))
                            lp.y = (startY + dy).coerceIn(0, maxOf(0, screenH() - lp.height))
                            flushLayout()
                            resetAutoClose()
                        }
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        handler.removeCallbacks(longPress)
                        track(event)

                        if (longPressed) {
                            releaseTracker()
                            return true
                        }

                        if (dragging) {
                            var thrown = false
                            if (ShelfStyle.throwEnabled) {
                                val t = tracker
                                if (t != null) {
                                    t.computeCurrentVelocity(1000)
                                    val vx = t.xVelocity
                                    val vy = t.yVelocity
                                    if (hypot(vx, vy) > ShelfStyle.throwMinSpeedDp * dp) {
                                        thrown = true
                                        releaseTracker()
                                        finishDrag(false)
                                        throwAway(vx, vy)
                                    }
                                }
                            }
                            if (!thrown) {
                                releaseTracker()
                                finishDrag(true)
                            }
                        } else {
                            releaseTracker()
                            if (mode == Mode.BAR) {
                                DiagLog.d("shelf", "handle tapped -> open + manual capture")
                                setMode(Mode.OPEN)
                                onOpenedByUser?.invoke()
                            } else if (mode == Mode.PEEK) {
                                setMode(Mode.OPEN)
                            }
                        }
                        return true
                    }

                    MotionEvent.ACTION_CANCEL -> {
                        handler.removeCallbacks(longPress)
                        releaseTracker()
                        return true
                    }
                }
                return false
            }
        })

        root.setOnDragListener { _, e -> handleDrag(e) }

        applyTexts()
        buildSelectBar()
        buildUndoBar()
        updateColors()
        updateTitle()
        applyVisual()
        applyGeometry()
        updateBackground()
    }

    // ---------- اللغة والإعدادات ----------

    private fun applyDirection() {
        root.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    }

    private fun applyTexts() {
        dropTv.text = tr("اسحب هنا", "Drag here")
        val dragIconId = ctx.resources.getIdentifier("ic_drag_here", "drawable", ctx.packageName)
        val dragIcon = if (dragIconId != 0) ctx.getDrawable(dragIconId)?.mutate()?.apply { setTint(ShelfStyle.accent) } else null
        dropTv.setCompoundDrawablesWithIntrinsicBounds(null, dragIcon, null, null)
        dragIcon?.setTint(panelForeground(ShelfStyle.accent, 3.0))
    }

    private fun updateColors() {
        countTv.setTextColor(panelForeground(ShelfStyle.subTextColor))
        countTv.typeface = ShelfStyle.tf(Typeface.NORMAL)
        menuBtn.setTextColor(panelForeground(ShelfStyle.accent))
        groupsBtn.setTextColor(panelForeground(ShelfStyle.accent))
        notesBtn.setTextColor(panelForeground(ShelfStyle.accent))
        settingsBtn.setTextColor(panelForeground(ShelfStyle.accent))
        closeBtn.setTextColor(panelForeground(ShelfStyle.accent))
        closedIcon.setColorFilter(panelForeground(ShelfStyle.accent, 3.0))
        closedCountTv.setTextColor(panelForeground(ShelfStyle.textColor))
        closedHintTv.setTextColor(panelForeground(ShelfStyle.subTextColor))
        selectCountTv.setTextColor(panelForeground(ShelfStyle.accent))
        selectCountTv.typeface = ShelfStyle.tf(Typeface.BOLD)
        undoTv.setTextColor(menuForeground(ShelfStyle.textColor))
        undoTv.typeface = ShelfStyle.tf(Typeface.NORMAL)
        dropTv.setTextColor(panelForeground(ShelfStyle.accent))
        dropTv.typeface = ShelfStyle.tf(Typeface.BOLD)
        titleTv.typeface = ShelfStyle.tf(Typeface.BOLD)
        val ubg = GradientDrawable()
        ubg.cornerRadius = 14 * dp
        ubg.setColor(ShelfStyle.menuColor)
        ubg.setStroke(px(1), ShelfStyle.panelStroke)
        undoBar.background = ubg
    }

    private fun onStyleChanged() {
        hideCustomMenu()
        hideDiag()
        applyDirection()
        applyTexts()
        updateColors()
        buildSelectBar()
        buildUndoBar()
        updateTitle()
        applyGeometry()
        updateBackground()
        applyVisual()
        applyBlur()
        flushLayout()
        render()
        scheduleDrift()
    }

    private fun buildSelectBar() {
        selectBar.removeAllViews()
        selectRow.removeAllViews()
        selectScroll.removeAllViews()
        selectBar.addView(selectCountTv)
        selectRow.addView(pill(tr("الكل", "All"), ShelfStyle.accent, false, true) { selectAll() })
        selectRow.addView(pill(tr("تجميع", "Group"), ShelfStyle.accent, true, true) { doGroupSelected() })
        selectRow.addView(pill(tr("إضافة لمجموعة", "Add to group"), ShelfStyle.accent, false, true) { showExistingGroupsForSelection() })
        selectRow.addView(pill(tr("إخراج", "Ungroup"), ShelfStyle.accent, false, true) { doUngroupSelected() })
        selectRow.addView(pill(tr("حذف", "Delete"), ShelfStyle.deleteColorStart, false, true) { doDeleteSelected() })
        selectRow.addView(pill(tr("إلغاء", "Cancel"), ShelfStyle.subTextColor, false, true) { exitSelect(true) })
        selectScroll.addView(selectRow)
        selectBar.addView(selectScroll, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
    }

    private fun buildUndoBar() {
        undoBar.removeAllViews()
        undoTv.textSize = 13f
        undoTv.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        undoBar.addView(undoTv)
        undoBar.addView(pill(tr("تراجع", "Undo"), ShelfStyle.accent, true) {
            HistoryRepository.undo()
            hideUndoBar()
        })
    }

    private fun showUndo(count: Int) {
        undoTv.text = tr("اتمسح $count عنصر", "$count item(s) removed")
        undoShown = true
        undoBar.visibility = if (mode == Mode.OPEN) View.VISIBLE else View.GONE
        handler.removeCallbacks(hideUndoRunnable)
        handler.postDelayed(hideUndoRunnable, 6000)
    }

    private fun hideUndoBar() {
        undoShown = false
        handler.removeCallbacks(hideUndoRunnable)
        undoBar.visibility = View.GONE
    }

    // ---------- الشاشة والهندسة ----------

    private fun screenW(): Int = ctx.resources.displayMetrics.widthPixels
    private fun screenH(): Int = ctx.resources.displayMetrics.heightPixels

    private fun cornerRadii(): FloatArray {
        val r = ShelfStyle.cornerDp * dp
        val tl = if (snapL || snapT) 0f else r
        val tr = if (snapR || snapT) 0f else r
        val br = if (snapR || snapB) 0f else r
        val bl = if (snapL || snapB) 0f else r
        return floatArrayOf(tl, tl, tr, tr, br, br, bl, bl)
    }

    private fun sizeFor(m: Mode): IntArray {
        val sh = screenH()
        return when (m) {
            Mode.BAR -> ShelfClosedGeometryPolicy.size(
                hidden = userHidden,
                freePosition = !snapL && !snapR,
                squareEnabled = ShelfStyle.freeClosedSquareEnabled,
                squareDp = ShelfStyle.freeClosedSquareDp,
                edgeWidthDp = ShelfStyle.closedWidthDp,
                edgeHeightDp = ShelfStyle.closedHeightDp
            ).let { intArrayOf(px(it.first), px(it.second)) }
            Mode.PEEK -> intArrayOf(
                px(ShelfStyle.expandedWidthDp),
                px(ShelfStyle.peekHeightDp).coerceAtMost((sh * 0.5f).toInt())
            )
            Mode.OPEN -> intArrayOf(
                px(ShelfStyle.expandedWidthDp),
                px(ShelfStyle.expandedHeightDp).coerceAtMost((sh * 0.9f).toInt())
            )
            Mode.DROP -> if (ShelfStyle.dropZoneSquareEnabled) {
                val side = px(ShelfStyle.dropZoneSquareDp)
                intArrayOf(side, side)
            } else intArrayOf(px(ShelfStyle.dropZoneWidthDp), px(ShelfStyle.dropZoneHeightDp))
        }
    }

    private fun anchorX(w: Int, rawX: Int): Int {
        val sw = screenW()
        return when {
            snapL -> 0
            snapR -> sw - w
            else -> rawX.coerceIn(0, maxOf(0, sw - w))
        }
    }

    private fun anchorY(h: Int, rawY: Int): Int {
        val sh = screenH()
        return when {
            snapT -> 0
            snapB -> sh - h
            else -> rawY.coerceIn(0, maxOf(0, sh - h))
        }
    }

    private fun applyGeometry() {
        val s = sizeFor(mode)
        lp.width = s[0]
        lp.height = s[1]
        lp.x = anchorX(s[0], posX)
        lp.y = anchorY(s[1], posY)
        lp.gravity = Gravity.TOP or Gravity.LEFT
    }

    private fun flushLayout() {
        if (!added) return
        try {
            wm.updateViewLayout(root, lp)
        } catch (e: Exception) {
        }
    }

    private fun finishDrag(animate: Boolean) {
        val sw = screenW()
        val sh = screenH()
        val th = px(ShelfStyle.snapThresholdDp)
        val x = lp.x
        val y = lp.y
        val w = lp.width
        val h = lp.height

        snapL = x <= th
        snapR = !snapL && x + w >= sw - th
        snapT = y <= th
        snapB = !snapT && y + h >= sh - th
        val targetSize = sizeFor(mode)
        val centerX = x + w / 2
        val centerY = y + h / 2
        lp.width = targetSize[0]
        lp.height = targetSize[1]
        posX = (centerX - lp.width / 2).coerceIn(0, maxOf(0, sw - lp.width))
        posY = (centerY - lp.height / 2).coerceIn(0, maxOf(0, sh - lp.height))

        applyVisual()
        updateBackground()
        val tx = anchorX(lp.width, posX)
        val ty = anchorY(lp.height, posY)
        if (animate) {
            animateTo(tx, ty)
        } else {
            lp.x = tx
            lp.y = ty
            flushLayout()
        }
        ShelfBehavior.savePosition(posX, posY, snapL, snapR, snapT, snapB)
        scheduleDrift()
    }

    private fun animateTo(tx: Int, ty: Int) {
        snapAnim?.cancel()
        val sx = lp.x
        val sy = lp.y
        if (sx == tx && sy == ty) return
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 160
        a.addUpdateListener { v ->
            val t = v.animatedValue as Float
            lp.x = (sx + (tx - sx) * t).toInt()
            lp.y = (sy + (ty - sy) * t).toInt()
            flushLayout()
        }
        snapAnim = a
        a.start()
    }

    private fun scheduleDrift() {
        handler.removeCallbacks(driftRunnable)
        if (!ShelfBehavior.idleDrift || mode != Mode.BAR || userHidden || !added) return
        if (snapL || snapR || snapT || snapB) return
        handler.postDelayed(driftRunnable, ShelfBehavior.idleDriftSec * 1000L)
    }

    private fun driftToEdge() {
        if (mode != Mode.BAR || userHidden || !added) return
        val dl = lp.x
        val dr = screenW() - (lp.x + lp.width)
        snapL = dl <= dr
        snapR = !snapL
        snapT = false
        snapB = false
        posX = lp.x
        posY = lp.y
        updateBackground()
        animateTo(anchorX(lp.width, lp.x), anchorY(lp.height, lp.y))
        ShelfBehavior.savePosition(posX, posY, snapL, snapR, snapT, snapB)
    }

    private fun updateBackground() {
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.RECTANGLE
        val open = mode == Mode.OPEN || mode == Mode.PEEK
        if (mode == Mode.OPEN && ShelfStyle.panelGradient) {
            bg.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM)
            bg.setColors(intArrayOf(ShelfStyle.panelTop, ShelfStyle.panelBottom))
        } else {
            val fill = when {
                mode == Mode.DROP -> withAlpha(ShelfStyle.accent, if (dropActive) 0x70 else 0x14)
                open -> ShelfStyle.panelColor
                else -> ShelfStyle.handleColor
            }
            bg.setColor(fill)
        }
        bg.cornerRadii = cornerRadii()
        val strokeColor = when {
            mode == Mode.DROP -> withAlpha(ShelfStyle.accent, if (dropActive) 0xFF else 0x30)
            open -> ShelfStyle.panelStroke
            else -> withAlpha(ShelfStyle.accent, 0x80)
        }
        bg.setStroke(if (mode == Mode.DROP && dropActive) px(2) else px(1), strokeColor)
        root.background = bg
        root.invalidateOutline()
    }

    private fun applyBlur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        try {
            if (mode == Mode.OPEN && ShelfStyle.blurEnabled && wm.isCrossWindowBlurEnabled) {
                lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                lp.blurBehindRadius = (ShelfStyle.blurRadiusDp * dp).toInt()
            } else {
                lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
                lp.blurBehindRadius = 0
            }
        } catch (e: Throwable) {
        }
    }

    private fun applyVisual() {
        val open = mode == Mode.OPEN
        topBar.visibility = if (open) View.VISIBLE else View.GONE
        categoryBar.visibility = if (open && !selectMode) View.VISIBLE else View.GONE
        selectBar.visibility = if (open && selectMode) View.VISIBLE else View.GONE
        scroll.visibility = if (open || mode == Mode.PEEK) View.VISIBLE else View.GONE
        grip.visibility = View.GONE
        closedTile.visibility = if (mode == Mode.BAR) View.VISIBLE else View.GONE
        closedHintTv.visibility = if (mode == Mode.BAR && ShelfStyle.freeClosedSquareEnabled && !snapL && !snapR) View.VISIBLE else View.GONE
        menuBtn.visibility = if (ShelfSettings.menuVisible()) View.VISIBLE else View.GONE
        groupsBtn.visibility = if (ShelfSettings.headerControlVisible("groups")) View.VISIBLE else View.GONE
        notesBtn.visibility = if (ShelfSettings.headerControlVisible("notes")) View.VISIBLE else View.GONE
        settingsBtn.visibility = View.VISIBLE
        closeBtn.visibility = if (ShelfSettings.headerControlVisible("close")) View.VISIBLE else View.GONE
        dropTv.visibility = if (mode == Mode.DROP && dropActive) View.VISIBLE else View.GONE
        undoBar.visibility = if (open && undoShown) View.VISIBLE else View.GONE

        val sp = scroll.layoutParams as FrameLayout.LayoutParams
        sp.topMargin = if (open) headerPx + (if (selectMode) selectBarPx else categoryBarPx) else 0
        scroll.layoutParams = sp

        // الشاشة متقفلة: الرف مخفي تماماً
        root.visibility = if (locked) View.GONE else View.VISIBLE
        root.alpha = when {
            userHidden && mode == Mode.BAR -> 0f
            mode == Mode.BAR -> ShelfStyle.idleOpacity.coerceIn(0.05f, 1f)
            else -> ShelfStyle.openOpacity.coerceIn(0.10f, 1f)
        }
        updateTitle()
    }

    private fun setMode(m: Mode) {
        handler.removeCallbacks(collapseRunnable)
        handler.removeCallbacks(driftRunnable)
        mode = m
        if (m != Mode.OPEN) {
            hideCustomMenu()
            hideDiag()
            expandedGroups.clear()
            if (selectMode) exitSelect(true)
        }
        if (m == Mode.OPEN || m == Mode.PEEK) {
            ignoreOutsideUntil = SystemClock.uptimeMillis() + 1200
        }
        applyVisual()
        applyGeometry()
        updateBackground()
        applyBlur()
        flushLayout()
        if (m == Mode.PEEK) scroll.scrollTo(0, 0)
        if (m == Mode.OPEN) render()
        resetAutoClose()
        if (m == Mode.BAR) scheduleDrift()
    }

    private fun resetAutoClose() {
        handler.removeCallbacks(collapseRunnable)
        if (selectMode || dragSource != null || diagLayer != null) return
        when (mode) {
            Mode.OPEN -> handler.postDelayed(collapseRunnable, ShelfStyle.autoCloseMs)
            Mode.PEEK -> handler.postDelayed(collapseRunnable, ShelfBehavior.peekMs.toLong())
            else -> {
            }
        }
    }

    private fun dbgToast(msg: String) {
        DiagLog.d("shelf", msg)
        if (ShelfStyle.debug) Toast.makeText(ctx, "HubSync: $msg", Toast.LENGTH_SHORT).show()
    }

    // ---------- الوضع الخاص ----------

    private fun updateClosedCount() {
        val fullCount = items.size.toString()
        val measuredWidth = closedCountTv.width.takeIf { it > 0 }
            ?: (px(ShelfStyle.closedWidthDp) - closedTile.paddingLeft - closedTile.paddingRight)
        val availableWidth = (measuredWidth - closedCountTv.paddingLeft - closedCountTv.paddingRight)
            .coerceAtLeast(0)
        closedCountTv.text = if (closedCountTv.paint.measureText(fullCount) <= availableWidth) {
            fullCount
        } else {
            "99+"
        }
        closedCountTv.contentDescription = tr(
            "العدد الحقيقي: $fullCount",
            "Actual count: $fullCount"
        )
    }

    private fun updateTitle() {
        val priv = PrivacyPolicy.isPrivateMode()
        titleTv.text = if (priv) tr("HubSync • وضع خاص", "HubSync • Private") else "HubSync"
        titleTv.setTextColor(panelForeground(if (priv) PRIVATE_COLOR else ShelfStyle.textColor))
        updateClosedCount()
        closedTile.contentDescription = tr("الرف، ${items.size} عنصر، اضغط للفتح", "Shelf, ${items.size} items, tap to open")
        (grip.background as? GradientDrawable)?.setColor(
            withAlpha(if (priv) PRIVATE_COLOR else ShelfStyle.accent, 0xCC)
        )
    }

    private fun privateLabel(): String =
        if (PrivacyPolicy.isPrivateMode()) tr("إيقاف الوضع الخاص", "Stop private mode")
        else tr("وضع خاص (30 دقيقة)", "Private mode (30 min)")

    private fun togglePrivate() {
        if (PrivacyPolicy.isPrivateMode()) {
            PrivacyPolicy.stopPrivate()
            toast(tr("الوضع الخاص اتقفل، الالتقاط رجع", "Private mode off, capture is back"))
        } else {
            PrivacyPolicy.startPrivate(30)
            Toast.makeText(
                ctx,
                tr("الوضع الخاص شغال 30 دقيقة: مش هلتقط أي نسخ", "Private mode for 30 min: nothing is captured"),
                Toast.LENGTH_LONG
            ).show()
        }
        updateTitle()
    }

    // ---------- Throw to close ----------

    private fun track(e: MotionEvent) {
        val t = tracker ?: return
        val c = MotionEvent.obtain(e)
        c.setLocation(e.rawX, e.rawY)
        t.addMovement(c)
        c.recycle()
    }

    private fun releaseTracker() {
        tracker?.recycle()
        tracker = null
    }

    private fun throwAway(vx: Float, vy: Float) {
        if (!added) return
        val horizontal = abs(vx) >= abs(vy)
        val dirX = if (horizontal) (if (vx > 0) 1f else -1f) else 0f
        val dirY = if (!horizontal) (if (vy > 0) 1f else -1f) else 0f
        val baseX = lp.x
        val baseY = lp.y
        val travelX = (screenW() + lp.width).toFloat()
        val travelY = (screenH() + lp.height).toFloat()

        handler.removeCallbacks(collapseRunnable)
        hideCustomMenu()

        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = 260
        anim.interpolator = AccelerateInterpolator(1.4f)
        anim.addUpdateListener { a ->
            if (!added) return@addUpdateListener
            val t = a.animatedValue as Float
            lp.x = (baseX + dirX * travelX * t).toInt()
            lp.y = (baseY + dirY * travelY * t).toInt()
            root.alpha = 1f - t
            flushLayout()
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                root.alpha = 1f
                if (ShelfStyle.throwAction == "collapse") {
                    setMode(Mode.BAR)
                } else {
                    hide()
                    dbgToast(tr("الرف اتخبى، دوس على الـ Tile لإظهاره", "Shelf hidden, tap the tile to show it"))
                }
            }
        })
        anim.start()
    }

    private fun animateDisappear() {
        val startY = lp.y
        val anim = ValueAnimator.ofFloat(1f, 0f)
        anim.duration = 400
        anim.addUpdateListener { animation ->
            if (!added) return@addUpdateListener
            val value = animation.animatedValue as Float
            root.alpha = value
            lp.y = startY + ((1f - value) * (40 * dp)).toInt()
            flushLayout()
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                root.alpha = 1f
                hide()
            }
        })
        anim.start()
    }

    // ---------- التقاط الحافظة بالتركيز ----------

    /** بترجّع كمان ختم وقت النسخ من النظام */
    fun captureClip(onResult: (ClipSnap) -> Unit) {
        if (!added) {
            onResult(ClipSnap(null, null, false, 0L))
            return
        }
        lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        try {
            wm.updateViewLayout(root, lp)
        } catch (e: Exception) {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            onResult(ClipSnap(null, null, false, 0L))
            return
        }
        attemptCapture(0, onResult)
    }

    // للتوافق مع الخدمة القديمة
    fun captureClipboard(onResult: (String?, Uri?, Boolean) -> Unit) {
        captureClip { s -> onResult(s.text, s.uri, s.skipped) }
    }

    // محاولات أكتر (لحد 6) وبتسجّل سبب الفشل في سجل التشخيص
    private fun attemptCapture(n: Int, onResult: (ClipSnap) -> Unit) {
        handler.postDelayed({
            var text: String? = null
            var uri: Uri? = null
            var skip = false
            var ts = 0L
            var why: String
            try {
                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip
                if (clip == null) {
                    why = "clip=null"
                } else if (clip.itemCount == 0) {
                    why = "items=0"
                } else {
                    val d = clip.description
                    why = "mime=" + (if (d != null && d.mimeTypeCount > 0) d.getMimeType(0) else "?")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && d != null) ts = d.timestamp
                    val sensitive = ShelfBehavior.ignoreSensitive &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                        d?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
                    val items = (0 until clip.itemCount).map { clip.getItemAt(it) }
                    val imageUri = items.firstNotNullOfOrNull { it.uri }
                    val combinedText = items.mapNotNull { item ->
                        try { item.coerceToText(ctx)?.toString()?.takeIf { it.isNotBlank() } }
                        catch (_: Exception) { null }
                    }.distinct().joinToString("\n").takeIf { it.isNotBlank() }
                    if (sensitive) {
                        skip = true
                    } else if (d != null && d.hasMimeType("image/*") && imageUri != null) {
                        uri = imageUri
                    } else if ((d == null || d.mimeTypeCount == 0 || (0 until d.mimeTypeCount).any { d.getMimeType(it).startsWith("text/") }) && combinedText != null) {
                        text = combinedText
                    } else {
                        skip = true
                    }
                }
            } catch (e: Exception) {
                why = "ex=" + e.javaClass.simpleName
            }
            val got = skip || uri != null || !text.isNullOrBlank()
            DiagLog.d("shelf", "capture try $n focus=${root.hasWindowFocus()} $why got=$got")
            if (!got && n < 5 && added) {
                attemptCapture(n + 1, onResult)
            } else {
                lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                flushLayout()
                onResult(ClipSnap(text, uri, skip, ts))
            }
        }, if (n == 0) 60L else 160L)
    }

    private fun detectOf(text: String): Detection {
        if (text.length > 1000) return Detection(ItemKind.TEXT, text)
        val cached = detectCache[text]
        if (cached != null) return cached
        if (detectCache.size > 500) detectCache.clear()
        val d = SmartDetector.detect(text)
        detectCache[text] = d
        return d
    }

    // ---------- السحب والإفلات من برّه ----------

    private fun isAcceptable(d: ClipDescription?): Boolean =
        d != null && (d.hasMimeType("text/*") || d.hasMimeType("image/*"))

    private fun handleDrag(e: DragEvent): Boolean {
        when (e.action) {
            DragEvent.ACTION_DRAG_STARTED -> {
                if (locked) return false
                if (e.localState == INTERNAL_DRAG) return false
                if (!isAcceptable(e.clipDescription)) {
                    dbgToast(tr("سحب مش نص ولا صورة", "Drag is not text or image"))
                    return false
                }
                if (userHidden && !ShelfStyle.dragWakesShelf) return false
                dropActive = false
                if (mode != Mode.OPEN) setMode(Mode.DROP)
                dbgToast(tr("بدأ سحب: منطقة الإفلات جاهزة", "Drag started: drop zone ready"))
                return true
            }

            DragEvent.ACTION_DRAG_ENTERED -> {
                dropActive = true
                applyVisual()
                updateBackground()
                return true
            }

            DragEvent.ACTION_DRAG_EXITED -> {
                dropActive = false
                applyVisual()
                updateBackground()
                return true
            }

            DragEvent.ACTION_DROP -> {
                dropActive = false
                val cd = e.clipData
                if (cd != null) {
                    val m = if (cd.description.mimeTypeCount > 0) cd.description.getMimeType(0) else "?"
                    dbgToast(tr("إفلات: $m", "Dropped: $m"))
                    for (i in 0 until cd.itemCount) handleDropped(cd.getItemAt(i), cd.description)
                } else {
                    dbgToast(tr("إفلات من غير بيانات", "Dropped without data"))
                }
                return true
            }

            DragEvent.ACTION_DRAG_ENDED -> {
                dropActive = false
                if (mode == Mode.DROP) setMode(Mode.BAR)
                return true
            }
        }
        return true
    }

    private fun handleDropped(item: ClipData.Item, desc: ClipDescription?) {
        // السحب والإفلات مسار إدخال مثل النسخ تمامًا؛ يجب أن يخضع لنفس سياسة الخصوصية.
        val sourcePkg = pkgProvider?.invoke()
        if (!PrivacyPolicy.allowsCapture(sourcePkg)) {
            Toast.makeText(
                ctx,
                tr("تم تجاهل المحتوى لأن مصدره مستثنى أو غير مسموح", "Dropped content ignored by privacy rules"),
                Toast.LENGTH_SHORT
            ).show()
            DiagLog.d("privacy", "external drag blocked; source=${sourcePkg ?: "unknown"}")
            return
        }

        val uri = item.uri
        val imageMime = desc?.hasMimeType("image/*") == true

        if (imageMime && uri == null) {
            Toast.makeText(
                ctx,
                tr("الصورة اتسحبت من غير رابط يتقري. استخدم المشاركة (Share)", "The image came without a readable link. Use Share"),
                Toast.LENGTH_LONG
            ).show()
            return
        }

        var isImage = false
        if (uri != null) {
            isImage = imageMime || try {
                ctx.contentResolver.getType(uri)?.startsWith("image/") == true
            } catch (e: Exception) {
                false
            }
        }

        if (isImage && uri != null) {
            val src = appNameProvider?.invoke() ?: tr("سحب", "Drag")
            val pkg = sourcePkg
            dbgToast("image: ${uri.authority ?: "?"}")
            Thread {
                val path = ImageStore.saveFromUri(ctx, uri)
                handler.post {
                    if (path != null) {
                        HistoryRepository.addImage(path, src, pkg)
                        notifyNew(tr("صورة مسحوبة", "dragged image"))
                    } else {
                        Toast.makeText(
                            ctx,
                            tr("التطبيق ده ما سمحش بقراءة الصورة", "That app did not allow reading the image") +
                                " (${ImageStore.lastError ?: "-"}). " + tr("استخدم المشاركة (Share)", "Use Share"),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }.start()
        } else {
            val t = item.coerceToText(ctx)?.toString()
            if (t != null) add(t, appNameProvider?.invoke() ?: tr("سحب", "Drag"), pkg = sourcePkg)
        }
    }

    // ---------- التحكم من برّه ----------

    // الشاشة اتقفلت: الرف يختفي تماماً لحد ما الجهاز يتفتح
    fun setLocked(v: Boolean) {
        if (locked == v) return
        locked = v
        if (v) {
            hideCustomMenu()
            hideDiag()
            setMode(Mode.BAR)
        }
        applyVisual()
        flushLayout()
    }

    fun show() {
        if (!added) {
            applyGeometry()
            wm.addView(root, lp)
            added = true
        }
        userHidden = false
        setMode(Mode.BAR)
        onShownChanged?.invoke(true)
    }

    fun hide() {
        if (!added) return
        userHidden = true
        setMode(Mode.BAR)
        onShownChanged?.invoke(false)
    }

    fun destroy() {
        onShownChanged = null
        onOpenedByUser = null
        handler.removeCallbacksAndMessages(null)
        snapAnim?.cancel()
        releaseTracker()
        scope.cancel()
        if (added) {
            try {
                wm.removeView(root)
            } catch (ignored: Exception) {
            }
            added = false
        }
        userHidden = false
    }

    fun pasteFromClipboard() {
        popOpen()
    }

    fun popOpen() {
        if (!added || locked) return
        if (userHidden) show()
        setMode(Mode.OPEN)
    }

    fun notifyNew(reason: String = "new") {
        if (!added || userHidden || selectMode || locked) return
        when (ShelfBehavior.openOnCopy) {
            ShelfBehavior.OPEN_FULL -> {
                dbgToast(tr("الرف اتفتح: $reason", "Shelf opened: $reason"))
                setMode(Mode.OPEN)
            }
            ShelfBehavior.OPEN_PULSE -> pulse()
            else -> {
                if (mode != Mode.OPEN) {
                    dbgToast(tr("معاينة: $reason", "Peek: $reason"))
                    setMode(Mode.PEEK)
                } else {
                    resetAutoClose()
                }
            }
        }
    }

    private fun pulse() {
        grip.animate().cancel()
        grip.animate().scaleX(3f).scaleY(1.25f).setDuration(240).withEndAction {
            grip.animate().scaleX(1f).scaleY(1f).setDuration(240).start()
        }.start()
    }

    fun add(
        text: String, source: String = tr("تطبيق", "App"), popUp: Boolean = true,
        pkg: String? = null, captureEligible: Boolean? = null
    ) {
        val t = text.trim()
        if (t.isEmpty()) return
        HistoryRepository.add(t, source, pkg ?: pkgProvider?.invoke(), captureEligible = captureEligible)
        if (popUp) notifyNew(tr("نسخ جديد من $source", "new copy from $source"))
    }

    fun setExpanded(on: Boolean) {
        setMode(if (on) Mode.OPEN else Mode.BAR)
    }

    // ---------- العرض ----------

    private fun rowTime(r: Row): Long = when (r) {
        is Row.Single -> r.item.timestamp
        is Row.Group -> r.members.maxOf { it.timestamp }
    }

    private fun rowPinned(r: Row): Boolean = when (r) {
        is Row.Single -> r.item.isPinned
        is Row.Group -> r.members.any { it.isPinned }
    }

    private fun rowAllPasted(r: Row): Boolean = when (r) {
        is Row.Single -> r.item.pastedAt > 0L
        is Row.Group -> r.members.all { it.pastedAt > 0L }
    }

    private fun membersOf(r: Row): List<ShelfItem> = when (r) {
        is Row.Single -> listOf(r.item)
        is Row.Group -> r.members
    }

    private fun buildRows(): List<Row> {
        val groups = LinkedHashMap<String, ArrayList<ShelfItem>>()
        val rows = ArrayList<Row>()
        for (i in filteredItems()) {
            val g = i.groupId
            if (g == null) {
                rows.add(Row.Single(i))
            } else {
                groups.getOrPut(g) { ArrayList() }.add(i)
            }
        }
        for ((id, members) in groups) {
            rows.add(Row.Group(id, members.sortedBy { it.timestamp }))
        }
        val sorted = rows.sortedWith(
            compareByDescending<Row> { rowPinned(it) }
                .thenBy { if (ShelfBehavior.sortUnpastedFirst && rowAllPasted(it)) 1 else 0 }
                .thenByDescending { rowTime(it) }
        )
        val out = ArrayList<Row>()
        var count = 0
        for (r in sorted) {
            out.add(r)
            count += membersOf(r).size
            if (count >= 80) break
        }
        return out
    }

    private fun filteredItems(): List<ShelfItem> = items.filter { item ->
        when (categoryFilter) {
            "text" -> item.imagePath == null
            "links" -> item.imagePath == null && detectOf(item.text).kind == ItemKind.LINK
            "codes" -> item.imagePath == null && detectOf(item.text).kind == ItemKind.OTP
            "images" -> item.imagePath != null
            "pinned" -> item.isPinned
            else -> true
        }
    }

    private fun categoryCount(filter: String): Int = items.count { item ->
        when (filter) {
            "text" -> item.imagePath == null
            "links" -> item.imagePath == null && detectOf(item.text).kind == ItemKind.LINK
            "codes" -> item.imagePath == null && detectOf(item.text).kind == ItemKind.OTP
            "images" -> item.imagePath != null
            "pinned" -> item.isPinned
            else -> true
        }
    }

    private fun buildCategoryBar() {
        categoryRow.removeAllViews()
        val entries = listOf(
            "all" to tr("الكل", "All"),
            "text" to tr("نصوص", "Text"),
            "links" to tr("روابط", "Links"),
            "codes" to tr("أكواد", "Codes"),
            "images" to tr("صور", "Images"),
            "pinned" to tr("مثبت", "Pinned")
        )
        for ((key, label) in entries) {
            val active = categoryFilter == key
            val count = categoryCount(key)
            val color = if (active) ShelfStyle.accent else ShelfStyle.subTextColor
            val chip = pill("$label $count", color, active, true) {
                if (categoryFilter != key) {
                    categoryFilter = key
                    ctx.getSharedPreferences("hubsync_style", Context.MODE_PRIVATE)
                        .edit().putString("shelf_category_filter", key).apply()
                    render()
                    scroll.scrollTo(0, 0)
                }
            }
            // Category filters need a comfortable touch target without changing their actions.
            chip.minWidth = px(56)
            chip.minHeight = px(40)
            chip.gravity = Gravity.CENTER
            chip.contentDescription = tr(
                "$label، $count عنصر${if (active) "، محدد" else ""}",
                "$label, $count items${if (active) ", selected" else ""}"
            )
            chip.isFocusable = true
            categoryRow.addView(chip)
        }
    }

    private fun buildQuickNoteCard(): View {
        val note = latestPersonalNote
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(12), px(9), px(10), px(9))
            layoutParams = cardLayoutParams(false)
            val bg = GradientDrawable().apply {
                cornerRadius = 14 * dp
                setColor(withAlpha(ShelfStyle.accent, 0x16))
                setStroke(px(1), withAlpha(ShelfStyle.accent, 0x66))
            }
            background = bg
            isClickable = true
            isFocusable = true
            contentDescription = tr("ملاحظة سريعة، اضغط لفتح ملاحظاتي", "Quick note, tap to open My Notes")
            setOnClickListener { openQuickNoteEditor() }
        }
        val textBox = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val title = TextView(ctx).apply {
            text = note?.title?.takeIf { it.isNotBlank() } ?: tr("ملاحظة سريعة", "Quick note")
            textSize = 12.5f
            typeface = ShelfStyle.tf(Typeface.BOLD)
            setTextColor(panelForeground(ShelfStyle.textColor, surfaces = panelSurfaces().map {
                Palette.composite(withAlpha(ShelfStyle.accent, 0x16), it)
            }))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val preview = TextView(ctx).apply {
            text = note?.body?.replace('\n', ' ')?.trim()?.takeIf { it.isNotBlank() }
                ?.let { if (it.length > 76) it.take(76) + "…" else it }
                ?: tr("اضغط هنا لكتابة ملاحظة", "Tap here to write a note")
            textSize = 10.5f
            setTextColor(panelForeground(ShelfStyle.subTextColor, surfaces = panelSurfaces().map {
                Palette.composite(withAlpha(ShelfStyle.accent, 0x16), it)
            }))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textBox.addView(title)
        textBox.addView(preview)
        card.addView(textBox)
        val pencil = TextView(ctx).apply {
            text = "✎"
            textSize = 19f
            setTextColor(panelForeground(ShelfStyle.accent, 3.0, panelSurfaces().map {
                Palette.composite(withAlpha(ShelfStyle.accent, 0x16), it)
            }))
            gravity = Gravity.CENTER
            minWidth = px(36)
            minHeight = px(36)
        }
        card.addView(pencil)
        return card
    }

    private fun render() {
        otpLabels.clear()
        shownItems.clear()
        list.removeAllViews()
        if (ShelfSettings.quickNoteVisible()) list.addView(buildQuickNoteCard())
        buildCategoryBar()
        val visibleCount = categoryCount(categoryFilter)
        countTv.text = if (items.isEmpty()) tr("فارغ", "Empty") else
            if (categoryFilter == "all") tr("${items.size} عنصر", "${items.size} items")
            else tr("$visibleCount من ${items.size}", "$visibleCount of ${items.size}")
        updateClosedCount()
        closedTile.contentDescription = tr("الرف، ${items.size} عنصر، اضغط للفتح", "Shelf, ${items.size} items, tap to open")
        selectCountTv.text = tr("المحدد: ${selected.size}", "Selected: ${selected.size}")

        val m = manualInfo
        if (m != null) list.addView(buildManualBanner(m))

        val rows = buildRows()
        if (rows.isEmpty()) {
            val empty = TextView(ctx)
            empty.text = tr("الرف فارغ\nانسخ أي نص أو اسحبه هنا", "The shelf is empty\nCopy any text or drag it here")
            empty.setTextColor(panelForeground(ShelfStyle.subTextColor))
            empty.typeface = ShelfStyle.tf(Typeface.NORMAL)
            empty.textSize = sz(13f)
            empty.gravity = Gravity.CENTER
            empty.setPadding(0, px(40), 0, 0)
            list.addView(empty)
        } else {
            var index = 0
            if (selectMode) {
                for (r in rows) {
                    for (mem in membersOf(r)) {
                        shownItems.add(mem)
                        list.addView(buildItem(mem, index, false))
                        index++
                    }
                }
            } else {
                for (r in rows) {
                    when (r) {
                        is Row.Single -> {
                            shownItems.add(r.item)
                            list.addView(buildItem(r.item, index, false))
                            index++
                        }
                        is Row.Group -> {
                            shownItems.addAll(r.members)
                            list.addView(buildGroup(r))
                        }
                    }
                }
            }
        }

        val brandFooter = TextView(ctx).apply {
            text = "BFB.AI · Built For Benefits, by AI"
            textSize = 11f
            typeface = ShelfStyle.tf(Typeface.NORMAL)
            setTextColor(panelForeground(ShelfStyle.subTextColor))
            gravity = Gravity.CENTER
            setPadding(0, px(10), 0, px(4))
        }
        list.addView(brandFooter)

        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    // ---------- التحديد والتجميع ----------

    private fun keyOf(item: ShelfItem): String =
        "${item.timestamp}|${item.imagePath ?: item.text.hashCode().toString()}"

    private fun sameItem(a: ShelfItem, b: ShelfItem): Boolean =
        a.timestamp == b.timestamp && a.text == b.text && a.imagePath == b.imagePath

    private fun toggleSelected(item: ShelfItem) {
        val k = keyOf(item)
        if (!selected.remove(k)) selected.add(k)
        DiagLog.d("shelf", "toggle select -> ${selected.size}")
        render()
    }

    private fun selectAll() {
        selected.clear()
        for (i in items) selected.add(keyOf(i))
        DiagLog.d("shelf", "select all -> ${selected.size}")
        render()
    }

    private fun selectedItems(): List<ShelfItem> = items.filter { selected.contains(keyOf(it)) }

    private fun enterSelect() {
        selectMode = true
        selected.clear()
        handler.removeCallbacks(collapseRunnable)
        DiagLog.d("shelf", "select mode on")
        applyVisual()
        flushLayout()
        render()
    }

    private fun exitSelect(rerender: Boolean) {
        if (!selectMode) return
        selectMode = false
        selected.clear()
        applyVisual()
        if (rerender) render()
        resetAutoClose()
    }

    private fun doGroupSelected() {
        val sel = selectedItems()
        DiagLog.d("shelf", "group pressed: keys=${selected.size} resolved=${sel.size}")
        if (sel.size < 2) {
            toast(tr("اختار عنصرين على الأقل", "Select at least two items"))
            return
        }
        val gid = HistoryRepository.createGroup(sel, null)
        toast(tr("اتجمّع ${sel.size} عناصر", "Grouped ${sel.size} items"))
        exitSelect(true)
        openNameDialog(GroupNameActivity.MODE_NAME_NEW, gid, null)
    }

    private fun showExistingGroupsForSelection() {
        val chosen = selectedItems()
        if (chosen.isEmpty()) {
            toast(tr("حدد عناصر أولاً", "Select items first"))
            return
        }
        val groups = HistoryRepository.items.value
            .filter { !it.groupId.isNullOrBlank() }
            .groupBy { it.groupId!! }
            .mapNotNull { (id, members) ->
                val name = members.mapNotNull { it.groupName?.takeIf { value -> value.isNotBlank() } }.firstOrNull()
                    ?: tr("مجموعة", "Group")
                Triple(id, name, members.size)
            }
            .sortedBy { it.second.lowercase() }
        if (groups.isEmpty()) {
            toast(tr("لا توجد مجموعات حالية. أنشئ مجموعة أولاً.", "No existing groups. Create a group first."))
            return
        }
        val entries = groups.map { (id, name, count) ->
            ShelfMenuEntry("$name · $count", {
                HistoryRepository.addToGroup(chosen, id, name)
                toast(tr("تمت إضافة ${chosen.size} عناصر إلى $name", "Added ${chosen.size} items to $name"))
                exitSelect(true)
            })
        }.toMutableList()
        entries.add(ShelfMenuEntry(tr("رجوع", "Back"), { enterSelect() }))
        showMenuPanel(tr("إضافة إلى مجموعة", "Add to group"), entries)
    }

    private fun doUngroupSelected() {
        val sel = selectedItems().filter { it.groupId != null }
        DiagLog.d("shelf", "ungroup pressed: ${sel.size}")
        if (sel.isEmpty()) {
            toast(tr("مفيش عناصر مجمّعة في اللي اخترته", "No grouped items in your selection"))
            return
        }
        HistoryRepository.removeFromGroup(sel)
        exitSelect(true)
    }

    private fun doDeleteSelected() {
        val sel = selectedItems().filter { !it.isPinned }
        DiagLog.d("shelf", "delete selected: ${sel.size}")
        HistoryRepository.removeMany(sel)
        exitSelect(true)
    }

    private fun openNameDialog(dialogMode: String, groupId: String?, current: String?) {
        setMode(Mode.BAR)
        val i = Intent(ctx, GroupNameActivity::class.java)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        i.putExtra(GroupNameActivity.EXTRA_MODE, dialogMode)
        i.putExtra(GroupNameActivity.EXTRA_GROUP, groupId)
        i.putExtra(GroupNameActivity.EXTRA_NAME, current)
        try {
            ctx.startActivity(i)
        } catch (e: Exception) {
            DiagLog.d("shelf", "name dialog failed: ${e.javaClass.simpleName} ${e.message}")
            toast(tr("تعذر فتح شاشة التسمية", "Could not open the naming screen"))
        }
    }

    private fun openScreen(cls: Class<*>) {
        setMode(Mode.BAR)
        val intent = Intent(ctx, cls)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(intent)
        } catch (e: Exception) {
            toast(tr("افتح التطبيق من الأيقونة", "Open the app from its icon"))
        }
    }

    private fun openQuickNoteEditor() {
        setMode(Mode.BAR)
        val intent = Intent(ctx, NotesActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(NotesActivity.EXTRA_CREATE_NOTE, true)
        try {
            ctx.startActivity(intent)
        } catch (e: Exception) {
            toast(tr("تعذر فتح الملاحظات", "Could not open My Notes"))
        }
    }

    // ---------- القايمة وسجل التشخيص ----------

    private fun showCustomMenu() {
        val actions = mapOf(
            "groups" to ShelfMenuEntry("▤  " + tr("المجموعات والتحديد المتعدد", "Group & multiselect"), { showGroupsMenu() }),
            "cleanup" to ShelfMenuEntry("⌫  " + tr("تنظيف العناصر والتراجع", "Cleanup and undo"), { showCleanupMenu() }),
            "history" to ShelfMenuEntry("⌕  " + tr("السجل والرف", "History & shelf"), { openScreen(HistoryActivity::class.java) }),
            "private" to ShelfMenuEntry("◷  " + privateLabel(), { togglePrivate() }, PRIVATE_COLOR),
            "pair" to ShelfMenuEntry("▦  " + tr("ربط جهاز عبر QR", "Pair device"), { openScreen(PairingActivity::class.java) })
        )
        val entries = ShelfSettings.menuOrder()
            .filter { ShelfSettings.menuActionVisible(it) }
            .mapNotNull { actions[it] }
            .ifEmpty { listOf(ShelfMenuEntry(tr("لا توجد عناصر ظاهرة. غيّر إعدادات القائمة.", "No visible actions. Change menu settings."))) }
        showMenuPanel(tr("HubSync · القائمة", "HubSync · Menu"), entries)
    }

    private fun showGroupsMenu() {
        val entries = ArrayList<ShelfMenuEntry>()
        if (manualInfo == null) {
            entries.add(ShelfMenuEntry(tr("بدء مجموعة جديدة…", "Start a new group…"), {
                openNameDialog(GroupNameActivity.MODE_START, null, null)
            }, MANUAL_COLOR))
        } else {
            entries.add(ShelfMenuEntry(tr("إنهاء المجموعة الحالية", "End current group"), {
                HistoryRepository.endManualGroup()
                manualInfo = null
                toast(tr("المجموعة اتقفلت", "Group closed"))
                render()
            }, MANUAL_COLOR))
        }
        entries.add(ShelfMenuEntry(tr("تحديد وتجميع عناصر", "Select & group items"), { enterSelect() }))
        entries.add(ShelfMenuEntry(tr("رجوع للقائمة", "Back to menu"), { showCustomMenu() }))
        showMenuPanel(tr("المجموعات", "Groups"), entries)
    }

    private fun showCleanupMenu() {
        val all = HistoryRepository.items.value
        val unpinned = all.count { !it.isPinned }
        val pasted = all.count { !it.isPinned && it.pastedAt > 0L }
        val images = all.count { !it.isPinned && it.imagePath != null }
        val undoCount = HistoryRepository.undo.value?.count ?: 0
        val entries = listOf(
            ShelfMenuEntry(tr("مسح غير المثبّت ($unpinned)", "Clear unpinned ($unpinned)"), {
                HistoryRepository.clearUnpinned()
                toast(tr("اتمسح غير المثبّت", "Unpinned items cleared"))
            }, ShelfStyle.deleteColorStart),
            ShelfMenuEntry(tr("مسح العناصر الملصوقة ($pasted)", "Clear pasted ($pasted)"), {
                HistoryRepository.clearPasted()
                toast(tr("اتمسحت العناصر الملصوقة", "Pasted items cleared"))
            }, ShelfStyle.deleteColorStart),
            ShelfMenuEntry(tr("مسح الصور ($images)", "Clear images ($images)"), {
                HistoryRepository.clearImages()
                toast(tr("اتمسحت الصور", "Images cleared"))
            }, ShelfStyle.deleteColorStart),
            ShelfMenuEntry(tr("تراجع عن آخر مسح ($undoCount)", "Undo last deletion ($undoCount)"), {
                if (undoCount > 0) {
                    HistoryRepository.undo()
                    hideUndoBar()
                } else toast(tr("مفيش عملية مسح للتراجع عنها", "Nothing to undo"))
            }, ShelfStyle.accent),
            ShelfMenuEntry(tr("رجوع للقائمة", "Back to menu"), { showCustomMenu() })
        )
        showMenuPanel(tr("تنظيف وإدارة المحتوى", "Clean up & manage"), entries)
    }

    private fun showMenuPanel(title: String, entries: List<ShelfMenuEntry>) {
        if (mode != Mode.OPEN) return
        hideCustomMenu()
        hideDiag()

        val menu = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            setPadding(px(8), px(8), px(8), px(8))
        }
        val heading = TextView(ctx).apply {
            text = title
            typeface = ShelfStyle.tf(Typeface.BOLD)
            textSize = 13f
            setTextColor(menuForeground(ShelfStyle.accent))
            setPadding(px(12), px(8), px(12), px(10))
        }
        menu.addView(heading)
        val dividerTop = View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(1))
            setBackgroundColor(withAlpha(ShelfStyle.accent, 0x40))
        }
        menu.addView(dividerTop)

        val searchBox = EditText(ctx).apply {
            layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            gravity = if (Lang.isAr()) Gravity.RIGHT or Gravity.CENTER_VERTICAL else Gravity.LEFT or Gravity.CENTER_VERTICAL
            hint = tr("بحث في القائمة", "Search menu")
            textSize = 13f
            setSingleLine(true)
            setTextColor(menuForeground(ShelfStyle.textColor))
            setHintTextColor(menuForeground(ShelfStyle.subTextColor))
            setPadding(px(10), px(7), px(10), px(7))
            val searchBg = GradientDrawable().apply {
                cornerRadius = 10 * dp
                setColor(withAlpha(ShelfStyle.accent, 0x12))
                setStroke(px(1), ShelfStyle.panelStroke)
            }
            background = searchBg
            visibility = if (ShelfSettings.menuSearchVisible()) View.VISIBLE else View.GONE
        }
        if (ShelfSettings.menuSearchVisible()) {
            val searchParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(42))
            searchParams.setMargins(px(6), px(8), px(6), px(6))
            menu.addView(searchBox, searchParams)
        }
        val filterableRows = ArrayList<Pair<View, String>>()
        val filterableDividers = ArrayList<Triple<View, String, String>>()
        val noMatches = TextView(ctx).apply {
            text = tr("لا توجد نتائج", "No matching actions")
            textSize = 12f
            setTextColor(menuForeground(ShelfStyle.subTextColor))
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(px(8), px(14), px(8), px(14))
        }

        for ((index, entry) in entries.withIndex()) {
            if (entry.section) {
                val section = TextView(ctx).apply {
                    text = entry.label
                    typeface = ShelfStyle.tf(Typeface.BOLD)
                    textSize = 10.5f
                    setTextColor(menuForeground(ShelfStyle.subTextColor))
                    setPadding(px(12), px(12), px(12), px(4))
                }
                menu.addView(section)
            } else {
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = px(48)
                    setPadding(px(12), px(5), px(12), px(5))
                    isClickable = true
                    isFocusable = true
                    contentDescription = entry.label
                    setOnClickListener {
                        hideCustomMenu()
                        entry.action?.invoke()
                    }
                }
                entry.iconRes?.let { iconId ->
                    val icon = ImageView(ctx).apply {
                        setImageResource(iconId)
                        setColorFilter(menuForeground(entry.color ?: ShelfStyle.subTextColor))
                        contentDescription = null
                        scaleType = ImageView.ScaleType.CENTER_INSIDE
                    }
                    val iconParams = LinearLayout.LayoutParams(px(20), px(20))
                    iconParams.marginEnd = px(12)
                    row.addView(icon, iconParams)
                }
                val label = TextView(ctx).apply {
                    text = entry.label
                    typeface = ShelfStyle.tf(Typeface.NORMAL)
                    textSize = 14f
                    setTextColor(menuForeground(entry.color ?: ShelfStyle.textColor))
                    gravity = if (Lang.isAr()) Gravity.RIGHT or Gravity.CENTER_VERTICAL else Gravity.LEFT or Gravity.CENTER_VERTICAL
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                row.addView(label)
                menu.addView(row)
                filterableRows.add(row to entry.label)
            }
            if (index < entries.lastIndex && !entry.section && !entries[index + 1].section) {
                val divider = View(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(1))
                    setBackgroundColor(withAlpha(ShelfStyle.accent, 0x20))
                }
                menu.addView(divider)
                filterableDividers.add(Triple(divider, entry.label, entries[index + 1].label))
            }
        }
        menu.addView(noMatches)
        if (ShelfSettings.menuSearchVisible()) {
            searchBox.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val query = s?.toString()?.trim().orEmpty()
                    var visibleCount = 0
                    for ((view, label) in filterableRows) {
                        val visible = query.isEmpty() || label.contains(query, ignoreCase = true)
                        view.visibility = if (visible) View.VISIBLE else View.GONE
                        if (visible) visibleCount++
                    }
                    for ((view, beforeLabel, afterLabel) in filterableDividers) {
                        val beforeVisible = query.isEmpty() || beforeLabel.contains(query, ignoreCase = true)
                        val afterVisible = query.isEmpty() || afterLabel.contains(query, ignoreCase = true)
                        view.visibility = if (beforeVisible && afterVisible) View.VISIBLE else View.GONE
                    }
                    noMatches.visibility = if (visibleCount == 0) View.VISIBLE else View.GONE
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }

        val maxH = (lp.height - px(70)).coerceAtLeast(px(160))
        val sv = MaxHeightScroll(ctx, maxH)
        sv.addView(menu)
        sv.isVerticalScrollBarEnabled = false
        val bg = GradientDrawable().apply {
            cornerRadius = 16 * dp
            setColor(ShelfStyle.menuColor)
            setStroke(px(1), ShelfStyle.panelStroke)
        }
        sv.background = bg
        val availableMenuWidth = (lp.width - px(16)).coerceAtLeast(px(180))
        sv.layoutParams = FrameLayout.LayoutParams(
            minOf(px(ShelfStyle.menuWidthDp), availableMenuWidth),
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END
        ).apply {
            topMargin = px(50)
            marginEnd = px(8)
        }
        customMenu = sv
        root.addView(sv)
        if (ShelfSettings.menuSearchVisible() && (lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0) {
            lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
            menuOwnsWindowFocus = true
            flushLayout()
            searchBox.requestFocus()
        }
    }

    private fun hideCustomMenu() {
        val m = customMenu
        if (m != null) {
            root.removeView(m)
            customMenu = null
        }
        if (menuOwnsWindowFocus) {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            menuOwnsWindowFocus = false
            flushLayout()
        }
    }

    private fun showDiag() {
        hideDiag()
        if (mode != Mode.OPEN) return
        val layer = LinearLayout(ctx)
        layer.orientation = LinearLayout.VERTICAL
        layer.setPadding(px(10), px(8), px(10), px(8))
        val bg = GradientDrawable()
        bg.cornerRadius = 14 * dp
        bg.setColor(ShelfStyle.menuColor)
        bg.setStroke(px(1), ShelfStyle.panelStroke)
        layer.background = bg

        val head = LinearLayout(ctx)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val title = TextView(ctx)
        title.text = tr("سجل التشخيص", "Diagnostics")
        title.setTextColor(menuForeground(ShelfStyle.textColor))
        title.typeface = ShelfStyle.tf(Typeface.BOLD)
        title.textSize = 14f
        title.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        head.addView(title)

        val body = TextView(ctx)
        body.text = DiagLog.dump(60).ifBlank { tr("(فاضي)", "(empty)") }
        body.setTextColor(menuForeground(ShelfStyle.subTextColor))
        body.typeface = Typeface.MONOSPACE
        body.textSize = 9.5f
        body.setTextIsSelectable(false)

        head.addView(pill(tr("نسخ", "Copy"), ShelfStyle.accent, true, true) {
            HistoryRepository.ignoreClipUntil = System.currentTimeMillis() + 1500
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("hubsync-diag", DiagLog.dump(300)))
            toast(tr("اتنسخ سجل التشخيص", "Diagnostics copied"))
        })
        head.addView(pill(tr("مسح", "Clear"), ShelfStyle.deleteColorStart, false, true) {
            DiagLog.clear()
            body.text = tr("(فاضي)", "(empty)")
        })
        head.addView(pill("✕", ShelfStyle.subTextColor, false, true) { hideDiag() })
        layer.addView(head)

        val sv = ScrollView(ctx)
        sv.addView(body)
        sv.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ).apply { topMargin = px(8) }
        layer.addView(sv)

        val p = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        p.setMargins(px(8), headerPx, px(8), px(8))
        layer.layoutParams = p
        diagLayer = layer
        handler.removeCallbacks(collapseRunnable)
        root.addView(layer)
    }

    private fun hideDiag() {
        val d = diagLayer ?: return
        root.removeView(d)
        diagLayer = null
        resetAutoClose()
    }

    // ---------- إجراءات الكروت ----------

    private fun copyText(t: String) {
        HistoryRepository.ignoreClipUntil = System.currentTimeMillis() + 1500
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("hubsync", t))
        toast(tr("تم النسخ", "Copied"))
    }

    private fun copyImage(item: ShelfItem, path: String) {
        if (ImageStore.copyImage(ctx, path)) {
            HistoryRepository.markPasted(item, true)
            toast(tr("تم نسخ الصورة، الصقها في المكان اللي عايزه", "Image copied, paste it where you want"))
        } else {
            toast(tr("تعذر نسخ الصورة", "Could not copy the image"))
        }
    }

    private fun startExternal(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            ctx.startActivity(intent)
        } catch (e: Exception) {
            toast(tr("مفيش تطبيق يفتح ده", "No app can open this"))
        }
        setMode(Mode.BAR)
    }

    private fun whatsappUri(number: String): Uri {
        var d = number.filter { it.isDigit() }
        if (d.startsWith("00")) d = d.substring(2)
        return Uri.parse("https://wa.me/$d")
    }

    private fun kindLabel(k: ItemKind): String = when (k) {
        ItemKind.OTP -> tr("كود تحقق", "OTP")
        ItemKind.LINK -> tr("رابط", "Link")
        ItemKind.PHONE -> tr("هاتف", "Phone")
        ItemKind.EMAIL -> tr("بريد", "Email")
        ItemKind.TEXT -> tr("نص", "Text")
    }

    private fun payloadOf(item: ShelfItem): String {
        val det = detectOf(item.text)
        return if (det.kind == ItemKind.OTP) det.value else item.text
    }

    private fun insertItem(item: ShelfItem) {
        val ok = onInsert(payloadOf(item))
        DiagLog.d("shelf", "insert -> $ok")
        if (ok) {
            if (ShelfBehavior.autoRemoveAfterPaste && !item.isPinned) {
                HistoryRepository.remove(item)
            } else {
                HistoryRepository.markPasted(item, true)
            }
        }
        setMode(Mode.BAR)
    }

    private fun pasteNext(members: List<ShelfItem>) {
        val next = members.firstOrNull { it.pastedAt == 0L && it.imagePath == null }
        if (next == null) {
            Toast.makeText(
                ctx,
                tr("كل عناصر المجموعة اتلصقت. دوس على علامة ✓ في أي كارت لإعادته", "Everything in the group was pasted. Tap ✓ on a card to reset it"),
                Toast.LENGTH_LONG
            ).show()
            return
        }
        insertItem(next)
    }

    private fun deleteItem(item: ShelfItem, card: View) {
        if (item.isPinned) {
            toast(tr("ألغِ التثبيت الأول", "Unpin it first"))
            return
        }
        val container = (card.parent as? View) ?: card
        (container.parent as? LinearLayout)?.removeView(container)
        HistoryRepository.remove(item)
    }

    private fun dismissItem(item: ShelfItem, container: View) {
        DiagLog.d("shelf", "swipe dismiss")
        (container.parent as? LinearLayout)?.removeView(container)
        HistoryRepository.remove(item)
    }

    private fun pill(label: String, color: Int, primary: Boolean, onClick: () -> Unit): TextView =
        pill(label, color, primary, false, onClick)

    private fun pill(label: String, color: Int, primary: Boolean, compact: Boolean, onClick: () -> Unit): TextView {
        val tv = TextView(ctx)
        tv.text = label
        tv.textSize = if (compact) 11.5f else 12f
        tv.typeface = ShelfStyle.tf(if (primary) Typeface.BOLD else Typeface.NORMAL)
        if (compact) tv.setPadding(px(10), px(5), px(10), px(5)) else tv.setPadding(px(14), px(6), px(14), px(6))
        val b = GradientDrawable()
        b.cornerRadius = 20 * dp
        if (primary) {
            b.setColor(withAlpha(color, 0xE6))
            val buttonSurfaces = cardSurfaces(color).map {
                Palette.composite(withAlpha(color, 0xE6), it)
            }
            tv.setTextColor(Palette.readableForeground(buttonSurfaces, Color.WHITE, 4.5))
        } else {
            b.setColor(Color.TRANSPARENT)
            b.setStroke(px(1), withAlpha(color, 0x99))
            tv.setTextColor(cardForeground(color, color))
        }
        tv.background = b
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.marginEnd = px(6)
        tv.layoutParams = params
        tv.setOnClickListener {
            resetAutoClose()
            onClick()
        }
        return tv
    }

    // زرار بعرض متساوي (لأزرار المجموعة): نص سطر واحد ومتوسّط
    private fun pillW(label: String, color: Int, primary: Boolean, onClick: () -> Unit): TextView {
        val tv = pill(label, color, primary, true, onClick)
        tv.maxLines = 1
        tv.gravity = Gravity.CENTER
        tv.textSize = 11f
        tv.setPadding(px(4), px(7), px(4), px(7))
        val p = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        p.marginEnd = px(6)
        tv.layoutParams = p
        return tv
    }

    private fun groupPillW(label: String, color: Int, primary: Boolean, onClick: () -> Unit): TextView =
        pillW(label, color, primary, onClick).apply {
            if (!primary) setTextColor(groupForeground(color, color))
        }

    // ---------- السحب داخل الرف (ضم كارت لمجموعة) ----------

    private fun highlight(v: View, on: Boolean) {
        if (on) {
            val d = GradientDrawable()
            d.cornerRadius = ShelfStyle.cardCornerDp * dp
            d.setColor(withAlpha(ShelfStyle.accent, 0x22))
            d.setStroke(px(2), ShelfStyle.accent)
            v.foreground = d
            v.scaleX = 1.03f
            v.scaleY = 1.03f
        } else {
            v.foreground = null
            v.scaleX = 1f
            v.scaleY = 1f
        }
    }

    private fun attachInternalDrop(view: View, target: ShelfItem) {
        view.setOnDragListener { v, e ->
            val src = dragSource
            when (e.action) {
                DragEvent.ACTION_DRAG_STARTED -> {
                    if (e.localState != INTERNAL_DRAG || src == null || !ShelfBehavior.dragToGroup) {
                        false
                    } else {
                        if (sameItem(src, target)) v.alpha = 0.4f
                        true
                    }
                }
                DragEvent.ACTION_DRAG_ENTERED -> {
                    if (src != null && !sameItem(src, target)) highlight(v, true)
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> {
                    highlight(v, false)
                    true
                }
                DragEvent.ACTION_DROP -> {
                    highlight(v, false)
                    if (src != null && !sameItem(src, target)) {
                        HistoryRepository.dropOn(src, target)
                        toast(tr("اتضافت للمجموعة", "Added to the group"))
                    }
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    highlight(v, false)
                    v.alpha = 1f
                    true
                }
                else -> true
            }
        }
    }

    // ---------- شكل الكروت ----------

    /**
     * Resolve foregrounds against the composited card, not the raw palette swatch.
     * This accounts for translucent fills and both ends of a card gradient.
     */
    /** Rendered solid/gradient surfaces behind the shelf's own foreground elements. */
    /**
     * The shelf is translucent above arbitrary app content. Evaluate both black and
     * white underlays so foreground selection remains safe over light and dark hosts.
     */
    private fun shelfPanelSurfaces(): List<Int> {
        val layers = if (ShelfStyle.panelGradient) {
            listOf(ShelfStyle.panelTop, ShelfStyle.panelBottom)
        } else listOf(ShelfStyle.panelColor)
        return layers.flatMap { layer ->
            listOf(Color.BLACK, Color.WHITE).map { backdrop -> Palette.composite(layer, backdrop) }
        }
    }

    private fun panelSurfaces(): List<Int> = when (mode) {
        Mode.BAR -> listOf(Color.BLACK, Color.WHITE).map {
            Palette.composite(ShelfStyle.handleColor, it)
        }
        Mode.DROP -> {
            val dropFill = withAlpha(ShelfStyle.accent, if (dropActive) 0x70 else 0x14)
            shelfPanelSurfaces().map { Palette.composite(dropFill, it) }
        }
        else -> shelfPanelSurfaces()
    }

    private fun panelForeground(
        preferred: Int,
        minimumRatio: Double = 4.5,
        surfaces: List<Int> = panelSurfaces()
    ): Int = Palette.readableForeground(surfaces, preferred, minimumRatio)

    /** Menu color is translucent; resolve text against the menu composited over the shelf. */
    private fun menuSurfaces(): List<Int> =
        panelSurfaces().map { Palette.composite(ShelfStyle.menuColor, it) }

    private fun menuForeground(preferred: Int, minimumRatio: Double = 4.5): Int =
        Palette.readableForeground(menuSurfaces(), preferred, minimumRatio)

    private fun cardSurfaces(kindColor: Int, dimmed: Boolean = false): List<Int> {
        val under = shelfPanelSurfaces()
        val fillColor = if (ShelfStyle.cardTintByKind) kindColor else ShelfStyle.cardFillColor
        val dimFactor = if (dimmed) ShelfStyle.pastedAlpha.coerceIn(0f, 1f) else 1f
        val fillAlpha = (ShelfStyle.cardFillAlpha * dimFactor).toInt().coerceIn(0, 255)
        val fill = withAlpha(fillColor, fillAlpha)
        val topHighlight = withAlpha(Color.WHITE, (0x18 * dimFactor).toInt().coerceIn(0, 255))
        val lowerShade = withAlpha(Color.BLACK, (0x22 * dimFactor).toInt().coerceIn(0, 255))
        val renderedStops = if (ShelfStyle.cardGradient) {
            val endAlpha = (ShelfStyle.cardGradientEndAlpha * dimFactor).toInt().coerceIn(0, 255)
            listOf(topHighlight, fill, withAlpha(fill, endAlpha), lowerShade)
        } else {
            listOf(Palette.composite(topHighlight, fill), fill, Palette.composite(lowerShade, fill))
        }
        return under.flatMap { surface -> renderedStops.map { Palette.composite(it, surface) } }
    }

    private fun cardForeground(
        kindColor: Int,
        preferred: Int = ShelfStyle.textColor,
        minimumRatio: Double = 4.5,
        dimmed: Boolean = false
    ): Int = Palette.readableForeground(cardSurfaces(kindColor, dimmed), preferred, minimumRatio)

    private fun groupSurfaces(groupColor: Int): List<Int> {
        // Match the four actual gradient stops used by buildGroup's box background.
        val stops = listOf(
            withAlpha(Color.WHITE, 0x20),
            withAlpha(groupColor, 0x32),
            withAlpha(groupColor, 0x18),
            withAlpha(Color.BLACK, 0x18)
        )
        return shelfPanelSurfaces().flatMap { surface ->
            stops.map { Palette.composite(it, surface) }
        }
    }

    private fun groupForeground(
        groupColor: Int,
        preferred: Int = ShelfStyle.textColor,
        minimumRatio: Double = 4.5
    ): Int = Palette.readableForeground(groupSurfaces(groupColor), preferred, minimumRatio)

    private fun chipForeground(kindColor: Int, preferred: Int, dimmed: Boolean = false): Int {
        val cardSurface = cardSurfaces(kindColor, dimmed)
        val chipSurfaces = cardSurface.map {
            Palette.composite(withAlpha(kindColor, 0x2E), it)
        }
        return Palette.readableForeground(chipSurfaces, preferred, 4.5)
    }

    private fun cardBackground(color: Int, isSelected: Boolean, dimmed: Boolean = false): GradientDrawable {
        val dimFactor = if (dimmed) ShelfStyle.pastedAlpha.coerceIn(0f, 1f) else 1f
        val fillAlpha = (ShelfStyle.cardFillAlpha * dimFactor).toInt().coerceIn(0, 255)
        val fill = if (ShelfStyle.cardTintByKind) {
            withAlpha(color, fillAlpha)
        } else {
            withAlpha(ShelfStyle.cardFillColor, fillAlpha)
        }
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.RECTANGLE
        bg.cornerRadius = ShelfStyle.cardCornerDp * dp
        val topHighlight = withAlpha(Color.WHITE, (0x18 * dimFactor).toInt().coerceIn(0, 255))
        val lowerShade = withAlpha(Color.BLACK, (0x22 * dimFactor).toInt().coerceIn(0, 255))
        if (ShelfStyle.cardGradient) {
            val endAlpha = (ShelfStyle.cardGradientEndAlpha * dimFactor).toInt().coerceIn(0, 255)
            bg.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM)
            bg.setColors(intArrayOf(topHighlight, fill, withAlpha(fill, endAlpha), lowerShade))
        } else {
            bg.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM)
            bg.setColors(intArrayOf(
                Palette.composite(topHighlight, fill),
                fill,
                Palette.composite(lowerShade, fill)
            ))
        }
        if (isSelected) {
            bg.setStroke(px(2), ShelfStyle.accent)
        } else {
            bg.setStroke(px(1), withAlpha(ShelfStyle.cardStrokeColor, ShelfStyle.cardStrokeAlpha))
        }
        return bg
    }

    private fun cardLayoutParams(compact: Boolean): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        p.setMargins(0, 0, 0, if (compact) px(6) else px(10))
        return p
    }

    /** Keep frequently used shelf actions comfortably tappable and screen-reader friendly. */
    private fun configureActionTarget(view: TextView, description: String) {
        val target = px(40)
        view.minWidth = target
        view.minHeight = target
        view.gravity = Gravity.CENTER
        view.contentDescription = description
        view.isFocusable = true
    }

    private fun showCardMenu(item: ShelfItem, anchor: View) {
        val detected = if (item.imagePath == null) detectOf(item.text) else null
        val entries = ArrayList<ShelfMenuEntry>()
        entries += ShelfMenuEntry(tr("تعديل اسم الكارت", "Rename card"), {
            openCardNameDialog(item, cardLabel(item))
        }, iconRes = android.R.drawable.ic_menu_edit)
        entries += ShelfMenuEntry(tr("لصق التالي", "Paste next"), {
            if (item.imagePath != null) copyImage(item, item.imagePath!!) else pasteNext(listOf(item))
        }, iconRes = android.R.drawable.ic_menu_upload)
        entries += ShelfMenuEntry(tr("نسخ", "Copy"), {
            if (item.imagePath != null) copyImage(item, item.imagePath!!) else copyText(detected?.value ?: item.text)
        }, iconRes = android.R.drawable.ic_menu_save)
        if (detected?.kind == ItemKind.LINK) entries += ShelfMenuEntry(tr("فتح الرابط", "Open link"), {
            detected.value.let { startExternal(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
        }, iconRes = android.R.drawable.ic_menu_view)
        if (detected?.kind == ItemKind.PHONE) {
            entries += ShelfMenuEntry(tr("اتصال", "Call"), {
                detected.value.let { startExternal(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(it)))) }
            }, iconRes = android.R.drawable.ic_menu_call)
            entries += ShelfMenuEntry("WhatsApp", {
                detected.value.let { startExternal(Intent(Intent.ACTION_VIEW, whatsappUri(it))) }
            }, iconRes = android.R.drawable.ic_menu_send)
        }
        if (detected?.kind == ItemKind.EMAIL) entries += ShelfMenuEntry(tr("مراسلة", "Email"), {
            detected.value.let { startExternal(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + it))) }
        }, iconRes = android.R.drawable.ic_dialog_email)
        if (item.imagePath != null) entries += ShelfMenuEntry(tr("مشاركة الصورة", "Share image"), {
            item.imagePath?.let { startExternal(ImageStore.shareIntent(ctx, it)) }
        }, iconRes = android.R.drawable.ic_menu_share)
        showMenuPanel(tr("إدارة الكارت", "Card actions"), entries)
    }

    private fun buildTopRow(
        item: ShelfItem,
        label: String,
        color: Int,
        card: View,
        otp: Boolean,
        dimmed: Boolean = false,
        nameableText: Boolean = false
    ): LinearLayout {
        val top = LinearLayout(ctx)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL

        if (selectMode) {
            val cb = TextView(ctx)
            cb.text = if (selected.contains(keyOf(item))) "☑" else "☐"
            cb.textSize = 20f
            cb.setTextColor(panelForeground(ShelfStyle.accent, 3.0))
            cb.setPadding(px(4), px(2), px(12), px(2))
            cb.contentDescription = tr("تحديد العنصر", "Select item")
            cb.isClickable = true
            cb.isFocusable = true
            cb.setOnClickListener { toggleSelected(item) }
            top.addView(cb)
        }

        val chip = TextView(ctx)
        val savedCardName = if (nameableText) cardLabel(item)?.takeIf { it.isNotBlank() } else null
        chip.text = savedCardName ?: if (nameableText) tr("＋ إضافة اسم", "＋ Add name") else label
        chip.textSize = if (nameableText && savedCardName != null) 13f else 11f
        chip.setTextColor(chipForeground(color, color, dimmed))
        if (nameableText) {
            chip.contentDescription = tr("اضغط مطولاً لإضافة اسم للكارت", "Long-press to add a card name")
            chip.setOnLongClickListener {
                openCardNameDialog(item, savedCardName)
                true
            }
        }
        chip.typeface = ShelfStyle.tf(Typeface.BOLD)
        chip.setPadding(px(9), px(2), px(9), px(2))
        val chipBg = GradientDrawable()
        chipBg.cornerRadius = 20 * dp
        chipBg.setColor(withAlpha(color, 0x2E))
        chip.background = chipBg
        top.addView(chip)

        if (item.pastedAt > 0L && !selectMode) {
            val pc = TextView(ctx)
            pc.text = if (item.imagePath != null) tr("✓ اتنسخت", "✓ copied") else tr("✓ اتلصق", "✓ pasted")
            pc.textSize = 10.5f
            pc.setTextColor(chipForeground(ShelfStyle.accent, ShelfStyle.accent, dimmed))
            pc.setPadding(px(8), px(2), px(8), px(2))
            val pcBg = GradientDrawable()
            pcBg.cornerRadius = 20 * dp
            pcBg.setColor(withAlpha(ShelfStyle.accent, 0x22))
            pc.background = pcBg
            val pcp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            pcp.marginStart = px(6)
            pc.layoutParams = pcp
            pc.setOnClickListener { HistoryRepository.markPasted(item, false) }
            top.addView(pc)
        }

        val spacer = View(ctx)
        spacer.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        top.addView(spacer)

        if (otp && !item.isPinned && ShelfBehavior.otpAutoDelete) {
            val cd = TextView(ctx)
            cd.textSize = 11f
            cd.setTextColor(cardForeground(color, ShelfStyle.subTextColor, dimmed = dimmed))
            val left = ((ShelfStyle.otpTtlMs - (System.currentTimeMillis() - item.timestamp)) / 1000)
                .coerceAtLeast(0)
            cd.text = otpText(left)
            top.addView(cd)
            otpLabels.add(Pair(item, cd))
        }

        if (!selectMode) {
            val pinBtn = TextView(ctx)
            pinBtn.text = if (item.isPinned) "★" else "☆"
            pinBtn.textSize = 18f
            pinBtn.setTextColor(if (item.isPinned) Palette.readableForeground(cardSurfaces(color, dimmed), Color.parseColor("#FFD54F"), 3.0) else cardForeground(color, ShelfStyle.subTextColor, 3.0, dimmed))
            configureActionTarget(pinBtn, if (item.isPinned) tr("إلغاء التثبيت", "Unpin item") else tr("تثبيت العنصر", "Pin item"))
            pinBtn.setOnClickListener { HistoryRepository.togglePin(item) }
            top.addView(pinBtn)

            val delBtn = TextView(ctx)
            delBtn.text = "✕"
            delBtn.textSize = 14f
            delBtn.setTextColor(cardForeground(color, ShelfStyle.subTextColor, 3.0, dimmed))
            configureActionTarget(delBtn, tr("حذف العنصر", "Delete item"))
            delBtn.setOnClickListener { deleteItem(item, card) }
            top.addView(delBtn)

            val menuBtn = TextView(ctx)
            menuBtn.text = "⋮"
            menuBtn.textSize = 19f
            menuBtn.setTextColor(cardForeground(color, ShelfStyle.subTextColor, 3.0, dimmed))
            configureActionTarget(menuBtn, tr("خيارات الكارت", "Card options"))
            menuBtn.setOnClickListener { showCardMenu(item, menuBtn) }
            top.addView(menuBtn)
        }
        return top
    }

    // السطر الأخير في الكارت: أيقونة التطبيق المصدر + الاسم + الوقت
    private fun buildMeta(item: ShelfItem, kindColor: Int, dimmed: Boolean = false): View {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val pkg = item.sourcePkg
        if (pkg != null) {
            val iv = ImageView(ctx)
            iv.tag = pkg
            val ip = LinearLayout.LayoutParams(px(14), px(14))
            ip.marginEnd = px(6)
            iv.layoutParams = ip
            iv.background = GradientDrawable().apply {
                cornerRadius = 4 * dp
                setColor(Color.parseColor("#22FFFFFF"))
            }
            iv.clipToOutline = true
            SourceIcons.load(ctx, pkg, px(28)) { bmp ->
                if (iv.tag == pkg && bmp != null) iv.setImageBitmap(bmp)
            }
            row.addView(iv)
        }

        val meta = TextView(ctx)
        meta.text = "${item.source} • ${fmtTime(item.timestamp)}"
        meta.setTextColor(cardForeground(kindColor, ShelfStyle.metaColor, dimmed = dimmed))
        meta.typeface = ShelfStyle.tf(Typeface.NORMAL)
        meta.textSize = sz(11f)
        row.addView(meta)
        return row
    }

    private fun newActionsRow(): LinearLayout {
        val actions = LinearLayout(ctx)
        actions.orientation = LinearLayout.HORIZONTAL
        val p = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        p.topMargin = px(10)
        actions.layoutParams = p
        return actions
    }

    private fun wrapSwipe(card: View, item: ShelfItem, compact: Boolean): View {
        val frame = SwipeLayout(ctx)
        frame.layoutParams = cardLayoutParams(compact)
        frame.swipeEnabled = !item.isPinned && !selectMode
        frame.thresholdFraction = ShelfStyle.swipeThreshold

        val redDrawable = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(ShelfStyle.deleteColorStart, ShelfStyle.deleteColorEnd)
        )
        redDrawable.cornerRadius = ShelfStyle.cardCornerDp * dp
        val redBg = View(ctx)
        redBg.background = redDrawable
        redBg.alpha = 0f
        frame.addView(
            redBg,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val trash = TrashView(ctx)
        val size = px(30)
        val initialTrashGravity = if (Lang.isAr()) Gravity.RIGHT else Gravity.LEFT
        val tp = FrameLayout.LayoutParams(size, size, Gravity.CENTER_VERTICAL or initialTrashGravity)
        tp.marginStart = px(20)
        tp.marginEnd = px(20)
        trash.layoutParams = tp
        trash.progress = 0f
        frame.addView(trash)

        card.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        )
        frame.addView(card)

        frame.onProgress = { p, dir ->
            redBg.alpha = p * 0.95f
            trash.progress = p
            val swipeTowardLeft = (dir > 0) xor Lang.isAr()
            redDrawable.orientation = if (swipeTowardLeft) {
                GradientDrawable.Orientation.LEFT_RIGHT
            } else {
                GradientDrawable.Orientation.RIGHT_LEFT
            }
            val params = trash.layoutParams as FrameLayout.LayoutParams
            val g = Gravity.CENTER_VERTICAL or (if (swipeTowardLeft) Gravity.LEFT else Gravity.RIGHT)
            if (params.gravity != g) {
                params.gravity = g
                trash.layoutParams = params
            }
        }
        frame.onDismiss = { dismissItem(item, frame) }
        return frame
    }

    private fun cardLabelKey(item: ShelfItem): String {
        val identity = item.imageHash ?: (item.text + "|" + item.timestamp).hashCode().toString()
        return item.timestamp.toString() + "_" + identity
    }

    private fun cardLabel(item: ShelfItem): String? =
        ctx.getSharedPreferences("hubsync_card_labels", Context.MODE_PRIVATE)
            .getString(cardLabelKey(item), null)

    private fun buildCardTitle(item: ShelfItem, color: Int, dimmed: Boolean): View {
        val label = TextView(ctx)
        label.text = cardLabel(item)?.takeIf { it.isNotBlank() }
            ?: tr("＋ إضافة اسم", "＋ Add name")
        label.textSize = if (cardLabel(item).isNullOrBlank()) 11f else 14f
        label.typeface = ShelfStyle.tf(Typeface.BOLD)
        label.setTextColor(cardForeground(color, if (cardLabel(item).isNullOrBlank()) ShelfStyle.subTextColor else ShelfStyle.textColor, dimmed = dimmed))
        label.maxLines = 2
        label.ellipsize = TextUtils.TruncateAt.END
        label.setPadding(0, px(4), 0, px(3))
        label.contentDescription = tr("اضغط مطولاً لتسمية الكارت", "Long-press to name this card")
        label.setOnLongClickListener {
            openCardNameDialog(item, cardLabel(item))
            true
        }
        return label
    }

    private fun openCardNameDialog(item: ShelfItem, current: String?) {
        setMode(Mode.BAR)
        val intent = Intent(ctx, GroupNameActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(GroupNameActivity.EXTRA_MODE, GroupNameActivity.MODE_CARD_NAME)
            putExtra(GroupNameActivity.EXTRA_NAME, current)
            putExtra(GroupNameActivity.EXTRA_ITEM_KEY, cardLabelKey(item))
        }
        ctx.startActivity(intent)
    }

    private fun buildItem(item: ShelfItem, index: Int, compact: Boolean): View {
        if (item.imagePath != null) return buildImageCard(item, compact)

        val det = detectOf(item.text)
        val color = ShelfStyle.kindColors[det.kind]
            ?: if (ShelfStyle.rotateTextColors) {
                ShelfStyle.textPalette[index % ShelfStyle.textPalette.size]
            } else {
                ShelfStyle.neutralColor
            }
        val pad = px(if (compact) 10 else 12)

        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(pad, pad, pad, pad)
        val dimmed = item.pastedAt > 0L && ShelfBehavior.pasteDim
        card.background = cardBackground(color, selectMode && selected.contains(keyOf(item)), dimmed)
        card.elevation = px(14).toFloat()
        card.translationZ = px(3).toFloat()
        card.outlineProvider = ViewOutlineProvider.BACKGROUND
        card.clipToOutline = true

        card.addView(buildTopRow(item, kindLabel(det.kind), color, card, det.kind == ItemKind.OTP, dimmed, det.kind == ItemKind.TEXT))
        if (det.kind != ItemKind.TEXT) {
            buildCardTitle(item, color, dimmed)?.let { card.addView(it) }
        }

        val content = TextView(ctx)
        if (det.kind == ItemKind.OTP) {
            content.text = det.value
            content.setTextColor(cardForeground(color, dimmed = dimmed))
            content.textSize = 26f
            content.typeface = Typeface.MONOSPACE
            content.letterSpacing = 0.15f
            content.textDirection = View.TEXT_DIRECTION_LTR
        } else {
            val shown = if (item.text.length > ShelfStyle.previewChars) {
                item.text.substring(0, ShelfStyle.previewChars) + "…"
            } else {
                item.text
            }
            content.text = shown
            content.setTextColor(cardForeground(color, dimmed = dimmed))
            content.typeface = ShelfStyle.tf(if (ShelfStyle.boldText) Typeface.BOLD else Typeface.NORMAL)
            content.textSize = sz(14f)
            content.maxLines = 3
            content.ellipsize = TextUtils.TruncateAt.END
            content.textDirection = if (det.kind == ItemKind.LINK || det.kind == ItemKind.EMAIL || det.kind == ItemKind.PHONE) {
                View.TEXT_DIRECTION_LTR
            } else {
                View.TEXT_DIRECTION_FIRST_STRONG
            }
        }
        content.setPaddingRelative(0, px(if (compact) 4 else 6), 0, px(2))
        card.addView(content)
        card.addView(buildMeta(item, color, dimmed))

        card.isClickable = true
        card.isFocusable = true
        card.contentDescription = if (selectMode) tr("اضغط لتحديد العنصر", "Tap to select item") else tr("اضغط لإدراج العنصر", "Tap to insert item")
        card.setOnClickListener {
            if (selectMode) toggleSelected(item) else insertItem(item)
        }
        if (!selectMode) {
            card.setOnLongClickListener { v: View ->
                dragSource = item
                val clip = ClipData.newPlainText("hubsync", payloadOf(item))
                val ok = v.startDragAndDrop(clip, View.DragShadowBuilder(v), INTERNAL_DRAG, View.DRAG_FLAG_GLOBAL)
                if (!ok) dragSource = null
                ok
            }
        }
        val frame = wrapSwipe(card, item, compact)
        attachInternalDrop(frame, item)
        return frame
    }

    private fun buildImageCard(item: ShelfItem, compact: Boolean): View {
        val path = item.imagePath ?: return LinearLayout(ctx)
        val color = ShelfStyle.imageColor
        val pad = px(12)

        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(pad, pad, pad, pad)
        val dimmed = item.pastedAt > 0L && ShelfBehavior.pasteDim
        card.background = cardBackground(color, selectMode && selected.contains(keyOf(item)), dimmed)
        card.elevation = px(14).toFloat()
        card.translationZ = px(3).toFloat()
        card.outlineProvider = ViewOutlineProvider.BACKGROUND
        card.clipToOutline = true

        card.addView(buildTopRow(item, tr("صورة", "Image"), color, card, false, dimmed))
        buildCardTitle(item, color, dimmed)?.let { card.addView(it) }

        val iv = ImageView(ctx)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        iv.tag = path
        val ivBg = GradientDrawable()
        ivBg.cornerRadius = 10 * dp
        ivBg.setColor(Color.parseColor("#22FFFFFF"))
        iv.background = ivBg
        iv.clipToOutline = true
        val ivp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(150))
        ivp.topMargin = px(8)
        ivp.bottomMargin = px(6)
        iv.layoutParams = ivp
        Thumbs.load(path, 520) { bmp ->
            if (iv.tag == path && bmp != null) iv.setImageBitmap(bmp)
        }
        card.addView(iv)

        card.addView(buildMeta(item, color, dimmed))

        card.isClickable = true
        card.isFocusable = true
        card.contentDescription = if (selectMode) tr("اضغط لتحديد الصورة", "Tap to select image") else tr("اضغط لنسخ الصورة", "Tap to copy image")
        card.setOnClickListener {
            if (selectMode) {
                toggleSelected(item)
            } else {
                copyImage(item, path)
                setMode(Mode.BAR)
            }
        }
        if (!selectMode) {
            card.setOnLongClickListener { v: View ->
                try {
                    dragSource = item
                    val uri = ImageStore.uriFor(ctx, path)
                    val clip = ClipData.newUri(ctx.contentResolver, "hubsync-image", uri)
                    val ok = v.startDragAndDrop(
                        clip,
                        View.DragShadowBuilder(v),
                        INTERNAL_DRAG,
                        View.DRAG_FLAG_GLOBAL or View.DRAG_FLAG_GLOBAL_URI_READ
                    )
                    if (!ok) dragSource = null
                    ok
                } catch (e: Exception) {
                    dragSource = null
                    false
                }
            }
        }
        val frame = wrapSwipe(card, item, compact)
        attachInternalDrop(frame, item)
        return frame
    }

    // ---------- المجموعات ----------

    private fun isCollapsedGroup(id: String): Boolean =
        if (ShelfBehavior.groupsStartCollapsed) id !in expandedGroups else id in collapsedGroups

    private fun toggleGroup(id: String) {
        if (ShelfBehavior.groupsStartCollapsed) {
            if (!expandedGroups.remove(id)) expandedGroups.add(id)
        } else {
            if (!collapsedGroups.remove(id)) collapsedGroups.add(id)
        }
        render()
    }

    private fun buildManualBanner(m: HistoryRepository.ManualGroup): View {
        val count = items.count { it.groupId == m.id }
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPaddingRelative(px(12), px(8), px(8), px(8))
        val bg = GradientDrawable()
        bg.cornerRadius = px(12).toFloat()
        bg.setColor(withAlpha(MANUAL_COLOR, 0x26))
        bg.setStroke(px(1), withAlpha(MANUAL_COLOR, 0xAA))
        row.background = bg
        row.layoutParams = cardLayoutParams(false)

        val tv = TextView(ctx)
        val nm = m.name
        tv.text = tr("مجموعة قيد الإنشاء", "Group in progress") + (if (nm != null) ": $nm" else "") + " • $count"
        tv.textSize = 12f
        tv.typeface = ShelfStyle.tf(Typeface.NORMAL)
        tv.setTextColor(panelForeground(MANUAL_COLOR, surfaces = panelSurfaces().map {
            Palette.composite(withAlpha(MANUAL_COLOR, 0x26), it)
        }))
        tv.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(tv)
        row.addView(pill(tr("إنهاء", "End"), MANUAL_COLOR, true) { HistoryRepository.endManualGroup() })
        return row
    }

    private fun previewLine(mem: ShelfItem, color: Int): View {
        val row = LinearLayout(ctx)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPaddingRelative(px(6), px(2), px(6), px(2))

        val kind = if (mem.imagePath == null) detectOf(mem.text).kind else null
        if (kind == ItemKind.PHONE) {
            val whatsappMark = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_whatsapp)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                contentDescription = tr("واتساب", "WhatsApp")
            }
            val iconParams = LinearLayout.LayoutParams(px(18), px(18))
            iconParams.marginEnd = px(8)
            row.addView(whatsappMark, iconParams)
        } else {
            val glyph = when {
                mem.imagePath != null -> "▧"
                kind == ItemKind.LINK -> "↗"
                kind == ItemKind.EMAIL -> "✉"
                kind == ItemKind.OTP -> "⌁"
                else -> "•"
            }
            val mark = TextView(ctx).apply {
                text = glyph
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(groupForeground(color, color, 3.0))
            }
            val iconParams = LinearLayout.LayoutParams(px(18), px(18))
            iconParams.marginEnd = px(8)
            row.addView(mark, iconParams)
        }

        val tv = TextView(ctx)
        val base = if (mem.imagePath != null) tr("[صورة]", "[image]") else mem.text.replace('\n', ' ').trim()
        val clipped = if (base.length > 44) base.substring(0, 44) + "…" else base
        tv.text = (if (mem.pastedAt > 0L) "✓ " else "") + clipped
        tv.textSize = sz(13f)
        tv.maxLines = 1
        tv.typeface = ShelfStyle.tf(Typeface.NORMAL)
        tv.setTextColor(cardForeground(color, if (mem.pastedAt > 0L) ShelfStyle.subTextColor else ShelfStyle.textColor))
        tv.ellipsize = TextUtils.TruncateAt.END
        tv.textDirection = if (kind == ItemKind.LINK || kind == ItemKind.EMAIL || kind == ItemKind.PHONE) {
            View.TEXT_DIRECTION_LTR
        } else {
            View.TEXT_DIRECTION_FIRST_STRONG
        }
        row.addView(tv)
        return row
    }

    private fun buildGroup(r: Row.Group): View {
        val id = r.id
        val members = r.members
        val color = GROUP_COLORS[(id.hashCode() and 0x7fffffff) % GROUP_COLORS.size]
        val collapsed = isCollapsedGroup(id)
        val hasFile = ShelfBehavior.groupCodeFile &&
            members.any { HistoryRepository.fileNameOf(it.text) != null }
        val explicit = members.firstOrNull { !it.groupName.isNullOrBlank() }?.groupName
        val auto = if (ShelfBehavior.groupAutoName) {
            members.firstNotNullOfOrNull { HistoryRepository.fileNameOf(it.text) }
        } else {
            null
        }
        val title = explicit ?: auto ?: tr("مجموعة", "Group")
        val groupNote = members.firstNotNullOfOrNull { it.groupNote?.trim()?.takeIf { value -> value.isNotEmpty() } }

        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.VERTICAL
        box.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        box.setPaddingRelative(px(6), px(6), px(6), px(2))
        val boxBg = GradientDrawable()
        boxBg.cornerRadius = ShelfStyle.cardCornerDp * dp + px(2)
        boxBg.setColor(withAlpha(color, 0x1A))
        boxBg.setStroke(px(1), withAlpha(color, 0x99))
        box.background = boxBg
        box.elevation = px(16).toFloat()
        box.translationZ = px(4).toFloat()
        box.outlineProvider = ViewOutlineProvider.BACKGROUND
        box.clipToOutline = true
        box.layoutParams = cardLayoutParams(false)
        box.isClickable = true
        box.isFocusable = true
        box.contentDescription = tr("اضغط لفتح أو طي المجموعة", "Tap anywhere on the group to expand or collapse")
        box.setOnClickListener { toggleGroup(id) }

        val head = LinearLayout(ctx)
        head.orientation = LinearLayout.VERTICAL
        head.setPadding(px(4), px(1), px(4), px(3))
        val topLine = LinearLayout(ctx)
        topLine.orientation = LinearLayout.HORIZONTAL
        // Mirror the complete group header with the active app locale.
        topLine.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        topLine.gravity = Gravity.CENTER_VERTICAL

        val chev = TextView(ctx)
        chev.text = if (collapsed) "▸" else "▾"
        chev.textSize = 16f
        chev.setTextColor(groupForeground(color, color, 3.0))
        chev.setPadding(0, 0, px(6), 0)

        val titleView = TextView(ctx)
        titleView.text = title
        titleView.textSize = sz(16f)
        titleView.setTextColor(groupForeground(color))
        titleView.typeface = ShelfStyle.tf(Typeface.BOLD)
        titleView.maxLines = 2
        titleView.minHeight = px(44)
        titleView.gravity = Gravity.CENTER_VERTICAL
        titleView.setPadding(px(4), px(2), px(4), px(2))
        titleView.ellipsize = TextUtils.TruncateAt.END
        titleView.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        titleView.isClickable = true
        titleView.isFocusable = true
        titleView.contentDescription = tr("اضغط مطولاً لتغيير اسم المجموعة", "Long-press to rename group")
        titleView.setOnClickListener { toggleGroup(id) }
        titleView.setOnLongClickListener {
            openNameDialog(GroupNameActivity.MODE_RENAME, id, explicit ?: title)
            true
        }
        titleView.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        titleView.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
        titleView.gravity = if (Lang.isAr()) Gravity.RIGHT or Gravity.CENTER_VERTICAL else Gravity.LEFT or Gravity.CENTER_VERTICAL
        topLine.addView(titleView)
        topLine.addView(chev)

        if (hasFile) {
            val kc = TextView(ctx)
            kc.text = tr("ملف كود", "Code file")
            kc.textSize = 10.5f
            kc.setTextColor(Palette.readableForeground(
                listOf(Palette.composite(withAlpha(color, 0x2E), groupSurfaces(color).first())),
                color,
                4.5
            ))
            kc.typeface = ShelfStyle.tf(Typeface.BOLD)
            kc.setPadding(px(8), px(2), px(8), px(2))
            val kcBg = GradientDrawable()
            kcBg.cornerRadius = 20 * dp
            kcBg.setColor(withAlpha(color, 0x2E))
            kc.background = kcBg
            val kcp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            kcp.marginEnd = px(6)
            kc.layoutParams = kcp
            topLine.addView(kc)
        }

        val allPinned = members.all { it.isPinned }
        val star = TextView(ctx)
        star.text = if (allPinned) "★" else "☆"
        star.textSize = 15f
        star.setTextColor(groupForeground(color, if (allPinned) Color.parseColor("#FFD54F") else ShelfStyle.subTextColor, 3.0))
        configureActionTarget(star, if (allPinned) tr("إلغاء تثبيت المجموعة", "Unpin group") else tr("تثبيت المجموعة", "Pin group"))
        star.setOnClickListener { HistoryRepository.setPinned(members, !allPinned) }
        star.setPadding(px(3), 0, px(3), 0)
        topLine.addView(star)

        val ungroup = TextView(ctx)
        ungroup.text = "⋮"
        ungroup.textSize = 19f
        ungroup.setTextColor(groupForeground(color, ShelfStyle.subTextColor, 3.0))
        configureActionTarget(ungroup, tr("خيارات المجموعة", "Group options"))
        ungroup.setOnClickListener {
            val entries = ArrayList<ShelfMenuEntry>()
            entries += ShelfMenuEntry(tr("تعديل اسم المجموعة", "Rename group"), {
                openNameDialog(GroupNameActivity.MODE_RENAME, id, explicit ?: title)
            }, iconRes = android.R.drawable.ic_menu_edit)
            entries += ShelfMenuEntry(tr("لصق عناصر المجموعة", "Paste group items"), {
                pasteNext(members)
            }, iconRes = android.R.drawable.ic_menu_upload)
            entries += ShelfMenuEntry(tr("ملاحظة المجموعة", "Group note"), {
                openNameDialog(GroupNameActivity.MODE_NOTE, id, groupNote)
            }, iconRes = android.R.drawable.ic_menu_edit)
            val actionItems = members.map { detectOf(it.text) }.filter {
                it.kind == ItemKind.PHONE || it.kind == ItemKind.LINK || it.kind == ItemKind.EMAIL
            }.distinctBy { it.kind to it.value }
            actionItems.forEach { detected ->
                when (detected.kind) {
                    ItemKind.PHONE -> {
                        entries += ShelfMenuEntry(tr("اتصال: ", "Call: ") + detected.value, {
                            startExternal(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(detected.value))))
                        }, iconRes = android.R.drawable.ic_menu_call)
                        entries += ShelfMenuEntry("WhatsApp: " + detected.value, {
                            startExternal(Intent(Intent.ACTION_VIEW, whatsappUri(detected.value)))
                        }, iconRes = android.R.drawable.ic_menu_send)
                    }
                    ItemKind.LINK -> entries += ShelfMenuEntry(tr("فتح الرابط: ", "Open link: ") + detected.value.take(36), {
                        startExternal(Intent(Intent.ACTION_VIEW, Uri.parse(detected.value)))
                    }, iconRes = android.R.drawable.ic_menu_view)
                    ItemKind.EMAIL -> entries += ShelfMenuEntry(tr("مراسلة: ", "Email: ") + detected.value, {
                        startExternal(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + detected.value)))
                    }, iconRes = android.R.drawable.ic_dialog_email)
                    else -> Unit
                }
            }
            entries += ShelfMenuEntry(tr("فك المجموعة", "Ungroup"), {
                HistoryRepository.ungroup(id)
            }, ShelfStyle.deleteColorStart, iconRes = android.R.drawable.ic_menu_close_clear_cancel)
            showMenuPanel(tr("إدارة المجموعة", "Group actions"), entries)
        }
        ungroup.setPadding(px(3), 0, px(3), 0)
        topLine.addView(ungroup)

        val del = TextView(ctx)
        del.text = "✕"
        del.textSize = 14f
        del.setTextColor(groupForeground(color, ShelfStyle.subTextColor, 3.0))
        configureActionTarget(del, tr("حذف المجموعة", "Delete group"))
        del.setOnClickListener { HistoryRepository.removeGroup(id) }
        del.textSize = 12f
        del.setPadding(px(3), 0, px(3), 0)
        topLine.addView(del)

        // Locale direction mirrors title and metadata placement as one component.
        val meta = TextView(ctx)
        meta.text = tr("${members.size} عناصر", "${members.size} items")
        meta.textSize = 10f
        meta.setTextColor(groupForeground(color, ShelfStyle.subTextColor, 3.0))
        meta.gravity = Gravity.CENTER
        meta.setPadding(px(7), px(3), px(7), px(3))
        val metaBg = GradientDrawable()
        metaBg.cornerRadius = px(10).toFloat()
        metaBg.setColor(withAlpha(color, 0x20))
        metaBg.setStroke(px(1), withAlpha(color, 0x55))
        meta.background = metaBg
        val metaParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        metaParams.marginStart = px(5)
        meta.layoutParams = metaParams
        topLine.addView(meta)

        topLine.setOnClickListener { toggleGroup(id) }
        head.addView(topLine)

        val done = members.count { it.pastedAt > 0L }
        val progress = TextView(ctx)
        progress.text = tr("لصق " + done + "/" + members.size, "Paste " + done + "/" + members.size)
        progress.textSize = 10.5f
        progress.setTextColor(groupForeground(color, if (done == members.size) ShelfStyle.accent else ShelfStyle.subTextColor))
        progress.layoutDirection = if (Lang.isAr()) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        progress.gravity = Gravity.END
        progress.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
        progress.setPadding(0, px(1), px(2), 0)
        progress.isClickable = true
        progress.setOnClickListener { toggleGroup(id) }
        head.addView(progress)
        head.setOnClickListener { toggleGroup(id) }
        if (groupNote != null) {
            val noteView = TextView(ctx)
            noteView.text = "✎  $groupNote"
            noteView.textSize = 11f
            noteView.setTextColor(groupForeground(color, ShelfStyle.subTextColor))
            noteView.maxLines = 2
            noteView.ellipsize = TextUtils.TruncateAt.END
            noteView.setPadding(px(8), px(2), px(8), px(5))
            noteView.setOnClickListener { toggleGroup(id) }
            box.addView(noteView)
        }
        box.addView(head)
        box.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(withAlpha(Color.WHITE, 0x20), withAlpha(color, 0x32), withAlpha(color, 0x18), withAlpha(Color.BLACK, 0x18))
        ).apply {
            cornerRadius = ShelfStyle.cardCornerDp * dp + px(2)
            setStroke(px(2), withAlpha(color, 0xB0))
        }

        if (collapsed) {
            for (mem in members.take(2)) box.addView(previewLine(mem, color))
            if (members.size > 2) {
                val more = TextView(ctx)
                more.text = tr("+${members.size - 2} أخرى", "+${members.size - 2} more")
                more.textSize = 11f
                more.setTextColor(groupForeground(color, color))
                more.setPadding(px(6), px(2), px(6), px(4))
                box.addView(more)
            }
        }

        if (!collapsed) {
            for ((i, mem) in members.withIndex()) {
                box.addView(buildItem(mem, i, true))
            }
        }

        attachInternalDrop(box, members.first())
        return box
    }
}
