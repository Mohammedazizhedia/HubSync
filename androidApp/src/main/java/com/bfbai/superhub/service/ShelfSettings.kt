// Built with BFB.AI
package com.bfbai.superhub.service

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.Icon
import com.bfbai.superhub.utils.PrivacyPolicy
import com.bfbai.superhub.utils.ShelfBehavior
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * سجل واحد لكل الإعدادات: شاشة الإعدادات بتقرا وتكتب بالمفتاح، والرف بيتحدث فوراً.
 * قيم ShelfStyle بتتحفظ هنا، وقيم ShelfBehavior بتتحفظ في ملفها هي.
 */
internal object ShelfClosedGeometryPolicy {
    fun size(
        hidden: Boolean,
        freePosition: Boolean,
        squareEnabled: Boolean,
        squareDp: Float,
        edgeWidthDp: Float,
        edgeHeightDp: Float
    ): Pair<Float, Float> = when {
        hidden -> 12f to edgeHeightDp
        freePosition && squareEnabled -> squareDp to squareDp
        else -> edgeWidthDp to edgeHeightDp
    }
}

internal object ShelfMenuOrderPolicy {
    val defaultOrder = listOf("groups", "cleanup", "history", "private", "pair")
    private val allowed = defaultOrder.toSet()

    fun normalize(order: List<String>): List<String> =
        (order.filter { it in allowed } + defaultOrder).distinct()

    /** Move one known action by a signed number of slots; hidden actions retain their place. */
    fun move(order: List<String>, id: String, delta: Int): List<String> {
        val normalized = normalize(order)
        val from = normalized.indexOf(id)
        if (from < 0 || delta == 0) return normalized
        val to = (from + delta).coerceIn(0, normalized.lastIndex)
        if (to == from) return normalized
        return normalized.toMutableList().also { list ->
            val moved = list.removeAt(from)
            list.add(to, moved)
        }
    }
}

object ShelfSettings {

    private class Num(val key: String, val def: Float, val read: () -> Float, val write: (Float) -> Unit, val stored: Boolean)
    private class Col(val key: String, val def: Int, val read: () -> Int, val write: (Int) -> Unit)
    private class Flag(val key: String, val def: Boolean, val read: () -> Boolean, val write: (Boolean) -> Unit, val stored: Boolean)
    private class Txt(val key: String, val def: String, val read: () -> String, val write: (String) -> Unit, val stored: Boolean)

    private val nums = ArrayList<Num>()
    private val cols = ArrayList<Col>()
    private val flags = ArrayList<Flag>()
    private val txts = ArrayList<Txt>()

    private var prefs: SharedPreferences? = null
    private var density: Float = 1f
    private val ver = MutableStateFlow(0)
    val changes: StateFlow<Int> = ver.asStateFlow()

    private var appIconKey: String = "shelf"
    private var tileIconKey: String = "shelf"
    private var visualPresetKey: String = "classic"

    private val defaultMenuOrder = ShelfMenuOrderPolicy.defaultOrder
    private val menuActionIds = defaultMenuOrder.toSet()

    // قيم افتراضية من ShelfStyle نفسه (قبل أي تحميل)
    private fun n(key: String, read: () -> Float, write: (Float) -> Unit) {
        nums.add(Num(key, read(), read, write, true))
    }

    // قيمة مشتقة: بتتحفظ من خلال لون تاني
    private fun nv(key: String, read: () -> Float, write: (Float) -> Unit) {
        nums.add(Num(key, read(), read, write, false))
    }

    private fun nb(key: String, def: Float, read: () -> Float, write: (Float) -> Unit) {
        nums.add(Num(key, def, read, write, false))
    }

    private fun c(key: String, read: () -> Int, write: (Int) -> Unit) {
        cols.add(Col(key, read(), read, write))
    }

    private fun f(key: String, read: () -> Boolean, write: (Boolean) -> Unit) {
        flags.add(Flag(key, read(), read, write, true))
    }

    private fun fb(key: String, def: Boolean, read: () -> Boolean, write: (Boolean) -> Unit) {
        flags.add(Flag(key, def, read, write, false))
    }

