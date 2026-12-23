package com.personal.standby.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

object LumeColors {
    val Background = Color(0xFF000000)
    val CardSurface = Color(0xFF0E0E12)
    val CardBorder = Color(0xFF24242C)
    val ElevatedSurface = Color(0xFF18181F)
    val ElevatedBorder = Color(0xFF343440)
    val Divider = Color(0xFF1D1D25)
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF9A9AA6)
    val TextMuted = Color(0xFF787886)
    val NightCrimson = Color(0xFFD91E18)
    val NightMuted = Color(0xFF7A1411)
    val ReadyGreen = Color(0xFF30D158)
    val ReadyGreenBg = Color(0xFF13291A)
    val SetupAmber = Color(0xFFFF9F0A)
    val SetupAmberBg = Color(0xFF2E2210)
    val DarkInk = Color(0xFF0A0A0D)

    val AccentSwatches: List<Pair<String, Long>> = listOf(
        "International Orange" to 0xFFFF5500L,
        "Telemetry Cyan" to 0xFF00D1FFL,
        "Emerald" to 0xFF30D158L,
        "Horology Gold" to 0xFFFFD60AL,
        "Crimson" to 0xFFFF375FL,
        "Monochrome White" to 0xFFF5F5F7L
    )

    val PageLabels: List<String> = listOf("Clocks", "Widgets", "Media", "Photos")

    /**
     * Pure WCAG 2.1 relative luminance for 0xAARRGGBB long colors.
     */
    fun relativeLuminance(argb: Long): Double {
        fun lin(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)
    }

    /**
     * Exact WCAG crossover (~0.179) where #0A0A0D beats #FFFFFF for contrast (>= 4.5:1 across all swatches).
     */
    fun onAccentArgb(argb: Long): Long =
        if (relativeLuminance(argb) > 0.179) 0xFF0A0A0DL else 0xFFFFFFFFL

    fun onAccentColor(accent: Color): Color {
        val r = (accent.red * 255f).toInt().coerceIn(0, 255)
        val g = (accent.green * 255f).toInt().coerceIn(0, 255)
        val b = (accent.blue * 255f).toInt().coerceIn(0, 255)
        val argb = (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
        return Color(onAccentArgb(argb))
    }
}
