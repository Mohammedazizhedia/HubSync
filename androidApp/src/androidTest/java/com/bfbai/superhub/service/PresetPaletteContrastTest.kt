package com.bfbai.superhub.service

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PresetPaletteContrastTest {
    @Test
    fun presetForegroundsMeetContrastTargetsOnRenderedSurfaces() {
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
                val palette = Palette.get(context)
                val surfaces = listOf(palette.bg, palette.card, palette.card2)
                for (surface in surfaces) {
                    assertTrue("$preset text contrast < 4.5", Palette.contrastRatio(palette.text, surface) >= 4.5)
                    assertTrue("$preset secondary text contrast < 4.5", Palette.contrastRatio(palette.sub, surface) >= 4.5)
                    assertTrue("$preset accent contrast < 3.0", Palette.contrastRatio(palette.accent, surface) >= 3.0)
                }
                assertTrue("$preset on-accent contrast < 4.5", Palette.contrastRatio(palette.onAccent, palette.accent) >= 4.5)
            }

            AppPrefs.themeMode = "day"
            ShelfStyle.applyPreset("day")
            val day = Palette.get(context)
            for (surface in listOf(day.bg, day.card, day.card2)) {
                assertTrue("day text contrast < 4.5", Palette.contrastRatio(day.text, surface) >= 4.5)
                assertTrue("day secondary text contrast < 4.5", Palette.contrastRatio(day.sub, surface) >= 4.5)
                assertTrue("day accent contrast < 3.0", Palette.contrastRatio(day.accent, surface) >= 3.0)
            }
            assertTrue("day on-accent contrast < 4.5", Palette.contrastRatio(day.onAccent, day.accent) >= 4.5)
        } finally {
            AppPrefs.themeMode = previousMode
            AppPrefs.darkStyle = previousDarkStyle
            ThemeEngine.ensure(context, force = true)
        }
    }
}