    private fun t(key: String, read: () -> String, write: (String) -> Unit) {
        txts.add(Txt(key, read(), read, write, true))
    }

    private fun tb(key: String, def: String, read: () -> String, write: (String) -> Unit) {
        txts.add(Txt(key, def, read, write, false))
    }

    init {
        // ---- أرقام (ShelfStyle) ----
        n("cardFillAlpha", { ShelfStyle.cardFillAlpha.toFloat() }, { ShelfStyle.cardFillAlpha = it.toInt() })
        n("cardStrokeAlpha", { ShelfStyle.cardStrokeAlpha.toFloat() }, { ShelfStyle.cardStrokeAlpha = it.toInt() })
        n("cardGradientEndAlpha", { ShelfStyle.cardGradientEndAlpha.toFloat() }, { ShelfStyle.cardGradientEndAlpha = it.toInt() })
        n("cornerDp", { ShelfStyle.cornerDp }, { ShelfStyle.cornerDp = it })
        n("cardCornerDp", { ShelfStyle.cardCornerDp }, { ShelfStyle.cardCornerDp = it })
        n("blurRadiusDp", { ShelfStyle.blurRadiusDp }, { ShelfStyle.blurRadiusDp = it })
        n("closedWidthDp", { ShelfStyle.closedWidthDp }, { ShelfStyle.closedWidthDp = it })
        n("closedHeightDp", { ShelfStyle.closedHeightDp }, { ShelfStyle.closedHeightDp = it })
        n("freeClosedSquareDp", { ShelfStyle.freeClosedSquareDp }, { ShelfStyle.freeClosedSquareDp = it })
        n("menuWidthDp", { ShelfStyle.menuWidthDp }, { ShelfStyle.menuWidthDp = it })
        n("dropZoneSquareDp", { ShelfStyle.dropZoneSquareDp }, { ShelfStyle.dropZoneSquareDp = it })
        n("floatingDepthDp", { ShelfStyle.floatingDepthDp }, { ShelfStyle.floatingDepthDp = it.coerceIn(0f, 20f) })
        n("floatingCornerExtraDp", { ShelfStyle.floatingCornerExtraDp }, { ShelfStyle.floatingCornerExtraDp = it.coerceIn(0f, 12f) })
        n("expandedWidthDp", { ShelfStyle.expandedWidthDp }, { ShelfStyle.expandedWidthDp = it })
        n("expandedHeightDp", { ShelfStyle.expandedHeightDp }, { ShelfStyle.expandedHeightDp = it })
        n("peekHeightDp", { ShelfStyle.peekHeightDp }, { ShelfStyle.peekHeightDp = it })
        n("dropZoneWidthDp", { ShelfStyle.dropZoneWidthDp }, { ShelfStyle.dropZoneWidthDp = it })
        n("dropZoneHeightDp", { ShelfStyle.dropZoneHeightDp }, { ShelfStyle.dropZoneHeightDp = it })
        n("snapThresholdDp", { ShelfStyle.snapThresholdDp }, { ShelfStyle.snapThresholdDp = it })
        n("swipeThreshold", { ShelfStyle.swipeThreshold }, { ShelfStyle.swipeThreshold = it })
        n("throwMinSpeedDp", { ShelfStyle.throwMinSpeedDp }, { ShelfStyle.throwMinSpeedDp = it })
        n("pastedAlpha", { ShelfStyle.pastedAlpha }, { ShelfStyle.pastedAlpha = it })
        n("previewChars", { ShelfStyle.previewChars.toFloat() }, { ShelfStyle.previewChars = it.toInt() })
        n("textScale", { ShelfStyle.textScale }, { ShelfStyle.textScale = it })
        n("autoCloseSec", { ShelfStyle.autoCloseMs / 1000f }, { ShelfStyle.autoCloseMs = (it * 1000f).toLong() })
        n("otpTtlSec", { ShelfStyle.otpTtlMs / 1000f }, { ShelfStyle.otpTtlMs = (it * 1000f).toLong() })
        nv(
            "panelAlpha",
            { Color.alpha(ShelfStyle.panelColor) / 255f },
            {
                val alpha = (it * 255f).toInt().coerceIn(0, 255)
                ShelfStyle.panelColor = withAlpha(ShelfStyle.panelColor, alpha)
                ShelfStyle.panelTop = withAlpha(ShelfStyle.panelTop, alpha)
                ShelfStyle.panelBottom = withAlpha(ShelfStyle.panelBottom, alpha)
            }
        )
        n("idleOpacity", { ShelfStyle.idleOpacity }, { ShelfStyle.idleOpacity = it.coerceIn(0.05f, 1f) })
        n("openOpacity", { ShelfStyle.openOpacity }, { ShelfStyle.openOpacity = it.coerceIn(0.10f, 1f) })

        // ---- أرقام (ShelfBehavior) ----
        nb("groupWindowSec", 120f, { ShelfBehavior.groupWindowSec.toFloat() }, { ShelfBehavior.groupWindowSec = it.toInt() })
        nb("manualIdleMin", 30f, { ShelfBehavior.manualIdleMin.toFloat() }, { ShelfBehavior.manualIdleMin = it.toInt() })
        nb("peekMs", 2500f, { ShelfBehavior.peekMs.toFloat() }, { ShelfBehavior.peekMs = it.toInt() })
        nb("idleDriftSec", 8f, { ShelfBehavior.idleDriftSec.toFloat() }, { ShelfBehavior.idleDriftSec = it.toInt() })

        // ---- ألوان ----
        c("panelColor", { ShelfStyle.panelColor }, { ShelfStyle.panelColor = it })
        c("panelStroke", { ShelfStyle.panelStroke }, { ShelfStyle.panelStroke = it })
        c("handleColor", { ShelfStyle.handleColor }, { ShelfStyle.handleColor = it })
        c("cardFillColor", { ShelfStyle.cardFillColor }, { ShelfStyle.cardFillColor = it })
        c("cardStrokeColor", { ShelfStyle.cardStrokeColor }, { ShelfStyle.cardStrokeColor = it })
        c("accent", { ShelfStyle.accent }, { ShelfStyle.accent = it })
        c("textColor", { ShelfStyle.textColor }, { ShelfStyle.textColor = it })
        c("subTextColor", { ShelfStyle.subTextColor }, { ShelfStyle.subTextColor = it })
        c("metaColor", { ShelfStyle.metaColor }, { ShelfStyle.metaColor = it })
        c("menuColor", { ShelfStyle.menuColor }, { ShelfStyle.menuColor = it })
        c("deleteColorStart", { ShelfStyle.deleteColorStart }, { ShelfStyle.deleteColorStart = it })
        c("deleteColorEnd", { ShelfStyle.deleteColorEnd }, { ShelfStyle.deleteColorEnd = it })
        c("neutralColor", { ShelfStyle.neutralColor }, { ShelfStyle.neutralColor = it })
        c("imageColor", { ShelfStyle.imageColor }, { ShelfStyle.imageColor = it })

        // ---- مفاتيح (ShelfStyle) ----
        f("panelGradient", { ShelfStyle.panelGradient }, { ShelfStyle.panelGradient = it })
        f("cardGradient", { ShelfStyle.cardGradient }, { ShelfStyle.cardGradient = it })
        f("cardTintByKind", { ShelfStyle.cardTintByKind }, { ShelfStyle.cardTintByKind = it })
        f("rotateTextColors", { ShelfStyle.rotateTextColors }, { ShelfStyle.rotateTextColors = it })
        f("boldText", { ShelfStyle.boldText }, { ShelfStyle.boldText = it })
        f("cardNamingEnabled", { ShelfStyle.cardNamingEnabled }, { ShelfStyle.cardNamingEnabled = it })
        f("blurEnabled", { ShelfStyle.blurEnabled }, { ShelfStyle.blurEnabled = it })
        f("freeClosedSquareEnabled", { ShelfStyle.freeClosedSquareEnabled }, { ShelfStyle.freeClosedSquareEnabled = it })
        f("floating3dEnabled", { ShelfStyle.floating3dEnabled }, { ShelfStyle.floating3dEnabled = it })
        f("floating3dShelfEnabled", { ShelfStyle.floating3dShelfEnabled }, { ShelfStyle.floating3dShelfEnabled = it })
        f("floating3dGroupsEnabled", { ShelfStyle.floating3dGroupsEnabled }, { ShelfStyle.floating3dGroupsEnabled = it })
        f("dropZoneSquareEnabled", { ShelfStyle.dropZoneSquareEnabled }, { ShelfStyle.dropZoneSquareEnabled = it })
        f("dragWakesShelf", { ShelfStyle.dragWakesShelf }, { ShelfStyle.dragWakesShelf = it })
        f("throwEnabled", { ShelfStyle.throwEnabled }, { ShelfStyle.throwEnabled = it })
        f("debug", { ShelfStyle.debug }, { ShelfStyle.debug = it })

        // ---- مفاتيح (ShelfBehavior) ----
        fb("autoGroup", true, { ShelfBehavior.autoGroup }, { ShelfBehavior.autoGroup = it })
        fb("groupSameApp", true, { ShelfBehavior.groupSameApp }, { ShelfBehavior.groupSameApp = it })
        fb("groupCodeFile", true, { ShelfBehavior.groupCodeFile }, { ShelfBehavior.groupCodeFile = it })
        fb("groupAutoName", true, { ShelfBehavior.groupAutoName }, { ShelfBehavior.groupAutoName = it })
        fb("dragToGroup", true, { ShelfBehavior.dragToGroup }, { ShelfBehavior.dragToGroup = it })
        fb("groupsStartCollapsed", true, { ShelfBehavior.groupsStartCollapsed }, { ShelfBehavior.groupsStartCollapsed = it })
        fb("pasteDim", true, { ShelfBehavior.pasteDim }, { ShelfBehavior.pasteDim = it })
        fb("autoRemoveAfterPaste", false, { ShelfBehavior.autoRemoveAfterPaste }, { ShelfBehavior.autoRemoveAfterPaste = it })
        fb("sortUnpastedFirst", false, { ShelfBehavior.sortUnpastedFirst }, { ShelfBehavior.sortUnpastedFirst = it })
        fb("idleDrift", true, { ShelfBehavior.idleDrift }, { ShelfBehavior.idleDrift = it })
        fb("autoCapture", true, { ShelfBehavior.autoCapture }, { ShelfBehavior.autoCapture = it })
        fb("ignoreSensitive", true, { ShelfBehavior.ignoreSensitive }, { ShelfBehavior.ignoreSensitive = it })
        fb("otpAutoDelete", true, { ShelfBehavior.otpAutoDelete }, { ShelfBehavior.otpAutoDelete = it })

        // ---- نصوص ----
        t("throwAction", { ShelfStyle.throwAction }, { ShelfStyle.throwAction = it })
        t("fontFamily", { ShelfStyle.fontFamily }, { ShelfStyle.fontFamily = it })
        tb("openOnCopy", ShelfBehavior.OPEN_PEEK, { ShelfBehavior.openOnCopy }, { ShelfBehavior.openOnCopy = it })
    }

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        val app = ctx.applicationContext
        density = app.resources.displayMetrics.density
        ShelfBehavior.init(app)
        prefs = app.getSharedPreferences("hubsync_style", Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        val p = prefs ?: return
        for (e in nums) if (e.stored && p.contains(e.key)) e.write(p.getFloat(e.key, e.def))
        for (e in cols) if (p.contains(e.key)) e.write(p.getInt(e.key, e.def))
        for (e in flags) if (e.stored && p.contains(e.key)) e.write(p.getBoolean(e.key, e.def))
        for (e in txts) if (e.stored && p.contains(e.key)) e.write(p.getString(e.key, e.def) ?: e.def)

        // Migrate only the untouched legacy default edge grip. Preserve custom sizes and
        // keep the saved tile center stable when the compact grip dimensions change.
        if (p.contains("closedWidthDp") && p.contains("closedHeightDp") &&
            p.getFloat("closedWidthDp", 24f) == 24f && p.getFloat("closedHeightDp", 150f) == 150f
        ) {
            ShelfStyle.closedWidthDp = 38f
            ShelfStyle.closedHeightDp = 82f
            ShelfBehavior.loadPosition()?.let { saved ->
                val dx = if (!saved.snapL && !saved.snapR) ((24f - 38f) * density / 2f).toInt() else 0
                val dy = if (!saved.snapT && !saved.snapB) ((150f - 82f) * density / 2f).toInt() else 0
                ShelfBehavior.savePosition(
                    saved.x + dx, saved.y + dy,
                    saved.snapL, saved.snapR, saved.snapT, saved.snapB
                )
            }
            p.edit().putFloat("closedWidthDp", 38f).putFloat("closedHeightDp", 82f).apply()
        }

        appIconKey = p.getString("appIcon", "shelf") ?: "shelf"
        // One-time migration: restore the original shelf-mark launcher icon for existing installs.
        // Keep later user-selected icon preferences intact after this migration.
        if (!p.getBoolean("shelfLauncherMarkRestoredV1", false)) {
            appIconKey = "shelf"
            p.edit()
                .putString("appIcon", "shelf")
                .putBoolean("shelfLauncherMarkRestoredV1", true)
                .apply()
        }
        tileIconKey = p.getString("tileIcon", "shelf") ?: "shelf"
        visualPresetKey = p.getString("visualPreset", "classic") ?: "classic"

        // Stage-4 presets Frost/Professional shipped with nearly opaque card fills.
        // Migrate only those unmistakable legacy defaults; preserve ordinary custom values.
        val legacyOpaquePreset = visualPresetKey in setOf("frost", "professional")
        if (legacyOpaquePreset && ShelfStyle.cardFillAlpha >= 0x80) {
            ShelfStyle.cardFillAlpha = 0x30
            ShelfStyle.cardGradient = false
            ShelfStyle.cardTintByKind = false
            ShelfStyle.rotateTextColors = false
            persistAll()
        }
    }

