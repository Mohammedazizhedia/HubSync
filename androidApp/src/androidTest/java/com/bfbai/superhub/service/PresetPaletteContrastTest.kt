package com.bfbai.superhub.service

import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PresetPaletteContrastTest {
    private val possibleHostSurfaces = listOf(Color.BLACK, Color.WHITE)

    private fun renderedPanelSurfaces(): List<Int> {
        val layers = if (ShelfStyle.panelGradient) {
            listOf(ShelfStyle.panelTop, ShelfStyle.panelBottom)
        } else listOf(ShelfStyle.panelColor)
        return layers.flatMap { layer ->
            possibleHostSurfaces.map { host -> Palette.composite(layer, host) }
        }
    }

    private fun assertReadable(label: String, foreground: Int, surfaces: List<Int>, target: Double) {
        for (surface in surfaces) {
            assertTrue(
                "$label contrast < $target on #${Integer.toHexString(surface)}",
                Palette.contrastRatio(foreground, surface) >= target
            )
        }
    }

    private fun verifyPresetSurfaces(name: String) {
        val panelSurfaces = renderedPanelSurfaces()
        val panelText = Palette.readableForeground(panelSurfaces, ShelfStyle.textColor, 4.5)
        val panelMeta = Palette.readableForeground(panelSurfaces, ShelfStyle.subTextColor, 4.5)
        val panelAccent = Palette.readableForeground(panelSurfaces, ShelfStyle.accent, 3.0)
        assertReadable("$name panel text", panelText, panelSurfaces, 4.5)
        assertReadable("$name panel secondary text", panelMeta, panelSurfaces, 4.5)
        assertReadable("$name panel accent", panelAccent, panelSurfaces, 3.0)

        val cardFill = Color.argb(
            ShelfStyle.cardFillAlpha.coerceIn(0, 255),
            Color.red(ShelfStyle.cardFillColor),
            Color.green(ShelfStyle.cardFillColor),
            Color.blue(ShelfStyle.cardFillColor)
        )
        val topHighlight = Color.argb(0x18, 255, 255, 255)
        val lowerShade = Color.argb(0x22, 0, 0, 0)
        val cardSurfaces = panelSurfaces.flatMap { surface ->
            listOf(
                Palette.composite(topHighlight, Palette.composite(cardFill, surface)),
                Palette.composite(cardFill, surface),
                Palette.composite(lowerShade, Palette.composite(cardFill, surface))
            )
        }
        val cardText = Palette.readableForeground(cardSurfaces, ShelfStyle.textColor, 4.5)
        val cardMeta = Palette.readableForeground(cardSurfaces, ShelfStyle.subTextColor, 4.5)
        assertReadable("$name card text", cardText, cardSurfaces, 4.5)
        assertReadable("$name card secondary text", cardMeta, cardSurfaces, 4.5)

        val menuSurfaces = panelSurfaces.map { Palette.composite(ShelfStyle.menuColor, it) }
        val menuText = Palette.readableForeground(menuSurfaces, ShelfStyle.textColor, 4.5)
        assertReadable("$name menu text", menuText, menuSurfaces, 4.5)

        val groupStops = listOf(
            Color.argb(0x20, 255, 255, 255),
            Color.argb(0x32, 120, 155, 140),
            Color.argb(0x18, 120, 155, 140),
            Color.argb(0x18, 0, 0, 0)
        )
        val groupSurfaces = panelSurfaces.flatMap { surface ->
            groupStops.map { Palette.composite(it, surface) }
        }
        val groupText = Palette.readableForeground(groupSurfaces, ShelfStyle.textColor, 4.5)
        assertReadable("$name group text", groupText, groupSurfaces, 4.5)
    }

    @Test
    fun presetForegroundsMeetContrastTargetsOnTranslucentRenderedSurfaces() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ThemeEngine.init(context)
        val previousMode = AppPrefs.themeMode
        val previousDarkStyle = AppPrefs.darkStyle
        try {
            AppPrefs.themeMode = "dark"
            val presets = listOf("classic", "ocean", "graphite", "aurora", "frost", "emerald", "professional")
            for (preset in presets) {
                AppPrefs.darkStyle = preset
                ShelfStyle.applyPreset(preset)
                verifyPresetSurfaces(preset)
            }

            AppPrefs.themeMode = "day"
            ShelfStyle.applyPreset("day")
            verifyPresetSurfaces("day")
        } finally {
            AppPrefs.themeMode = previousMode
            AppPrefs.darkStyle = previousDarkStyle
            ThemeEngine.ensure(context, force = true)
        }
    }
}
