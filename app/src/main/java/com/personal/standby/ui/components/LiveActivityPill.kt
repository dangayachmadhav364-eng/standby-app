package com.personal.standby.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.lumePressScale
import java.util.Locale

/**
 * Floating top-center iPhone StandBy-style Live Activity pill.
 * Shows either an active countdown timer (tap → Alarms/Timers overlay)
 * or a live Now Playing mini-waveform pill (tap → Media page).
 */
@Composable
fun LiveActivityPill(
    timerRemainingMs: Long?,
    isMediaPlaying: Boolean,
    mediaTitle: String,
    accentColor: Color,
    nightModeActive: Boolean,
    isOverheating: Boolean,
    onTapTimer: () -> Unit,
    onTapMedia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val showTimer = timerRemainingMs != null && timerRemainingMs > 0L
    val showMedia = !showTimer && isMediaPlaying
    val visible = showTimer || showMedia
    val reducedGlass = nightModeActive || isOverheating
    val animateWave = showMedia && !reducedGlass

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(LumeMotion.sheetFadeIn()) +
            scaleIn(initialScale = 0.86f, animationSpec = LumeMotion.sheetSpring()),
        exit = fadeOut(LumeMotion.sheetFadeOut()) +
            scaleOut(targetScale = 0.88f, animationSpec = LumeMotion.sheetFadeOut()),
        modifier = modifier
    ) {
        val haptic = LocalHapticFeedback.current
        val interaction = remember { MutableInteractionSource() }
        val shape = RoundedCornerShape(LumeRadius.Pill)

        LumeGlassSurface(
            modifier = Modifier
                .lumePressScale(interaction, pressedScale = 0.92f)
                .heightIn(min = 34.dp)
                .clip(shape)
                .clickable(interactionSource = interaction, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (showTimer) onTapTimer() else onTapMedia()
                },
            shape = shape,
            accentColor = accentColor,
            reducedTransparency = reducedGlass
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showTimer && timerRemainingMs != null) {
                    val totalSec = (timerRemainingMs / 1000L).coerceAtLeast(0L)
                    val h = totalSec / 3600L
                    val m = (totalSec % 3600L) / 60L
                    val s = totalSec % 60L
                    val label = if (h > 0L) {
                        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                    } else {
                        String.format(Locale.US, "%d:%02d", m, s)
                    }
                    Text(
                        text = "TIMER",
                        color = accentColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = label,
                        color = LumeColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                } else {
                    EqualizerWaveform(
                        color = accentColor,
                        animate = animateWave,
                        modifier = Modifier.size(width = 16.dp, height = 12.dp)
                    )
                    Text(
                        text = mediaTitle.ifBlank { "Playing" },
                        color = LumeColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerWaveform(
    color: Color,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val phaseState = if (animate) {
        val transition = rememberInfiniteTransition(label = "liveWave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
    } else {
        null
    }

    Canvas(modifier = modifier) {
        val phase = phaseState?.value ?: 0.7f
        val barCount = 4
        val gap = size.width * 0.14f
        val barW = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val wave = if (animate) {
                (0.32f + 0.68f * ((kotlin.math.sin(phase + i * 1.35f) + 1f) * 0.5f))
            } else {
                when (i) {
                    0 -> 0.52f
                    1 -> 0.88f
                    2 -> 0.64f
                    else -> 0.42f
                }
            }
            val barH = size.height * wave
            val x = i * (barW + gap)
            val y = (size.height - barH) * 0.5f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
            )
        }
    }
}