    private fun persistAll() {
        val ed = prefs?.edit() ?: return
        for (e in nums) if (e.stored) ed.putFloat(e.key, e.read())
        for (e in cols) ed.putInt(e.key, e.read())
        for (e in flags) if (e.stored) ed.putBoolean(e.key, e.read())
        for (e in txts) if (e.stored) ed.putString(e.key, e.read())
        ed.putString("appIcon", appIconKey)
        ed.putString("tileIcon", tileIconKey)
        ed.putString("visualPreset", visualPresetKey)
        ed.apply()
    }

    private fun bump() {
        ver.value = ver.value + 1
    }

    fun notifyChanged() = bump()

    // ---------- إعدادات القائمة ورأس الرف ----------
    fun menuOrder(): List<String> {
        val saved = prefs?.getString("shelf_menu_order", null)
            ?.split(',')?.map { it.trim() }?.filter { it in menuActionIds }
            ?: emptyList()
        return ShelfMenuOrderPolicy.normalize(saved)
    }

    fun setMenuOrder(order: List<String>) {
        val normalized = ShelfMenuOrderPolicy.normalize(order)
        prefs?.edit()?.putString("shelf_menu_order", normalized.joinToString(","))?.apply()
        bump()
    }

    fun menuVisible(): Boolean = prefs?.getBoolean("shelf_menu_visible", true) ?: true
    fun setMenuVisible(visible: Boolean) {
        prefs?.edit()?.putBoolean("shelf_menu_visible", visible)?.apply()
        bump()
    }

