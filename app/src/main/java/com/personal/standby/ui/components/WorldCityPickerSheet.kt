package com.personal.standby.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.faces.TimeFormatHelper
import com.personal.standby.ui.faces.WorldCity
import com.personal.standby.ui.faces.WorldMapMath
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-JVM helper for updating a 4-city world clock CSV without Android dependencies.
 */
object WorldCitySlotEditor {

    /**
     * Replaces the city at [slotIndex] in [currentCsv] with [newCode].
     * - If [slotIndex] is outside `0..3` or [newCode] is unknown, returns the normalized CSV unchanged.
     * - If [newCode] already occupies another slot, swaps the two positions so all 4 slots stay unique.
     */
    fun replaceCitySlot(currentCsv: String, slotIndex: Int, newCode: String): String {
        val resolved = WorldTimeCatalog.resolveCities(currentCsv).toMutableList()
        if (slotIndex !in resolved.indices) return WorldTimeCatalog.toCsv(resolved)
        val normalizedCode = newCode.trim().uppercase(Locale.US)
        val replacement = WorldTimeCatalog.ALL_CITIES.firstOrNull { it.code == normalizedCode }
            ?: return WorldTimeCatalog.toCsv(resolved)
        val existingIndex = resolved.indexOfFirst { it.code == replacement.code }
        if (existingIndex == slotIndex) {
            return WorldTimeCatalog.toCsv(resolved)
        }
        if (existingIndex >= 0) {
            val previous = resolved[slotIndex]
            resolved[slotIndex] = replacement
            resolved[existingIndex] = previous
        } else {
            resolved[slotIndex] = replacement
        }
        return WorldTimeCatalog.toCsv(resolved)
    }
}

private data class WorldCityRowModel(
    val city: WorldCity,
    val localTime: String,
    val dayShort: String,
    val utcOffset: String,
    val isDaylight: Boolean,
    val isCurrentSlot: Boolean,
    val otherSlotIndex: Int?
)

/**
 * OLED glass modal overlay for choosing a replacement world clock city for [slotIndex].
 *
 * Uses [LumeGlassSurface] with automatic reduced-transparency fallback to `#000000`
 * when [nightModeActive] or [isOverheating] is true, and respects `48.dp` minimum touch targets.
 *
 * Invokes [onSelectCity] when a city row is tapped (leaving dismissal policy to the caller, or
 * callers may dismiss inside [onSelectCity]). Tapping outside the sheet or tapping "Done" calls
 * [onDismiss].
 */
