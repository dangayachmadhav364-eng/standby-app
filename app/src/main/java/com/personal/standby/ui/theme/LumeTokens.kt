package com.personal.standby.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Shared spacing, radius, and touch-target tokens enforcing a single OLED visual system
 * across Settings, Bedside HUD, Widgets, and Overlays.
 */
object LumeSpace {
    val Xs = 4.dp
    val Sm = 8.dp
    val Md = 12.dp
    val Lg = 16.dp
    val Xl = 20.dp
    val Xxl = 24.dp
}

object LumeRadius {
    val Control = 11.dp
    val Chip = 14.dp
    val Tile = 16.dp
    val Card = 20.dp
    val Overlay = 24.dp
    val Pill = 999.dp
}

object LumeTouch {
    val MinTarget = 48.dp
    val CompactTarget = 44.dp
    val PillHeight = 46.dp
    val PrimaryCtaHeight = 54.dp
    val RowMinHeight = 52.dp
}