    fun menuActionVisible(id: String): Boolean =
        if (id !in menuActionIds) false else prefs?.getBoolean("shelf_menu_action_$id", true) ?: true

    fun setMenuActionVisible(id: String, visible: Boolean) {
        if (id !in menuActionIds) return
        prefs?.edit()?.putBoolean("shelf_menu_action_$id", visible)?.apply()
        bump()
    }

    fun menuSearchVisible(): Boolean = prefs?.getBoolean("shelf_menu_search_visible", true) ?: true
    fun setMenuSearchVisible(visible: Boolean) {
        prefs?.edit()?.putBoolean("shelf_menu_search_visible", visible)?.apply()
        bump()
    }

    fun quickNoteVisible(): Boolean = prefs?.getBoolean("shelf_quick_note_visible", true) ?: true
    fun setQuickNoteVisible(visible: Boolean) {
        prefs?.edit()?.putBoolean("shelf_quick_note_visible", visible)?.apply()
        bump()
    }

    fun headerControlVisible(id: String): Boolean = when (id) {
        "settings" -> true // recovery route is intentionally never hideable
        "groups", "notes", "close" -> prefs?.getBoolean("shelf_header_$id", true) ?: true
        else -> false
    }

    fun setHeaderControlVisible(id: String, visible: Boolean) {
        if (id !in setOf("groups", "notes", "close")) return
        prefs?.edit()?.putBoolean("shelf_header_$id", visible)?.apply()
        bump()
    }

