// Built with BFB.AI
package com.bfbai.superhub.service

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color

/** إعدادات التطبيق العامة: اللغة ووضع الثيم (تلقائي/داكن/نهاري) والستايل الداكن */
object AppPrefs {
    private var p: SharedPreferences? = null

    @Synchronized
    fun init(ctx: Context) {
        if (p == null) p = ctx.applicationContext.getSharedPreferences("hubsync_app", Context.MODE_PRIVATE)
    }

    private fun s(k: String, d: String): String = p?.getString(k, d) ?: d
    private fun put(k: String, v: String) {
        p?.edit()?.putString(k, v)?.apply()
    }

    var lang: String
        get() = s("lang", "ar")
        set(v) = put("lang", v)

    var themeMode: String
        get() = s("theme_mode", "day")
        set(v) = put("theme_mode", v)

    var darkStyle: String
        get() = s("dark_style", "classic")
        set(v) = put("dark_style", v)

    var applied: String
        get() = s("applied", "")
        set(v) = put("applied", v)
}

object Lang {
    fun isAr(): Boolean = AppPrefs.lang != "en"
}

/** ترجمة خارج الواجهات (رسائل Toast وغيره) */
fun tr(ar: String, en: String): String = if (Lang.isAr()) ar else en

class Pal(
    val bg: Int,
    val card: Int,
    val card2: Int,
    val stroke: Int,
    val text: Int,
    val sub: Int,
    val accent: Int,
    val onAccent: Int,
    val danger: Int,
    val dark: Boolean
)

object ThemeEngine {

    fun init(ctx: Context) {
        AppPrefs.init(ctx)
        ShelfSettings.init(ctx)
        val n = presetName(ctx)
        // First launch: apply the resolved preset when no visual settings exist yet.
        // If an older install already has saved visual values, preserve those custom colors.
        if (AppPrefs.applied.isEmpty()) {
            val stylePrefs = ctx.applicationContext.getSharedPreferences("hubsync_style", Context.MODE_PRIVATE)
            val visualKeys = setOf(
                "visualPreset", "panelColor", "panelStroke", "handleColor",
                "cardFillColor", "cardStrokeColor", "accent", "textColor",
                "subTextColor", "metaColor", "menuColor", "deleteColorStart",
                "deleteColorEnd", "neutralColor", "imageColor", "cardFillAlpha",
                "cardStrokeAlpha", "cardGradientEndAlpha", "panelGradient",
                "cardGradient", "cardTintByKind", "rotateTextColors", "boldText",
                "blurEnabled", "fontFamily", "textScale", "panelAlpha"
            )
            val hasSavedVisualSettings = visualKeys.any(stylePrefs::contains)
            if (!hasSavedVisualSettings) ShelfSettings.applyPreset(n)
            AppPrefs.applied = n
        } else {
            ensure(ctx)
        }
    }

    fun systemDark(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun resolveDark(ctx: Context): Boolean = when (AppPrefs.themeMode) {
        "dark" -> true
        "day" -> false
        else -> systemDark(ctx)
    }

    fun presetName(ctx: Context): String = if (resolveDark(ctx)) AppPrefs.darkStyle else "day"

    // بيطبّق الثيم بس لو اتغيّر (يعني ألوانك المخصصة بتفضل طالما الثيم هو هو)
    fun ensure(ctx: Context, force: Boolean = false) {
        val n = presetName(ctx)
        if (force || AppPrefs.applied != n) {
            AppPrefs.applied = n
            ShelfSettings.applyPreset(n)
        }
    }
}

object Palette {

    private fun over(top: Int, under: Int): Int {
        val a = Color.alpha(top) / 255f
        val r = (Color.red(top) * a + Color.red(under) * (1 - a)).toInt()
        val g = (Color.green(top) * a + Color.green(under) * (1 - a)).toInt()
        val b = (Color.blue(top) * a + Color.blue(under) * (1 - a)).toInt()
        return Color.rgb(r, g, b)
    }

    fun luminance(c: Int): Float =
        (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f

    /** Composite a foreground color over its real surface before measuring readability. */
    fun composite(top: Int, under: Int): Int {
        val a = Color.alpha(top) / 255f
        val r = (Color.red(top) * a + Color.red(under) * (1f - a)).toInt()
        val g = (Color.green(top) * a + Color.green(under) * (1f - a)).toInt()
        val b = (Color.blue(top) * a + Color.blue(under) * (1f - a)).toInt()
        return Color.rgb(r, g, b)
    }

    private fun linearChannel(value: Int): Double {
        val channel = value / 255.0
        return if (channel <= 0.04045) channel / 12.92
        else Math.pow((channel + 0.055) / 1.055, 2.4)
    }

    /** WCAG relative luminance and contrast ratio, using opaque rendered colors. */
    fun contrastRatio(first: Int, second: Int): Double {
        fun relative(c: Int): Double =
            0.2126 * linearChannel(Color.red(c)) +
                0.7152 * linearChannel(Color.green(c)) +
                0.0722 * linearChannel(Color.blue(c))
        val a = relative(first)
        val b = relative(second)
        val lighter = maxOf(a, b)
        val darker = minOf(a, b)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun opaque(color: Int): Int =
        Color.rgb(Color.red(color), Color.green(color), Color.blue(color))

    /**
     * Preserve the requested foreground only when it remains readable on every
     * supplied surface. Otherwise choose the safer of dark ink and white.
     */
    fun readableForeground(
        surfaces: List<Int>,
        preferred: Int,
        minimumRatio: Double = 4.5
    ): Int {
        if (surfaces.isEmpty()) return opaque(preferred)
        val requested = opaque(preferred)
        if (surfaces.all { contrastRatio(requested, it) >= minimumRatio }) return requested

        val darkInk = Color.rgb(10, 23, 48)
        val white = Color.WHITE
        val darkWorst = surfaces.minOf { contrastRatio(darkInk, it) }
        val whiteWorst = surfaces.minOf { contrastRatio(white, it) }
        return if (darkWorst >= whiteWorst) darkInk else white
    }

    // ألوان الإعدادات والسجل مأخوذة من نفس ألوان الرف، فالمظهر موحّد
    fun get(ctx: Context): Pal {
        val dark = ThemeEngine.resolveDark(ctx)
        val pc = ShelfStyle.panelColor
        val bg = if (dark) Color.rgb(Color.red(pc), Color.green(pc), Color.blue(pc))
            else Color.parseColor("#F1F5F9")
        val cardA = maxOf(ShelfStyle.cardFillAlpha, 0x40)
        val card = over(withAlpha(ShelfStyle.cardFillColor, cardA), bg)
        val card2 = over(withAlpha(if (dark) Color.WHITE else Color.BLACK, 0x0C), card)
        val surfaces = listOf(bg, card, card2)
        val stroke = withAlpha(ShelfStyle.cardStrokeColor, maxOf(ShelfStyle.cardStrokeAlpha, 0x33))
        val accent = readableForeground(surfaces, ShelfStyle.accent, 3.0).let { opaque(it) }
        val text = readableForeground(surfaces, ShelfStyle.textColor, 4.5)
        val sub = readableForeground(surfaces, ShelfStyle.subTextColor, 4.5)
        val onAccent = readableForeground(listOf(accent), Color.WHITE, 4.5)
        val dangerPreferred = if (dark) Color.parseColor("#FF6B6B") else Color.parseColor("#D93036")
        val danger = readableForeground(surfaces, dangerPreferred, 3.0)
        return Pal(bg, card, card2, stroke, text, sub, accent, onAccent, danger, dark)
    }
}
