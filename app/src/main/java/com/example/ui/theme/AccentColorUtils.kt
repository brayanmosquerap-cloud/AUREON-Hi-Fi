package com.example.ui.theme

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

@Immutable
data class AccentPreset(
    val id: String,
    val name: String,
    val argb: Int,
)

/**
 * Pure sRGB color utilities, preset accent palette, HSV conversions, HEX validation,
 * and WCAG contrast calculations for AUREON Hi-Fi chromatic customization.
 */
object AccentColorUtils {

    const val WHITE_CONTENT_ARGB: Int = 0xFFF7F7FA.toInt()
    const val BLACK_CONTENT_ARGB: Int = 0xFF0A0A0D.toInt()
    private const val DARK_SURFACE_ARGB: Int = 0xFF141416.toInt()

    val PresetAccentColors: List<AccentPreset> = listOf(
        AccentPreset("violet", "Violeta", 0xFF7955DC.toInt()),
        AccentPreset("electric_blue", "Azul eléctrico", 0xFF377CF5.toInt()),
        AccentPreset("turquoise", "Turquesa", 0xFF00B8B0.toInt()),
        AccentPreset("crimson", "Rojo carmesí", 0xFFD93150.toInt()),
        AccentPreset("emerald", "Verde esmeralda", 0xFF29B878.toInt()),
        AccentPreset("gold", "Dorado", 0xFFC9A457.toInt()),
        AccentPreset("orange", "Naranja", 0xFFED873A.toInt()),
        AccentPreset("white", "Blanco", 0xFFEEEEEE.toInt()),
        AccentPreset("pink", "Rosa", 0xFFE75B9D.toInt()),
        AccentPreset("glacier_blue", "Azul glaciar", 0xFF8CCDE8.toInt()),
        AccentPreset("lavender", "Lavanda", 0xFFAE9AD9.toInt()),
        AccentPreset("titanium_gray", "Gris titanio", 0xFF9299A4.toInt()),
    )

    fun isPresetColor(argb: Int): Boolean {
        val opaque = argb or 0xFF000000.toInt()
        return PresetAccentColors.any { it.argb == opaque }
    }

    /**
     * Safely parses a 6-digit hexadecimal sRGB color string with or without leading '#'.
     * Returns null for any malformed input without throwing.
     */
    fun parseHexColorArgb(rawInput: String): Int? {
        val cleaned = rawInput.trim().removePrefix("#")
        if (cleaned.length != 6) return null
        if (!cleaned.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val rgb = cleaned.toIntOrNull(16) ?: return null
        return (0xFF shl 24) or rgb
    }

    fun formatHexColor(argb: Int): String {
        val rgb = argb and 0x00FFFFFF
        return String.format("#%06X", rgb)
    }

    /**
     * Converts opaque sRGB ARGB into HSV (hue: 0..360, saturation: 0..1, value: 0..1).
     */
    fun argbToHsv(argb: Int): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f

        val maxVal = max(r, max(g, b))
        val minVal = min(r, min(g, b))
        val delta = maxVal - minVal

        val hue = when {
            delta == 0f -> 0f
            maxVal == r -> 60f * (((g - b) / delta) % 6f)
            maxVal == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val saturation = if (maxVal == 0f) 0f else delta / maxVal
        return Triple(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), maxVal.coerceIn(0f, 1f))
    }

    /**
     * Converts HSV (hue: 0..360, saturation: 0..1, value: 0..1) into opaque sRGB ARGB.
     */
    fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)

        val c = v * s
        val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
        val m = v - c

        val (rf, gf, bf) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((rf + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((gf + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((bf + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * WCAG 2.1 sRGB relative luminance in [0.0, 1.0].
     */
    fun relativeLuminance(argb: Int): Double {
        fun channel(c: Int): Double {
            val v = c / 255.0
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        val r = channel((argb shr 16) and 0xFF)
        val g = channel((argb shr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    fun contrastRatio(argbA: Int, argbB: Int): Double {
        val l1 = relativeLuminance(argbA)
        val l2 = relativeLuminance(argbB)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    /**
     * Selects crisp white or black foreground for optimal legibility over any selected accent color.
     */
    fun bestOnAccentContentArgb(accentArgb: Int): Int {
        val opaque = accentArgb or 0xFF000000.toInt()
        val contrastWithWhite = contrastRatio(opaque, WHITE_CONTENT_ARGB)
        val contrastWithBlack = contrastRatio(opaque, BLACK_CONTENT_ARGB)
        return if (contrastWithBlack > contrastWithWhite) BLACK_CONTENT_ARGB else WHITE_CONTENT_ARGB
    }

    /**
     * Ensures an accent color drawn directly on dark AMOLED surfaces (progress bar, active icons,
     * active text highlights) maintains strong visibility even if the user selects a very dark tone.
     */
    fun readableAccentOnDarkArgb(accentArgb: Int): Int {
        val opaque = accentArgb or 0xFF000000.toInt()
        if (contrastRatio(opaque, DARK_SURFACE_ARGB) >= 3.6) return opaque
        val (h, s, v) = argbToHsv(opaque)
        var liftedV = max(v, 0.52f)
        var liftedS = s
        var candidate = hsvToArgb(h, liftedS, liftedV)
        var attempts = 0
        while (contrastRatio(candidate, DARK_SURFACE_ARGB) < 3.6 && attempts < 10) {
            liftedV = (liftedV + 0.07f).coerceAtMost(0.95f)
            if (liftedV >= 0.90f) {
                liftedS = (liftedS * 0.88f).coerceAtLeast(0.15f)
            }
            candidate = hsvToArgb(h, liftedS, liftedV)
            attempts++
        }
        return candidate
    }
}