    fun viewFilterVisible(id: String): Boolean {
        if (id == "all") return true
        if (id !in setOf("text", "links", "codes", "images", "pinned")) return false
        return prefs?.getBoolean("shelf_view_filter_$id", true) ?: true
    }

    fun setViewFilterVisible(id: String, visible: Boolean) {
        if (id !in setOf("text", "links", "codes", "images", "pinned")) return
        prefs?.edit()?.putBoolean("shelf_view_filter_$id", visible)?.apply()
        bump()
    }

    fun resetMenuDefaults() {
        val ed = prefs?.edit() ?: return
        ed.remove("shelf_menu_order")
        ed.remove("shelf_menu_visible")
        ed.remove("shelf_menu_search_visible")
        ed.remove("shelf_quick_note_visible")
        for (id in menuActionIds) ed.remove("shelf_menu_action_$id")
        for (id in listOf("groups", "notes", "close")) ed.remove("shelf_header_$id")
        for (id in listOf("text", "links", "codes", "images", "pinned")) ed.remove("shelf_view_filter_$id")
        ed.apply()
        bump()
    }

    // ---------- قراءة ----------
    fun num(key: String): Float {
        val e = nums.firstOrNull { it.key == key } ?: return 0f
        return e.read()
    }

    fun col(key: String): Int {
        val e = cols.firstOrNull { it.key == key } ?: return 0
        return e.read()
    }

