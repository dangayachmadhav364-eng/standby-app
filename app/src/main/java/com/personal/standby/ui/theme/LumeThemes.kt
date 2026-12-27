package com.personal.standby.ui.theme

/**
 * Curated, OLED-safe multi-token bedside theme inspired by Astryx's 7-theme system.
 * Primary screen backgrounds remain true #000000 black; card/elevated tints are ultra-dark,
 * and every [textMutedArgb] meets WCAG 2.1 AA (>= 4.5:1) against #000000, [cardTintArgb],
 * and [elevatedTintArgb].
 */
data class LumeThemePreset(
    val id: String,
    val displayName: String,
    val accentArgb: Long,
    val cardTintArgb: Long,
    val elevatedTintArgb: Long,
    val textMutedArgb: Long,
    val description: String
)

object LumeThemes {

    val Presets: List<LumeThemePreset> = listOf(
        LumeThemePreset(
            id = "obsidian",
            displayName = "Obsidian",
            accentArgb = 0xFFFF5500L,
            cardTintArgb = 0xFF0E0E12L,
            elevatedTintArgb = 0xFF18181FL,
            textMutedArgb = 0xFF8E8E9EL,
            description = "True black & international orange"
        ),
        LumeThemePreset(
            id = "amber",
            displayName = "Amber",
            accentArgb = 0xFFFFB020L,
            cardTintArgb = 0xFF120E09L,
            elevatedTintArgb = 0xFF1D160EL,
            textMutedArgb = 0xFFA69884L,
            description = "Warm bedside amber glow"
        ),
        LumeThemePreset(
            id = "matcha",
            displayName = "Matcha",
            accentArgb = 0xFF30D158L,
            cardTintArgb = 0xFF09120CL,
            elevatedTintArgb = 0xFF111E15L,
            textMutedArgb = 0xFF87A290L,
            description = "Botanical emerald accent"
        ),
        LumeThemePreset(
            id = "slate",
            displayName = "Slate",
            accentArgb = 0xFF00D1FFL,
            cardTintArgb = 0xFF091015L,
            elevatedTintArgb = 0xFF111B23L,
            textMutedArgb = 0xFF899EABL,
            description = "Crisp telemetry cyan"
        ),
        LumeThemePreset(
            id = "crimson",
            displayName = "Crimson",
            accentArgb = 0xFFFF375FL,
            cardTintArgb = 0xFF130A0DL,
            elevatedTintArgb = 0xFF201116L,
            textMutedArgb = 0xFFA68B93L,
            description = "Low-glare night crimson"
        ),
        LumeThemePreset(
            id = "gold",
            displayName = "Horology Gold",
            accentArgb = 0xFFFFD60AL,
            cardTintArgb = 0xFF121009L,
            elevatedTintArgb = 0xFF1E1A0FL,
            textMutedArgb = 0xFFA69E82L,
            description = "Classic dress-watch gold"
        ),
        LumeThemePreset(
            id = "monochrome",
            displayName = "Mono",
            accentArgb = 0xFFF5F5F7L,
            cardTintArgb = 0xFF0D0D0EL,
            elevatedTintArgb = 0xFF171719L,
            textMutedArgb = 0xFF939399L,
            description = "Minimalist silver monochrome"
        )
    )

    fun findByAccent(argb: Long): LumeThemePreset? =
        Presets.firstOrNull { it.accentArgb == argb }
}
