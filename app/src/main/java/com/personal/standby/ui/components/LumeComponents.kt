package com.personal.standby.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import kotlin.math.roundToInt

@Composable
fun lumeSwitchColors(accent: Color): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = LumeColors.onAccentColor(accent),
    checkedTrackColor = accent,
    uncheckedThumbColor = LumeColors.SwitchUncheckedThumb,
    uncheckedTrackColor = LumeColors.SwitchUncheckedTrack,
    uncheckedBorderColor = LumeColors.ElevatedBorder
)

@Composable
fun LumePrimaryPillButton(
    text: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = LumeTouch.PillHeight
) {
    val haptic = LocalHapticFeedback.current
    val onAccent = LumeColors.onAccentColor(accentColor)
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(LumeRadius.Pill)
    Box(
        modifier = modifier
            .lumePressScale(interactionSource, pressedScale = 0.94f)
            .height(height)
            .widthIn(min = 88.dp)
            .clip(shape)
            .background(accentColor)
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = LumeSpace.Xl),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = onAccent,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp
        )
    }
}

@Composable
fun LumeSecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = LumeColors.TextPrimary,
    borderColor: Color = LumeColors.ElevatedBorder,
    height: Dp = LumeTouch.PillHeight
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(LumeRadius.Pill)
    Box(
        modifier = modifier
            .lumePressScale(interactionSource, pressedScale = 0.95f)
            .height(height)
            .widthIn(min = 80.dp)
            .clip(shape)
            .background(LumeColors.ElevatedSurface)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = LumeSpace.Lg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun LumeDangerPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = LumeTouch.CompactTarget
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(LumeRadius.Pill)
    Box(
        modifier = modifier
            .lumePressScale(interactionSource, pressedScale = 0.94f)
            .height(height)
            .widthIn(min = 68.dp)
            .clip(shape)
            .background(LumeColors.DangerRedBg)
            .border(1.dp, LumeColors.DangerRed.copy(alpha = 0.65f), shape)
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = LumeSpace.Md),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = LumeColors.DangerRed,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun LumeSegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    accentColor: Color,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = LumeTouch.CompactTarget
) {
    if (labels.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val onAccent = LumeColors.onAccentColor(accentColor)
    val clampedIndex = selectedIndex.coerceIn(0, labels.lastIndex)
    // Read animatedIndexState.value strictly inside Modifier.layout placement to skip Composition
    val animatedIndexState = animateFloatAsState(
        targetValue = clampedIndex.toFloat(),
        animationSpec = LumeMotion.tabSpring(),
        label = "segmentedTabSlide"
    )
    val outerShape = RoundedCornerShape(LumeRadius.Chip)
    val pillShape = RoundedCornerShape(LumeRadius.Control)

    Box(
        modifier = modifier
            .height(height)
            .clip(outerShape)
            .background(LumeColors.ControlTrack)
            .border(1.dp, LumeColors.CardBorder, outerShape)
            .padding(all = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val tabWidth = (constraints.maxWidth / labels.size).coerceAtLeast(1)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = tabWidth, maxWidth = tabWidth)
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val x = (tabWidth * animatedIndexState.value).roundToInt()
                            .coerceIn(0, (constraints.maxWidth - tabWidth).coerceAtLeast(0))
                        placeable.placeRelative(x, 0)
                    }
                }
                .clip(pillShape)
                .background(accentColor)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            labels.forEachIndexed { idx, label ->
                val selected = idx == clampedIndex
                val interactionSource = remember(idx) { MutableInteractionSource() }
                val textColor by animateColorAsState(
                    targetValue = if (selected) onAccent else LumeColors.TextSecondary,
                    animationSpec = tween(durationMillis = 180, easing = LumeMotion.CrownEase),
                    label = "tabLabelColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .lumePressScale(interactionSource, pressedScale = 0.94f)
                        .clip(pillShape)
                        .clickable(interactionSource = interactionSource, indication = null) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(idx)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun LumeStatusBadge(
    text: String,
    fgColor: Color,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = fgColor,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        modifier = modifier
            .clip(RoundedCornerShape(LumeRadius.Pill))
            .background(bgColor)
            .border(1.dp, fgColor.copy(alpha = 0.7f), RoundedCornerShape(LumeRadius.Pill))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
fun LumeEmptyStateCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    framed: Boolean = true
) {
    val containerModifier = if (framed) {
        modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
            .clip(RoundedCornerShape(LumeRadius.Card))
            .background(LumeColors.CardSurface)
            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Card))
            .padding(LumeSpace.Xxl)
    } else {
        modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .padding(horizontal = LumeSpace.Sm, vertical = LumeSpace.Md)
    }
    Column(
        modifier = containerModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            color = accentColor,
            fontSize = 13.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = LumeColors.TextSecondary,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center
        )
    }
}