    fun flag(key: String): Boolean {
        val e = flags.firstOrNull { it.key == key } ?: return false
        return e.read()
    }

    fun txt(key: String): String {
        val e = txts.firstOrNull { it.key == key } ?: return ""
        return e.read()
    }

    // ---------- كتابة ----------
    /** Update a slider-backed value immediately for the live shelf preview without disk I/O. */
    fun setNumPreview(key: String, v: Float) {
        val e = nums.firstOrNull { it.key == key } ?: return
        e.write(v)
        bump()
    }

    /** Persist the last preview value when the user releases the slider. */
    fun setNum(key: String, v: Float) {
        val e = nums.firstOrNull { it.key == key } ?: return
        e.write(v)
        persistAll()
        bump()
    }

    fun setCol(key: String, v: Int) {
        val e = cols.firstOrNull { it.key == key } ?: return
        e.write(v)
        persistAll()
        bump()
    }

    fun setFlag(key: String, v: Boolean) {
        val e = flags.firstOrNull { it.key == key } ?: return
        e.write(v)
        persistAll()
        bump()
    }

    fun setTxt(key: String, v: String) {
        val e = txts.firstOrNull { it.key == key } ?: return
        e.write(v)
        persistAll()
        bump()
    }

    // ---------- ثيمات جاهزة ----------
    fun applyPreset(name: String) {
        visualPresetKey = when (name.lowercase()) {
            "glass", "ocean" -> "ocean"
            "amoled", "graphite" -> "graphite"
            "day" -> "day"
            "professional" -> "professional"
            "aurora" -> "aurora"
            "frost" -> "frost"
            "emerald" -> "emerald"
            else -> "classic"
        }
        ShelfStyle.applyPreset(name)
        persistAll()
        bump()
    }

    fun selectedPreset(): String = visualPresetKey

    fun reset() {
        for (e in nums) e.write(e.def)
        for (e in cols) e.write(e.def)
        for (e in flags) e.write(e.def)
        for (e in txts) e.write(e.def)
        appIconKey = "shelf"
        tileIconKey = "shelf"
        visualPresetKey = "classic"
        prefs?.edit()?.clear()?.apply()
        bump()
    }