@Composable
fun WorldCityPickerSheet(
    slotIndex: Int,
    currentCsv: String,
    accentColor: Color,
    nightModeActive: Boolean,
    isOverheating: Boolean,
    onSelectCity: (slotIndex: Int, cityCode: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    use24Hour: Boolean = true,
    minuteEpoch: Long? = null
) {
    val locale = LocalLocale.current.platformLocale
    val haptic = LocalHapticFeedback.current
    val reducedTransparency = nightModeActive || isOverheating
    val effectiveAccent = if (nightModeActive) LumeColors.NightCrimson else accentColor
    val onAccent = LumeColors.onAccentColor(effectiveAccent)
    val nightDotColor = if (nightModeActive) LumeColors.NightMuted else Color(0xFF4A94FF)

    var liveMinuteEpoch by remember { mutableLongStateOf(System.currentTimeMillis() / 60_000L) }
    if (minuteEpoch == null) {
        LaunchedEffect(Unit) {
            while (true) {
                val nowMs = System.currentTimeMillis()
                liveMinuteEpoch = nowMs / 60_000L
                val delayMs = (60_000L - (nowMs % 60_000L)).coerceAtLeast(1_000L)
                delay(delayMs)
            }
        }
    }
    val activeMinuteEpoch = minuteEpoch ?: liveMinuteEpoch
    val epochMs = activeMinuteEpoch * 60_000L

    val safeSlotIndex = slotIndex.coerceIn(0, 3)
    val currentCities = remember(currentCsv) { WorldTimeCatalog.resolveCities(currentCsv) }
    val currentSlotCity = currentCities.getOrNull(safeSlotIndex)

    val cityRows = remember(currentCities, safeSlotIndex, activeMinuteEpoch, use24Hour, locale) {
        val date = Date(epochMs)
        WorldTimeCatalog.ALL_CITIES.map { city ->
            val tz = TimeZone.getTimeZone(city.timeZoneId)
            val dayFmt = SimpleDateFormat("EEE", locale).apply { timeZone = tz }
            val slotMatch = currentCities.indexOfFirst { it.code == city.code }
            WorldCityRowModel(
                city = city,
                localTime = TimeFormatHelper.formatShortTime(epochMs, use24Hour, tz),
                dayShort = dayFmt.format(date).uppercase(locale),
                utcOffset = WorldTimeCatalog.formatUtcOffset(tz, epochMs),
                isDaylight = WorldMapMath.isDaylight(city.lat, city.lon, epochMs),
                isCurrentSlot = slotMatch == safeSlotIndex,
                otherSlotIndex = if (slotMatch >= 0 && slotMatch != safeSlotIndex) slotMatch else null
            )
        }
    }

    val scrimAlpha = remember { Animatable(0f) }
    val sheetProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scrimAlpha.animateTo(1f, animationSpec = LumeMotion.sheetFadeIn()) }
        launch { sheetProgress.animateTo(1f, animationSpec = LumeMotion.sheetSpring()) }
    }

    val backdropInteraction = remember { MutableInteractionSource() }
    val cardInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = scrimAlpha.value.coerceIn(0f, 1f) }
            .background(LumeColors.ScrimOverlay)
            .clickable(
                interactionSource = backdropInteraction,
                indication = null,
                onClick = onDismiss
            )
            .padding(horizontal = LumeSpace.Lg, vertical = LumeSpace.Lg),
        contentAlignment = Alignment.Center
    ) {
        LumeGlassSurface(
            shape = RoundedCornerShape(LumeRadius.Overlay),
            accentColor = effectiveAccent,
            reducedTransparency = reducedTransparency,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .heightIn(max = 520.dp)
                .graphicsLayer {
                    val p = sheetProgress.value.coerceIn(0f, 1f)
                    alpha = p
                    val scale = 0.94f + 0.06f * p
                    scaleX = scale
                    scaleY = scale
                    translationY = (1f - p) * 24.dp.toPx()
                }
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = LumeSpace.Xl, vertical = LumeSpace.Lg),
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "WORLD CLOCK · SLOT ${safeSlotIndex + 1}",
                            color = effectiveAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (currentSlotCity != null) {
                                "Replace ${currentSlotCity.name}"
                            } else {
                                "Choose City"
                            },
                            color = LumeColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(LumeSpace.Md))
                    LumeSecondaryPillButton(
                        text = "Done",
                        onClick = onDismiss,
                        textColor = LumeColors.TextPrimary,
                        borderColor = if (nightModeActive) LumeColors.NightMuted else LumeColors.ElevatedBorder,
                        height = LumeTouch.MinTarget
                    )
                }

                // Scrollable city catalog
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm),
                    contentPadding = PaddingValues(bottom = LumeSpace.Xs)
                ) {
                    items(
                        items = cityRows,
                        key = { row -> row.city.code },
                        contentType = { "world_city_row" }
                    ) { row ->
                        WorldCityPickerRow(
                            row = row,
                            effectiveAccent = effectiveAccent,
                            onAccent = onAccent,
                            nightDotColor = nightDotColor,
                            nightModeActive = nightModeActive,
                            haptic = haptic,
                            onClick = { onSelectCity(safeSlotIndex, row.city.code) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorldCityPickerRow(
    row: WorldCityRowModel,
    effectiveAccent: Color,
    onAccent: Color,
    nightDotColor: Color,
    nightModeActive: Boolean,
    haptic: HapticFeedback,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(LumeRadius.Chip)
    val interaction = remember(row.city.code) { MutableInteractionSource() }
    val bgColor = when {
        row.isCurrentSlot -> LumeColors.SelectedSurface
        nightModeActive -> LumeColors.Background
        else -> LumeColors.CardSurface
    }
    val borderColor = when {
        row.isCurrentSlot -> effectiveAccent.copy(alpha = 0.85f)
        row.otherSlotIndex != null -> LumeColors.ElevatedBorder
        else -> LumeColors.CardBorder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lumePressScale(interaction, pressedScale = 0.97f)
            .heightIn(min = LumeTouch.RowMinHeight)
            .clip(shape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = LumeSpace.Lg, vertical = LumeSpace.Sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Md)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (row.isDaylight) effectiveAccent else nightDotColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
                ) {
                    Text(
                        text = row.city.code,
                        color = if (row.isCurrentSlot || row.isDaylight) effectiveAccent else LumeColors.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${row.dayShort} · ${row.utcOffset}",
                        color = LumeColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = row.city.name,
                    color = LumeColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = if (row.isCurrentSlot) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(LumeSpace.Sm))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            when {
                row.isCurrentSlot -> {
                    Text(
                        text = "ACTIVE",
                        color = onAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(LumeRadius.Pill))
                            .background(effectiveAccent)
                            .padding(horizontal = LumeSpace.Sm, vertical = LumeSpace.Xs)
                    )
                }
                row.otherSlotIndex != null -> {
                    Text(
                        text = "SWAP S${row.otherSlotIndex + 1}",
                        color = LumeColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(LumeRadius.Pill))
                            .background(LumeColors.ElevatedSurface)
                            .border(
                                width = 1.dp,
                                color = LumeColors.ElevatedBorder,
                                shape = RoundedCornerShape(LumeRadius.Pill)
                            )
                            .padding(horizontal = LumeSpace.Sm, vertical = LumeSpace.Xs)
                    )
                }
            }
            Text(
                text = row.localTime,
                color = LumeColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}
