package com.example

import com.example.model.AppearancePreferences
import com.example.ui.theme.AccentColorUtils
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.GestureDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AccentColorUtilsTest {

    @Test
    fun presetPaletteContainsAllTwelveExactColors() {
        val expectedHexes = listOf(
            "#7955DC", // Violeta
            "#377CF5", // Azul eléctrico
            "#00B8B0", // Turquesa
            "#D93150", // Rojo carmesí
            "#29B878", // Verde esmeralda
            "#C9A457", // Dorado
            "#ED873A", // Naranja
            "#EEEEEE", // Blanco
            "#E75B9D", // Rosa
            "#8CCDE8", // Azul glaciar
            "#AE9AD9", // Lavanda
            "#9299A4", // Gris titanio
        )
        assertEquals(12, AccentColorUtils.PresetAccentColors.size)
        val actualHexes = AccentColorUtils.PresetAccentColors.map { AccentColorUtils.formatHexColor(it.argb) }
        assertEquals(expectedHexes, actualHexes)
        AccentColorUtils.PresetAccentColors.forEach { preset ->
            assertTrue(AccentColorUtils.isPresetColor(preset.argb))
        }
        assertFalse(AccentColorUtils.isPresetColor(0xFF123456.toInt()))
    }

    @Test
    fun hexParserValidatesSafelyWithoutThrowing() {
        assertEquals(0xFF7955DC.toInt(), AccentColorUtils.parseHexColorArgb("#7955DC"))
        assertEquals(0xFF7955DC.toInt(), AccentColorUtils.parseHexColorArgb("7955dc"))
        assertEquals(0xFF00B8B0.toInt(), AccentColorUtils.parseHexColorArgb("  #00b8b0  "))

        assertNull(AccentColorUtils.parseHexColorArgb(""))
        assertNull(AccentColorUtils.parseHexColorArgb("#12345"))
        assertNull(AccentColorUtils.parseHexColorArgb("#1234567"))
        assertNull(AccentColorUtils.parseHexColorArgb("#GGGGGG"))
        assertNull(AccentColorUtils.parseHexColorArgb("not-a-color"))
    }

    @Test
    fun hsvRoundTripPreservesPresetColors() {
        AccentColorUtils.PresetAccentColors.forEach { preset ->
            val (h, s, v) = AccentColorUtils.argbToHsv(preset.argb)
            val reconstructed = AccentColorUtils.hsvToArgb(h, s, v)

            val dr = abs(((preset.argb shr 16) and 0xFF) - ((reconstructed shr 16) and 0xFF))
            val dg = abs(((preset.argb shr 8) and 0xFF) - ((reconstructed shr 8) and 0xFF))
            val db = abs((preset.argb and 0xFF) - (reconstructed and 0xFF))
            assertTrue("Red mismatch for ${preset.name}", dr <= 1)
            assertTrue("Green mismatch for ${preset.name}", dg <= 1)
            assertTrue("Blue mismatch for ${preset.name}", db <= 1)
        }
    }

    @Test
    fun automaticContrastSelectsLegibleForegroundOnLightAndDarkPresets() {
        // Light presets must pick crisp black content
        assertEquals(AccentColorUtils.BLACK_CONTENT_ARGB, AccentColorUtils.bestOnAccentContentArgb(0xFFEEEEEE.toInt()))
        assertEquals(AccentColorUtils.BLACK_CONTENT_ARGB, AccentColorUtils.bestOnAccentContentArgb(0xFF8CCDE8.toInt()))
        assertEquals(AccentColorUtils.BLACK_CONTENT_ARGB, AccentColorUtils.bestOnAccentContentArgb(0xFFC9A457.toInt()))

        // Rich darker presets must pick crisp white content
        assertEquals(AccentColorUtils.WHITE_CONTENT_ARGB, AccentColorUtils.bestOnAccentContentArgb(0xFF7955DC.toInt()))
        assertEquals(AccentColorUtils.WHITE_CONTENT_ARGB, AccentColorUtils.bestOnAccentContentArgb(0xFFD93150.toInt()))

        // Every preset must achieve strong contrast >= 4.0 with its chosen foreground
        AccentColorUtils.PresetAccentColors.forEach { preset ->
            val fg = AccentColorUtils.bestOnAccentContentArgb(preset.argb)
            val ratio = AccentColorUtils.contrastRatio(preset.argb, fg)
            assertTrue("Low contrast $ratio for ${preset.name}", ratio >= 4.0)
        }
    }

    @Test
    fun readableAccentOnDarkLiftsVeryDarkCustomColors() {
        val veryDarkBlue = 0xFF0A1026.toInt()
        val lifted = AccentColorUtils.readableAccentOnDarkArgb(veryDarkBlue)
        val contrast = AccentColorUtils.contrastRatio(lifted, 0xFF141416.toInt())
        assertTrue("Expected contrast >= 3.6, got $contrast", contrast >= 3.6)

        // Bright preset remains completely unmodified
        val turquoise = 0xFF00B8B0.toInt()
        assertEquals(turquoise, AccentColorUtils.readableAccentOnDarkArgb(turquoise))
    }

    @Test
    fun appearanceDefaultsAndDesignTokensAreProtected() {
        val defaults = AppearancePreferences.Default
        assertTrue(defaults.amoledMode)
        assertTrue(defaults.dynamicColorsEnabled)
        assertEquals(0xFF7955DC.toInt(), defaults.manualAccentArgb)
        assertNotNull(defaults.sidebarPreferences)

        assertTrue(DesignTokens.AMBIENT_GLOW_INTENSITY in 0.1f..1.0f)
        assertEquals(1.0f, DesignTokens.COVER_SIZE_SCALE, 0.001f)
        assertEquals(1.0f, DesignTokens.TEXT_SCALE, 0.001f)
        assertTrue(GestureDefaults.HAPTIC_FEEDBACK_ENABLED)
        assertTrue(GestureDefaults.PINCH_ZOOM_ENABLED)
    }
}