    // ---------- الأيقونات المختارة ----------
    fun appIcon(): String = appIconKey

    fun setAppIcon(k: String) {
        appIconKey = k
        persistAll()
        bump()
    }

    fun tileIcon(): String = tileIconKey

    fun setTileIcon(k: String) {
        tileIconKey = k
        persistAll()
        bump()
    }

    // ---------- نسخ احتياطي (JSON) ----------
    fun exportJson(): String {
        val o = JSONObject()
        o.put("hubsync", 1)
        for (e in nums) o.put(e.key, e.read().toDouble())
        for (e in cols) o.put(e.key, e.read())
        for (e in flags) o.put(e.key, e.read())
        for (e in txts) o.put(e.key, e.read())
        o.put("appIcon", appIconKey)
        o.put("tileIcon", tileIconKey)
        o.put("visualPreset", visualPresetKey)
        val priv = JSONObject()
        priv.put("mode", PrivacyPolicy.mode())
        priv.put("blocked", JSONArray(PrivacyPolicy.blockedApps().toList()))
        priv.put("allowed", JSONArray(PrivacyPolicy.allowedApps().toList()))
        priv.put("wipeDays", PrivacyPolicy.autoWipeDays())
        o.put("privacy", priv)
        return o.toString(2)
    }

    fun importJson(text: String): Boolean {
        try {
            val o = JSONObject(text.trim())
            val schema = o.opt("hubsync") as? Number ?: return false
            if (schema.toInt() != 1 || schema.toDouble() != 1.0) return false

            // Parse and validate the complete payload before changing any live setting.
            val stagedNums = ArrayList<Pair<Num, Float>>()
            for (e in nums) {
                if (!o.has(e.key)) continue
                val raw = o.get(e.key) as? Number ?: return false
                val value = raw.toDouble()
                if (!value.isFinite()) return false
                val asFloat = value.toFloat()
                if (!asFloat.isFinite()) return false
                stagedNums += e to asFloat
            }

            val stagedCols = ArrayList<Pair<Col, Int>>()
            for (e in cols) {
                if (!o.has(e.key)) continue
                val raw = o.get(e.key) as? Number ?: return false
                val value = raw.toDouble()
                if (!value.isFinite() || value % 1.0 != 0.0 ||
                    value < Int.MIN_VALUE.toDouble() || value > Int.MAX_VALUE.toDouble()
                ) return false
                stagedCols += e to value.toInt()
            }

            val stagedFlags = ArrayList<Pair<Flag, Boolean>>()
            for (e in flags) {
                if (!o.has(e.key)) continue
                val value = o.get(e.key) as? Boolean ?: return false
                stagedFlags += e to value
            }

            val stagedTexts = ArrayList<Pair<Txt, String>>()
            for (e in txts) {
                if (!o.has(e.key)) continue
                val value = o.get(e.key) as? String ?: return false
                if (value.length > 256) return false
                val valid = when (e.key) {
                    "fontFamily" -> value in setOf("", "sans-serif", "sans-serif-condensed", "serif", "monospace", "casual", "cursive")
                    "throwAction" -> value in setOf("hide", "collapse")
                    "openOnCopy" -> value in setOf(ShelfBehavior.OPEN_PEEK, ShelfBehavior.OPEN_FULL, ShelfBehavior.OPEN_PULSE)
                    else -> true
                }
                if (!valid) return false
                stagedTexts += e to value
            }

            val stagedAppIcon = if (o.has("appIcon")) {
                (o.get("appIcon") as? String)?.takeIf { value ->
                    IconOptions.apps.any { it.first == value }
                } ?: return false
            } else appIconKey

            val stagedTileIcon = if (o.has("tileIcon")) {
                (o.get("tileIcon") as? String)?.takeIf { value ->
                    IconOptions.tiles.any { it.first == value }
                } ?: return false
            } else tileIconKey

            val stagedPreset = if (o.has("visualPreset")) {
                (o.get("visualPreset") as? String)?.takeIf {
                    it in setOf("classic", "ocean", "graphite", "day", "professional", "aurora", "frost", "emerald")
                } ?: return false
            } else visualPresetKey

            data class StagedPrivacy(
                val mode: String,
                val blocked: Set<String>,
                val allowed: Set<String>,
                val wipeDays: Int
            )

            val stagedPrivacy = if (o.has("privacy")) {
                val priv = o.get("privacy") as? JSONObject ?: return false
                val mode = if (priv.has("mode")) {
                    (priv.get("mode") as? String)?.takeIf {
                        it == PrivacyPolicy.MODE_ALL || it == PrivacyPolicy.MODE_ALLOW_ONLY
                    } ?: return false
                } else PrivacyPolicy.MODE_ALL

                fun readPackageSet(key: String): Set<String>? {
                    val array = priv.optJSONArray(key) ?: return if (priv.has(key)) null else emptySet()
                    if (array.length() > 500) return null
                    val values = LinkedHashSet<String>()
                    for (i in 0 until array.length()) {
                        val value = array.get(i) as? String ?: return null
                        if (value.isBlank() || value.length > 255) return null
                        values += value
                    }
                    return values
                }

                val blocked = readPackageSet("blocked") ?: return false
                val allowed = readPackageSet("allowed") ?: return false
                val wipeDays = if (priv.has("wipeDays")) {
                    val raw = priv.get("wipeDays") as? Number ?: return false
                    val value = raw.toDouble()
                    if (!value.isFinite() || value % 1.0 != 0.0 ||
                        value !in setOf(0.0, 7.0, 30.0, 90.0)
                    ) return false
                    value.toInt()
                } else 0

                StagedPrivacy(mode, blocked, allowed, wipeDays)
            } else null

            // Commit only after every field and nested privacy value has passed validation.
            stagedNums.forEach { (entry, value) -> entry.write(value) }
            stagedCols.forEach { (entry, value) -> entry.write(value) }
            stagedFlags.forEach { (entry, value) -> entry.write(value) }
            stagedTexts.forEach { (entry, value) -> entry.write(value) }
            appIconKey = stagedAppIcon
            tileIconKey = stagedTileIcon
            visualPresetKey = stagedPreset

            stagedPrivacy?.let { privacy ->
                PrivacyPolicy.setMode(privacy.mode)
                PrivacyPolicy.setBlockedApps(privacy.blocked)
                PrivacyPolicy.setAllowedApps(privacy.allowed)
                PrivacyPolicy.setAutoWipeDays(privacy.wipeDays)
            }

            persistAll()
            bump()
            return true
        } catch (e: Exception) {
            return false
        }
    }
}

/** اختيار أيقونة التطبيق (عن طريق activity-alias) وأيقونة الـ Tile */
object IconOptions {

    // (المفتاح، الاسم، مورد الأيقونة)
    val apps: List<Triple<String, String, String>> = listOf(
        Triple("shelf", "الرف (الحالي)", "ic_hubsync"),
        Triple("hub", "هب أزرق", "ic_hub_blue"),
        Triple("aurora", "هب بنفسجي", "ic_hub_aurora"),
        Triple("clip", "حافظة", "ic_hub_clip")
    )

    val tiles: List<Triple<String, String, String>> = listOf(
        Triple("shelf", "الرف", "ic_tile_shelf"),
        Triple("hub", "هب", "ic_tile_hub"),
        Triple("clip", "حافظة", "ic_tile_clip")
    )

    private fun aliasName(key: String): String =
        "com.bfbai.superhub.Alias" + key.replaceFirstChar { it.uppercase() }

    fun applyApp(ctx: Context, key: String) {
        val pm = ctx.packageManager
        for (a in apps) {
            val state = if (a.first == key) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            try {
                pm.setComponentEnabledSetting(
                    ComponentName(ctx.packageName, aliasName(a.first)),
                    state,
                    PackageManager.DONT_KILL_APP
                )
            } catch (e: Exception) {
            }
        }
    }

    fun tileIcon(ctx: Context): Icon? {
        val key = ShelfSettings.tileIcon()
        val name = tiles.firstOrNull { it.first == key }?.third ?: "ic_tile_shelf"
        val id = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
        return if (id != 0) Icon.createWithResource(ctx, id) else null
    }
}
