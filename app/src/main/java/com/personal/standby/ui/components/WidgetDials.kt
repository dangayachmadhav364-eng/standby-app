package com.personal.standby.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val GAUGE_START_DEG = 135f
private const val GAUGE_SWEEP_DEG = 270f
private const val DEG_TO_RAD = PI / 180.0

private val TABULAR_NUMS = TextStyle(fontFeatureSettings = "tnum")

/**
 * Constrains a dial to the largest 1:1 square that fits inside the incoming bounds on both axes.
 * Avoids the overflow traps of `aspectRatio(1f)` in wide landscape or tall portrait slots with
 * zero subcomposition overhead (single-pass `Modifier.layout`).
 */
private fun Modifier.fitSquare(): Modifier = this.layout { measurable, constraints ->
    val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
    val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
    val side = if (maxW == Int.MAX_VALUE && maxH == Int.MAX_VALUE) {
        max(constraints.minWidth, constraints.minHeight)
    } else {
        min(maxW, maxH).coerceAtLeast(0)
    }
    val placeable = measurable.measure(Constraints.fixed(side, side))
    val layoutW = side.coerceIn(
        constraints.minWidth,
        if (constraints.hasBoundedWidth) constraints.maxWidth else side
    )
    val layoutH = side.coerceIn(
        constraints.minHeight,
        if (constraints.hasBoundedHeight) constraints.maxHeight else side
    )
    layout(layoutW, layoutH) {
        placeable.placeRelative((layoutW - side) / 2, (layoutH - side) / 2)
    }
}

private fun weatherArcColor(
    metric: WeatherDialMetric,
    fraction: Float,
    fallbackAccent: Color
): Color {
    val t = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
    return when (metric) {
        WeatherDialMetric.TEMP -> when {
            t < 0.35f -> lerp(Color(0xFF38BDF8), Color(0xFF30D158), t / 0.35f)
            t < 0.70f -> lerp(Color(0xFF30D158), Color(0xFFFF9F0A), (t - 0.35f) / 0.35f)
            else -> lerp(Color(0xFFFF9F0A), Color(0xFFFF5500), (t - 0.70f) / 0.30f)
        }
        WeatherDialMetric.RAIN -> when {
            t < 0.5f -> lerp(Color(0xFF60A5FA), Color(0xFF0EA5E9), t / 0.5f)
            else -> lerp(Color(0xFF0EA5E9), Color(0xFF3B82F6), (t - 0.5f) / 0.5f)
        }
        WeatherDialMetric.UV -> when {
            t < 0.5f -> lerp(Color(0xFFFACC15), Color(0xFFFF9F0A), t / 0.5f)
            else -> lerp(Color(0xFFFF9F0A), Color(0xFFFF5A5F), (t - 0.5f) / 0.5f)
        }
    }.takeIf { it.alpha > 0f } ?: fallbackAccent
}

private fun DrawScope.drawJewelThumb(
    center: Offset,
    radius: Float,
    color: Color
) {
    drawCircle(
        color = color.copy(alpha = 0.28f),
        radius = radius * 1.9f,
        center = center
    )
    drawCircle(
        color = color,
        radius = radius,
        center = center
    )
    drawCircle(
        color = LumeColors.Background,
        radius = radius * 0.52f,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.90f),
        radius = radius * 0.26f,
        center = center
    )
}

private fun DrawScope.drawTaperedHand(
    center: Offset,
    angleRad: Double,
    length: Float,
    tailLength: Float,
    halfWidth: Float,
    color: Color,
    path: Path
) {
    val dx = cos(angleRad).toFloat()
    val dy = sin(angleRad).toFloat()
    val tx = -dy
    val ty = dx

    val tipX = center.x + dx * length
    val tipY = center.y + dy * length
    val shoulderDist = length * 0.72f
    val shX = center.x + dx * shoulderDist
    val shY = center.y + dy * shoulderDist
    val tailX = center.x - dx * tailLength
    val tailY = center.y - dy * tailLength

    path.rewind()
    path.moveTo(tipX, tipY)
    path.lineTo(shX + tx * (halfWidth * 0.72f), shY + ty * (halfWidth * 0.72f))
    path.lineTo(center.x + tx * halfWidth, center.y + ty * halfWidth)
    path.lineTo(tailX + tx * (halfWidth * 0.52f), tailY + ty * (halfWidth * 0.52f))
    path.lineTo(tailX - tx * (halfWidth * 0.52f), tailY - ty * (halfWidth * 0.52f))
    path.lineTo(center.x - tx * halfWidth, center.y - ty * halfWidth)
    path.lineTo(shX - tx * (halfWidth * 0.72f), shY - ty * (halfWidth * 0.72f))
    path.close()
    drawPath(path = path, color = color)
}

private fun DrawScope.drawMoonPhaseDisc(
    center: Offset,
    radius: Float,
    phaseFraction: Double,
    illuminationPct: Int,
    path: Path
) {
    val clampedPhase = ((phaseFraction % 1.0) + 1.0) % 1.0
    val illumFactor = (illuminationPct / 100f).coerceIn(0f, 1f)

    if (illumFactor > 0.08f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE5EAF5).copy(alpha = 0.24f * illumFactor),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 2.1f
            ),
            radius = radius * 2.1f,
            center = center
        )
    }

    // Dark side of the lunar disc on pure OLED black.
    drawCircle(
        color = Color(0xFF151821),
        radius = radius,
        center = center
    )

    // Subtle lunar mare texture dots strictly inside the disc.
    drawCircle(
        color = Color(0xFF1E222E),
        radius = radius * 0.24f,
        center = Offset(center.x - radius * 0.22f, center.y - radius * 0.14f)
    )
    drawCircle(
        color = Color(0xFF1A1D28),
        radius = radius * 0.18f,
        center = Offset(center.x + radius * 0.20f, center.y + radius * 0.22f)
    )

    // Illuminated portion derived from the synodic terminator ellipse.
    val isWaxing = clampedPhase <= 0.5
    val absX = abs(cos(2.0 * PI * clampedPhase)).toFloat() * radius
    val fullRect = Rect(
        left = center.x - radius,
        top = center.y - radius,
        right = center.x + radius,
        bottom = center.y + radius
    )

    path.rewind()
    val shouldDrawLit = illuminationPct > 1
    if (shouldDrawLit) {
        if (illuminationPct >= 99) {
            path.addOval(fullRect)
        } else {
            val outerSweep = if (isWaxing) 180f else -180f
            path.arcTo(
                rect = fullRect,
                startAngleDegrees = -90f,
                sweepAngleDegrees = outerSweep,
                forceMoveTo = true
            )
            if (absX < 0.5f) {
                path.lineTo(center.x, center.y - radius)
            } else {
                val termRect = Rect(
                    left = center.x - absX,
                    top = center.y - radius,
                    right = center.x + absX,
                    bottom = center.y + radius
                )
                val isGibbous = clampedPhase in 0.25..0.75
                val termSweep = if (isWaxing) {
                    if (isGibbous) 180f else -180f
                } else {
                    if (isGibbous) -180f else 180f
                }
                path.arcTo(
                    rect = termRect,
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = termSweep,
                    forceMoveTo = false
                )
            }
            path.close()
        }

        drawPath(
            path = path,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF6F8FC),
                    Color(0xFFD6DCE8)
                ),
                center = Offset(center.x - radius * 0.15f, center.y - radius * 0.18f),
                radius = radius * 1.4f
            )
        )
    }

    drawCircle(
        color = Color(0xFFB8C2D8).copy(alpha = 0.26f),
        radius = radius,
        center = center,
        style = Stroke(width = (radius * 0.06f).coerceAtLeast(1f))
    )
}

/**
 * Circular OLED precision battery gauge with a 60-tick recessed track, thermal color shift,
 * tabular center readout, and haptic metric cycling (`SOC` -> `POWER` -> `TEMP`).
 */
@Composable
fun BatteryGaugeDial(
    percent: Int,
    watts: Float,
    tempC: Float,
    isOverheating: Boolean,
    chargingLabel: String,
    metric: BatteryDialMetric,
    accentColor: Color,
    onCycleMetric: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale
    val interactionSource = remember { MutableInteractionSource() }

    val targetColor = when {
        isOverheating -> LumeColors.DangerRed
        tempC >= 40f -> LumeColors.SetupAmber
        else -> accentColor
    }
    val activeColorState = animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 200, easing = LumeMotion.CrownEase),
        label = "batteryDialColor"
    )
    val targetFraction = WidgetDialMath.batteryFraction(metric, percent, watts, tempC)
    val fractionState = animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = LumeMotion.curveRevealSpec(),
        label = "batteryDialFraction"
    )

    val centerReadout = when (metric) {
        BatteryDialMetric.PERCENT -> "${percent.coerceIn(0, 100)}%"
        BatteryDialMetric.WATTS -> String.format(
            locale,
            "%.1fW",
            if (watts.isFinite()) watts.coerceAtLeast(0f) else 0f
        )
        BatteryDialMetric.TEMP -> String.format(
            locale,
            "%.1f°C",
            if (tempC.isFinite()) tempC else 0f
        )
    }

    Box(
        modifier = modifier
            .fitSquare()
            .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
            .lumePressScale(interactionSource = interactionSource, pressedScale = 0.96f)
            .clip(CircleShape)
            .semantics {
                val descLabel = if (chargingLabel.isNotBlank()) " $chargingLabel" else ""
                contentDescription = "Battery gauge ${metric.label} $centerReadout$descLabel. Tap to cycle metric."
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCycleMetric()
            }
            .drawWithCache {
                val minDim = min(size.width, size.height)
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokeWidth = (minDim * 0.056f).coerceIn(5f, 14f)
                val arcRadius = (minDim / 2f) - strokeWidth * 1.45f
                val tickOuter = arcRadius - strokeWidth * 1.05f
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val trackStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val glowStroke = Stroke(width = strokeWidth * 2.1f, cap = StrokeCap.Round)
                val majorTickWidth = (minDim * 0.011f).coerceAtLeast(1.8f)
                val minorTickWidth = (minDim * 0.0055f).coerceAtLeast(1.0f)
                val majorTickLen = minDim * 0.048f
                val minorTickLen = minDim * 0.024f

                onDrawBehind {
                    val f = fractionState.value.coerceIn(0f, 1f)
                    val color = activeColorState.value

                    // Subtle OLED radial depth halo inside the ring.
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                color.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = (arcRadius * 0.90f).coerceAtLeast(1f)
                        ),
                        radius = (arcRadius * 0.90f).coerceAtLeast(1f),
                        center = center
                    )

                    // Recessed dark track groove.
                    drawArc(
                        color = LumeColors.ControlTrack,
                        startAngle = GAUGE_START_DEG,
                        sweepAngle = GAUGE_SWEEP_DEG,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = trackStroke
                    )

                    // Clean 32-tick precision bezel scale (less visual noise than 60 ticks).
                    val tickCount = 32
                    for (i in 0..tickCount) {
                        val tickFraction = i.toFloat() / tickCount.toFloat()
                        val angleDeg = GAUGE_START_DEG + tickFraction * GAUGE_SWEEP_DEG
                        val angleRad = angleDeg * DEG_TO_RAD
                        val isMajor = i % 4 == 0
                        val tickLen = if (isMajor) majorTickLen else minorTickLen
                        val isLit = tickFraction <= f && f > 0.001f
                        val tickColor = when {
                            isLit -> color.copy(alpha = if (isMajor) 0.85f else 0.42f)
                            isMajor -> LumeColors.TextMuted.copy(alpha = 0.42f)
                            else -> LumeColors.CardBorder.copy(alpha = 0.65f)
                        }
                        val dx = cos(angleRad).toFloat()
                        val dy = sin(angleRad).toFloat()
                        drawLine(
                            color = tickColor,
                            start = Offset(center.x + dx * tickOuter, center.y + dy * tickOuter),
                            end = Offset(
                                center.x + dx * (tickOuter - tickLen),
                                center.y + dy * (tickOuter - tickLen)
                            ),
                            strokeWidth = if (isMajor) majorTickWidth else minorTickWidth,
                            cap = StrokeCap.Round
                        )
                    }

                    // Active luminous sweep arc + refined endpoint jewel.
                    if (f > 0.001f) {
                        val sweep = f * GAUGE_SWEEP_DEG
                        drawArc(
                            color = color.copy(alpha = 0.24f),
                            startAngle = GAUGE_START_DEG,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = glowStroke
                        )
                        drawArc(
                            color = color,
                            startAngle = GAUGE_START_DEG,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = trackStroke
                        )
                        val endRad = (GAUGE_START_DEG + sweep) * DEG_TO_RAD
                        val thumbCenter = Offset(
                            center.x + cos(endRad).toFloat() * arcRadius,
                            center.y + sin(endRad).toFloat() * arcRadius
                        )
                        drawJewelThumb(
                            center = thumbCenter,
                            radius = (strokeWidth * 0.56f).coerceAtLeast(3.5f),
                            color = color
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = LumeSpace.Lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = centerReadout,
                color = LumeColors.TextPrimary,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                maxLines = 1,
                style = TABULAR_NUMS
            )
            Spacer(modifier = Modifier.height(height = 2.dp))
            Text(
                text = metric.label,
                color = targetColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Interactive radial weather arc dial with graduated bezel ticks, dynamic thermal/rain/UV
 * color gradient, and haptic metric cycling (`TEMP` -> `RAIN` -> `UV`).
 */
@Composable
fun WeatherArcDial(
    tempLabel: String,
    conditionText: String,
    metric: WeatherDialMetric,
    dialFraction: Float,
    centerReadout: String,
    subReadout: String,
    accentColor: Color,
    onCycleMetric: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val safeFraction = if (dialFraction.isFinite()) dialFraction.coerceIn(0f, 1f) else 0f
    val targetColor = weatherArcColor(metric, safeFraction, accentColor)
    val arcColorState = animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 200, easing = LumeMotion.CrownEase),
        label = "weatherDialColor"
    )
    val fractionState = animateFloatAsState(
        targetValue = safeFraction,
        animationSpec = LumeMotion.curveRevealSpec(),
        label = "weatherDialFraction"
    )

    Box(
        modifier = modifier
            .fitSquare()
            .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
            .lumePressScale(interactionSource = interactionSource, pressedScale = 0.96f)
            .clip(CircleShape)
            .semantics {
                contentDescription = "Weather dial ${metric.label} $centerReadout. $conditionText. Tap to cycle metric."
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCycleMetric()
            }
            .drawWithCache {
                val minDim = min(size.width, size.height)
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokeWidth = (minDim * 0.068f).coerceIn(5f, 16f)
                val arcRadius = (minDim / 2f) - strokeWidth * 1.35f
                val tickOuter = arcRadius - strokeWidth * 0.95f
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val trackStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val glowStroke = Stroke(width = strokeWidth * 2.1f, cap = StrokeCap.Round)

                onDrawBehind {
                    val f = fractionState.value.coerceIn(0f, 1f)
                    val color = arcColorState.value

                    drawArc(
                        color = LumeColors.ControlTrack,
                        startAngle = GAUGE_START_DEG,
                        sweepAngle = GAUGE_SWEEP_DEG,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = trackStroke
                    )

                    val tickCount = 48
                    for (i in 0..tickCount) {
                        val tickFrac = i.toFloat() / tickCount.toFloat()
                        val angleRad = (GAUGE_START_DEG + tickFrac * GAUGE_SWEEP_DEG) * DEG_TO_RAD
                        val isMajor = i % 6 == 0
                        val tickLen = if (isMajor) minDim * 0.055f else minDim * 0.028f
                        val isLit = tickFrac <= f && f > 0.001f
                        val tickTint = if (isLit) {
                            color.copy(alpha = if (isMajor) 0.90f else 0.50f)
                        } else if (isMajor) {
                            LumeColors.TextMuted.copy(alpha = 0.46f)
                        } else {
                            LumeColors.CardBorder.copy(alpha = 0.80f)
                        }
                        val dx = cos(angleRad).toFloat()
                        val dy = sin(angleRad).toFloat()
                        drawLine(
                            color = tickTint,
                            start = Offset(center.x + dx * tickOuter, center.y + dy * tickOuter),
                            end = Offset(
                                center.x + dx * (tickOuter - tickLen),
                                center.y + dy * (tickOuter - tickLen)
                            ),
                            strokeWidth = if (isMajor) (minDim * 0.012f).coerceAtLeast(1.8f)
                            else (minDim * 0.006f).coerceAtLeast(1.1f),
                            cap = StrokeCap.Round
                        )
                    }

                    if (f > 0.001f) {
                        val sweep = f * GAUGE_SWEEP_DEG
                        drawArc(
                            color = color.copy(alpha = 0.22f),
                            startAngle = GAUGE_START_DEG,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = glowStroke
                        )
                        drawArc(
                            color = color,
                            startAngle = GAUGE_START_DEG,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = trackStroke
                        )
                    }

                    val markerRad = (GAUGE_START_DEG + f * GAUGE_SWEEP_DEG) * DEG_TO_RAD
                    drawJewelThumb(
                        center = Offset(
                            center.x + cos(markerRad).toFloat() * arcRadius,
                            center.y + sin(markerRad).toFloat() * arcRadius
                        ),
                        radius = (strokeWidth * 0.62f).coerceAtLeast(4f),
                        color = color
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = LumeSpace.Lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (metric != WeatherDialMetric.TEMP && tempLabel.isNotBlank()) {
                Text(
                    text = tempLabel,
                    color = LumeColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    style = TABULAR_NUMS
                )
            }
            Text(
                text = centerReadout,
                color = LumeColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                style = TABULAR_NUMS
            )
            if (subReadout.isNotBlank()) {
                Text(
                    text = subReadout,
                    color = LumeColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            if (conditionText.isNotBlank()) {
                Text(
                    text = conditionText,
                    color = LumeColors.TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = LumeSpace.Sm)
                .clip(RoundedCornerShape(LumeRadius.Pill))
                .background(targetColor)
                .padding(horizontal = LumeSpace.Sm, vertical = 2.dp)
        ) {
            Text(
                text = metric.label,
                color = LumeColors.onAccentColor(targetColor),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Tactile rotary countdown bezel dial with drag-to-set minute detents and a center tap target
 * (`>= 48.dp`) to start or pause.
 */
@Composable
fun RotaryCountdownDial(
    minutes: Int,
    minMinutes: Int = 1,
    maxMinutes: Int = 60,
    isRunning: Boolean,
    remainingFormatted: String?,
    accentColor: Color,
    onMinutesChanged: (Int) -> Unit,
    onToggleStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val centerInteraction = remember { MutableInteractionSource() }

    val safeMin = minMinutes
    val safeMax = maxMinutes.coerceAtLeast(safeMin + 1)
    val clampedMinutes = minutes.coerceIn(safeMin, safeMax)
    val targetFraction = (clampedMinutes - safeMin).toFloat() / (safeMax - safeMin).toFloat()

    val currentMinutes by rememberUpdatedState(clampedMinutes)
    val currentMin by rememberUpdatedState(safeMin)
    val currentMax by rememberUpdatedState(safeMax)
    val currentIsRunning by rememberUpdatedState(isRunning)
    val currentOnMinutesChanged by rememberUpdatedState(onMinutesChanged)
    val currentHaptic by rememberUpdatedState(haptic)

    Box(
        modifier = modifier
            .fitSquare()
            .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
            .pointerInput(Unit) {
                var draggingRing = false
                var lastSnapped = currentMinutes
                var lastFraction = 0f

                fun applyPointer(x: Float, y: Float, isStart: Boolean) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rawFrac = WidgetDialMath.angleToFraction(x - cx, y - cy)
                    val effectiveFrac = if (!isStart && lastFraction < 0.18f && rawFrac > 0.82f) {
                        0f
                    } else if (!isStart && lastFraction > 0.82f && rawFrac < 0.18f) {
                        1f
                    } else {
                        rawFrac
                    }
                    lastFraction = effectiveFrac
                    val snapped = WidgetDialMath.snapRotaryValue(
                        fraction = effectiveFrac,
                        minValue = currentMin,
                        maxValue = currentMax,
                        step = 1
                    )
                    if (snapped != lastSnapped) {
                        lastSnapped = snapped
                        currentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnMinutesChanged(snapped)
                    }
                }

                detectDragGestures(
                    onDragStart = { startOffset ->
                        if (currentIsRunning) {
                            draggingRing = false
                            return@detectDragGestures
                        }
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxR = min(cx, cy)
                        val dist = hypot(startOffset.x - cx, startOffset.y - cy)
                        draggingRing = dist >= maxR * 0.42f
                        if (draggingRing) {
                            lastSnapped = currentMinutes
                            applyPointer(startOffset.x, startOffset.y, isStart = true)
                        }
                    },
                    onDragEnd = { draggingRing = false },
                    onDragCancel = { draggingRing = false },
                    onDrag = { change, _ ->
                        if (!draggingRing || currentIsRunning) return@detectDragGestures
                        change.consume()
                        applyPointer(change.position.x, change.position.y, isStart = false)
                    }
                )
            }
            .drawWithCache {
                val minDim = min(size.width, size.height)
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokeWidth = (minDim * 0.062f).coerceIn(5f, 15f)
                val arcRadius = (minDim / 2f) - strokeWidth * 1.45f
                val tickOuter = arcRadius - strokeWidth * 0.90f
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val trackStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val glowStroke = Stroke(width = strokeWidth * 2.1f, cap = StrokeCap.Round)

                onDrawBehind {
                    val f = targetFraction.coerceIn(0f, 1f)
                    val activeColor = if (isRunning) accentColor else accentColor.copy(alpha = 0.92f)

                    drawCircle(
                        color = LumeColors.ControlTrack,
                        radius = arcRadius,
                        center = center,
                        style = Stroke(width = strokeWidth)
                    )

                    val tickCount = 60
                    for (i in 0 until tickCount) {
                        val tickFrac = i.toFloat() / tickCount.toFloat()
                        val angleRad = (-90f + tickFrac * 360f) * DEG_TO_RAD
                        val isMajor = i % 5 == 0
                        val tickLen = if (isMajor) minDim * 0.056f else minDim * 0.028f
                        val isLit = tickFrac <= f && f > 0.001f
                        val dx = cos(angleRad).toFloat()
                        val dy = sin(angleRad).toFloat()
                        drawLine(
                            color = when {
                                isLit -> activeColor.copy(alpha = if (isMajor) 0.95f else 0.56f)
                                isMajor -> LumeColors.TextMuted.copy(alpha = 0.50f)
                                else -> LumeColors.CardBorder.copy(alpha = 0.85f)
                            },
                            start = Offset(center.x + dx * tickOuter, center.y + dy * tickOuter),
                            end = Offset(
                                center.x + dx * (tickOuter - tickLen),
                                center.y + dy * (tickOuter - tickLen)
                            ),
                            strokeWidth = if (isMajor) (minDim * 0.012f).coerceAtLeast(1.8f)
                            else (minDim * 0.006f).coerceAtLeast(1.1f),
                            cap = StrokeCap.Round
                        )
                    }

                    val sweep = (f * 360f).coerceIn(0f, 360f)
                    if (sweep > 0.5f) {
                        drawArc(
                            color = activeColor.copy(alpha = 0.22f),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = glowStroke
                        )
                        drawArc(
                            color = activeColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = trackStroke
                        )
                    }

                    val thumbRad = (-90f + f * 360f) * DEG_TO_RAD
                    val thumbRadius = if (isRunning) {
                        (strokeWidth * 0.55f).coerceAtLeast(4f)
                    } else {
                        (strokeWidth * 0.88f).coerceAtLeast(6f)
                    }
                    drawJewelThumb(
                        center = Offset(
                            center.x + cos(thumbRad).toFloat() * arcRadius,
                            center.y + sin(thumbRad).toFloat() * arcRadius
                        ),
                        radius = thumbRadius,
                        color = activeColor
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val displayReadout = remainingFormatted ?: "${clampedMinutes}m"
        val actionLabel = if (isRunning) "PAUSE" else "START"

        Box(
            modifier = Modifier
                .fillMaxSize(0.56f)
                .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
                .lumePressScale(interactionSource = centerInteraction, pressedScale = 0.92f)
                .clip(CircleShape)
                .semantics {
                    contentDescription = "Timer $displayReadout. Tap to ${if (isRunning) "pause" else "start"}."
                }
                .clickable(
                    interactionSource = centerInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleStart()
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = displayReadout,
                    color = LumeColors.TextPrimary,
                    fontSize = if (remainingFormatted != null) 22.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    style = TABULAR_NUMS
                )
                Spacer(modifier = Modifier.height(height = 2.dp))
                Text(
                    text = actionLabel,
                    color = if (isRunning) accentColor else LumeColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Circular rotary drag dial (`0f..1f`) for sleep sound volume with haptic detents every 5%
 * and a center tap target (`>= 48.dp`) to toggle playback.
 */
@Composable
fun RotaryVolumeDial(
    volume: Float,
    activeLabel: String,
    isActive: Boolean,
    accentColor: Color,
    onVolumeChanged: (Float) -> Unit,
    onCenterTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val centerInteraction = remember { MutableInteractionSource() }

    val clampedVolume = if (volume.isFinite()) volume.coerceIn(0f, 1f) else 0f
    val currentVolume by rememberUpdatedState(clampedVolume)
    val currentOnVolumeChanged by rememberUpdatedState(onVolumeChanged)
    val currentHaptic by rememberUpdatedState(haptic)

    Box(
        modifier = modifier
            .fitSquare()
            .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
            .pointerInput(Unit) {
                var draggingRing = false
                var lastDetent = (currentVolume * 20f).roundToInt()
                var lastFraction = currentVolume

                fun applyVolumePointer(x: Float, y: Float, isStart: Boolean) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val rawFrac = WidgetDialMath.angleToFraction(x - cx, y - cy)
                    val effectiveFrac = if (!isStart && lastFraction < 0.18f && rawFrac > 0.82f) {
                        0f
                    } else if (!isStart && lastFraction > 0.82f && rawFrac < 0.18f) {
                        1f
                    } else {
                        rawFrac
                    }
                    lastFraction = effectiveFrac
                    val snappedPct = WidgetDialMath.snapRotaryValue(
                        fraction = effectiveFrac,
                        minValue = 0,
                        maxValue = 100,
                        step = 5
                    )
                    val detent = snappedPct / 5
                    if (detent != lastDetent) {
                        lastDetent = detent
                        currentHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    currentOnVolumeChanged(effectiveFrac.coerceIn(0f, 1f))
                }

                detectDragGestures(
                    onDragStart = { startOffset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxR = min(cx, cy)
                        val dist = hypot(startOffset.x - cx, startOffset.y - cy)
                        draggingRing = dist >= maxR * 0.42f
                        if (draggingRing) {
                            lastDetent = (currentVolume * 20f).roundToInt()
                            applyVolumePointer(startOffset.x, startOffset.y, isStart = true)
                        }
                    },
                    onDragEnd = { draggingRing = false },
                    onDragCancel = { draggingRing = false },
                    onDrag = { change, _ ->
                        if (!draggingRing) return@detectDragGestures
                        change.consume()
                        applyVolumePointer(change.position.x, change.position.y, isStart = false)
                    }
                )
            }
            .drawWithCache {
                val minDim = min(size.width, size.height)
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokeWidth = (minDim * 0.062f).coerceIn(5f, 15f)
                val arcRadius = (minDim / 2f) - strokeWidth * 1.45f
                val tickOuter = arcRadius - strokeWidth * 0.90f
                val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
                val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                val trackStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val glowStroke = Stroke(width = strokeWidth * 2.1f, cap = StrokeCap.Round)

                onDrawBehind {
                    val activeColor = if (isActive) accentColor else LumeColors.TextMuted

                    drawCircle(
                        color = LumeColors.ControlTrack,
                        radius = arcRadius,
                        center = center,
                        style = Stroke(width = strokeWidth)
                    )

                    val tickCount = 40
                    for (i in 0 until tickCount) {
                        val tickFrac = i.toFloat() / tickCount.toFloat()
                        val angleRad = (-90f + tickFrac * 360f) * DEG_TO_RAD
                        val isMajor = i % 2 == 0
                        val tickLen = if (isMajor) minDim * 0.052f else minDim * 0.026f
                        val isLit = tickFrac <= clampedVolume && clampedVolume > 0.005f
                        val dx = cos(angleRad).toFloat()
                        val dy = sin(angleRad).toFloat()
                        drawLine(
                            color = when {
                                isLit -> activeColor.copy(alpha = if (isActive) 0.90f else 0.45f)
                                isMajor -> LumeColors.TextMuted.copy(alpha = 0.42f)
                                else -> LumeColors.CardBorder.copy(alpha = 0.72f)
                            },
                            start = Offset(center.x + dx * tickOuter, center.y + dy * tickOuter),
                            end = Offset(
                                center.x + dx * (tickOuter - tickLen),
                                center.y + dy * (tickOuter - tickLen)
                            ),
                            strokeWidth = if (isMajor) (minDim * 0.011f).coerceAtLeast(1.6f)
                            else (minDim * 0.006f).coerceAtLeast(1f),
                            cap = StrokeCap.Round
                        )
                    }

                    val sweep = (clampedVolume * 360f).coerceIn(0f, 360f)
                    if (sweep > 0.5f) {
                        if (isActive) {
                            drawArc(
                                color = activeColor.copy(alpha = 0.22f),
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = glowStroke
                            )
                        }
                        drawArc(
                            color = activeColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = trackStroke
                        )
                    }

                    val thumbRad = (-90f + clampedVolume * 360f) * DEG_TO_RAD
                    drawJewelThumb(
                        center = Offset(
                            center.x + cos(thumbRad).toFloat() * arcRadius,
                            center.y + sin(thumbRad).toFloat() * arcRadius
                        ),
                        radius = (strokeWidth * 0.78f).coerceAtLeast(5f),
                        color = activeColor
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val readout = if (isActive) "${(clampedVolume * 100f).roundToInt()}%" else "OFF"
        Box(
            modifier = Modifier
                .fillMaxSize(0.56f)
                .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
                .lumePressScale(interactionSource = centerInteraction, pressedScale = 0.92f)
                .clip(CircleShape)
                .semantics {
                    contentDescription = "Sleep sound volume $readout. Tap to toggle."
                }
                .clickable(
                    interactionSource = centerInteraction,
                    indication = null,
                    role = Role.Button
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCenterTap()
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = readout,
                    color = LumeColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    style = TABULAR_NUMS
                )
                if (activeLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.height(height = 2.dp))
                    Text(
                        text = activeLabel,
                        color = if (isActive) accentColor else LumeColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Miniature horological analog world clock dial with a day/night bezel ring, sweeping hands
 * driven strictly inside the draw phase (`timeMillisProvider`), and city code/offset caption.
 */
@Composable
fun MiniWorldAnalogDial(
    cityCode: String,
    timeZoneId: String,
    timeMillisProvider: () -> Long,
    use24Hour: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale
    val interactionSource = remember { MutableInteractionSource() }

    val timeZone = remember(timeZoneId) { TimeZone.getTimeZone(timeZoneId) }
    val calendar = remember(timeZoneId) { Calendar.getInstance(timeZone) }
    val offsetLabel = remember(timeZoneId) {
        WorldTimeCatalog.formatUtcOffset(timeZone, System.currentTimeMillis())
    }

    Column(
        modifier = modifier
            .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
            .lumePressScale(interactionSource = interactionSource, pressedScale = 0.94f)
            .clip(RoundedCornerShape(LumeRadius.Tile))
            .semantics {
                contentDescription = "$cityCode world clock $offsetLabel. Tap to change city."
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = LumeSpace.Xs, vertical = LumeSpace.Xs),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .fitSquare()
                .drawWithCache {
                    val minDim = min(size.width, size.height)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val dialRadius = minDim / 2f - 3f
                    val handPath = Path()
                    val digitalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        fontFeatureSettings = "tnum"
                        color = LumeColors.TextSecondary.toArgb()
                        textSize = (minDim * 0.14f).coerceAtLeast(10f)
                    }
                    val bezelStroke = Stroke(width = (minDim * 0.035f).coerceAtLeast(1.8f))

                    onDrawBehind {
                        // Read timeMillisProvider strictly inside the draw phase.
                        val nowMs = timeMillisProvider()
                        calendar.timeInMillis = nowMs
                        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
                        val hour12 = calendar.get(Calendar.HOUR)
                        val minute = calendar.get(Calendar.MINUTE)
                        val second = calendar.get(Calendar.SECOND)
                        val millis = calendar.get(Calendar.MILLISECOND)
                        val isDay = hour24 in 6..18

                        // Subtle OLED-safe face fill distinguishing daylight from night.
                        drawCircle(
                            color = if (isDay) Color(0xFF101016) else Color(0xFF050508),
                            radius = dialRadius,
                            center = center
                        )
                        drawCircle(
                            color = if (isDay) {
                                LumeColors.ElevatedBorder.copy(alpha = 0.85f)
                            } else {
                                LumeColors.CardBorder.copy(alpha = 0.72f)
                            },
                            radius = dialRadius,
                            center = center,
                            style = bezelStroke
                        )
                        if (isDay) {
                            drawArc(
                                color = accentColor.copy(alpha = 0.55f),
                                startAngle = -155f,
                                sweepAngle = 130f,
                                useCenter = false,
                                topLeft = Offset(center.x - dialRadius, center.y - dialRadius),
                                size = Size(dialRadius * 2f, dialRadius * 2f),
                                style = Stroke(
                                    width = (minDim * 0.035f).coerceAtLeast(1.8f),
                                    cap = StrokeCap.Round
                                )
                            )
                        }

                        // 12 precision baton indices.
                        for (i in 0 until 12) {
                            val angleRad = (-90f + i * 30f) * DEG_TO_RAD
                            val isCardinal = i % 3 == 0
                            val outer = dialRadius * 0.86f
                            val len = if (isCardinal) dialRadius * 0.16f else dialRadius * 0.09f
                            val dx = cos(angleRad).toFloat()
                            val dy = sin(angleRad).toFloat()
                            drawLine(
                                color = if (isCardinal) {
                                    LumeColors.TextPrimary.copy(alpha = 0.88f)
                                } else {
                                    LumeColors.TextMuted.copy(alpha = 0.55f)
                                },
                                start = Offset(center.x + dx * outer, center.y + dy * outer),
                                end = Offset(
                                    center.x + dx * (outer - len),
                                    center.y + dy * (outer - len)
                                ),
                                strokeWidth = if (isCardinal) (minDim * 0.032f).coerceAtLeast(1.8f)
                                else (minDim * 0.016f).coerceAtLeast(1.1f),
                                cap = StrokeCap.Round
                            )
                        }

                        // Subtle live digital aperture at 6 o'clock (respects use24Hour).
                        val digitalText = if (use24Hour) {
                            String.format(locale, "%02d:%02d", hour24, minute)
                        } else {
                            val h12 = if (hour12 == 0) 12 else hour12
                            val suffix = if (hour24 < 12) "A" else "P"
                            String.format(locale, "%d:%02d%s", h12, minute, suffix)
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            digitalText,
                            center.x,
                            center.y + dialRadius * 0.48f,
                            digitalPaint
                        )

                        // Sweeping hands.
                        val secFloat = second + millis / 1000.0
                        val minFloat = minute + secFloat / 60.0
                        val hourFloat = hour12 + minFloat / 60.0

                        val hourAngle = (-90.0 + hourFloat * 30.0) * DEG_TO_RAD
                        val minAngle = (-90.0 + minFloat * 6.0) * DEG_TO_RAD
                        val secAngle = (-90.0 + secFloat * 6.0) * DEG_TO_RAD

                        drawTaperedHand(
                            center = center,
                            angleRad = hourAngle,
                            length = dialRadius * 0.50f,
                            tailLength = dialRadius * 0.14f,
                            halfWidth = (dialRadius * 0.068f).coerceAtLeast(2.2f),
                            color = LumeColors.TextPrimary,
                            path = handPath
                        )
                        drawTaperedHand(
                            center = center,
                            angleRad = minAngle,
                            length = dialRadius * 0.72f,
                            tailLength = dialRadius * 0.16f,
                            halfWidth = (dialRadius * 0.048f).coerceAtLeast(1.6f),
                            color = LumeColors.TextPrimary.copy(alpha = 0.94f),
                            path = handPath
                        )
                        val sDx = cos(secAngle).toFloat()
                        val sDy = sin(secAngle).toFloat()
                        drawLine(
                            color = accentColor,
                            start = Offset(
                                center.x - sDx * dialRadius * 0.18f,
                                center.y - sDy * dialRadius * 0.18f
                            ),
                            end = Offset(
                                center.x + sDx * dialRadius * 0.80f,
                                center.y + sDy * dialRadius * 0.80f
                            ),
                            strokeWidth = (dialRadius * 0.025f).coerceAtLeast(1.2f),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = accentColor,
                            radius = (dialRadius * 0.06f).coerceAtLeast(2.4f),
                            center = center
                        )
                        drawCircle(
                            color = LumeColors.Background,
                            radius = (dialRadius * 0.026f).coerceAtLeast(1.1f),
                            center = center
                        )
                    }
                }
        )
        Spacer(modifier = Modifier.height(height = LumeSpace.Xs))
        Text(
            text = cityCode,
            color = LumeColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
        Text(
            text = offsetLabel,
            color = LumeColors.TextMuted,
            fontSize = 9.sp,
            maxLines = 1,
            style = TABULAR_NUMS
        )
    }
}

/**
 * Semi-circular solar horizon arc paired with a pure-Canvas astronomical lunar phase disc.
 */
@Composable
fun SunMoonHorizonDial(
    progress: Float?,
    isDaytime: Boolean,
    moonInfo: MoonPhaseInfo,
    centerLabel: String,
    leftLabel: String,
    rightLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val safeProgress = progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
    val animatedProgressState = animateFloatAsState(
        targetValue = safeProgress ?: 0f,
        animationSpec = LumeMotion.curveRevealSpec(),
        label = "sunHorizonProgress"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "Sun and Moon horizon. $centerLabel. ${moonInfo.name} ${moonInfo.illuminationPct}% illuminated."
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = true)
                .drawWithCache {
                    val width = size.width
                    val height = size.height
                    val horizontalPad = (width * 0.08f).coerceAtLeast(12f)
                    val baselineY = height * 0.84f
                    val maxRadiusW = (width - horizontalPad * 2f) / 2f
                    val maxRadiusH = baselineY - height * 0.14f
                    val arcRadius = min(maxRadiusW, maxRadiusH).coerceAtLeast(24f)
                    val centerX = width / 2f
                    val arcTopLeft = Offset(centerX - arcRadius, baselineY - arcRadius)
                    val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)
                    val dashedStroke = Stroke(
                        width = (arcRadius * 0.045f).coerceIn(2f, 4f),
                        cap = StrokeCap.Round,
                        pathEffect = dashEffect
                    )
                    val solidStroke = Stroke(
                        width = (arcRadius * 0.068f).coerceIn(3f, 6.5f),
                        cap = StrokeCap.Round
                    )
                    val moonPath = Path()
                    val moonRadius = (arcRadius * 0.24f).coerceIn(14f, 34f)
                    val maxMoonX = (width - moonRadius - 4f).coerceAtLeast(moonRadius + 4f)
                    val moonCenter = Offset(
                        x = (width - horizontalPad - moonRadius * 0.65f).coerceAtMost(maxMoonX),
                        y = (height * 0.24f).coerceAtLeast(moonRadius + 4f)
                    )
                    val solarColor = Color(0xFFFFD60A)
                    val starOffsets = listOf(
                        Offset(centerX - arcRadius * 0.72f, baselineY - arcRadius * 0.78f),
                        Offset(centerX - arcRadius * 0.34f, baselineY - arcRadius * 0.96f),
                        Offset(centerX + arcRadius * 0.16f, baselineY - arcRadius * 0.88f),
                        Offset(centerX - arcRadius * 0.56f, baselineY - arcRadius * 0.48f)
                    )

                    onDrawBehind {
                        // Subtle horizon baseline.
                        drawLine(
                            color = LumeColors.ElevatedBorder.copy(alpha = 0.72f),
                            start = Offset(horizontalPad, baselineY),
                            end = Offset(width - horizontalPad, baselineY),
                            strokeWidth = 2f,
                            cap = StrokeCap.Round
                        )

                        // Calm dashed full solar trajectory.
                        drawArc(
                            color = LumeColors.TextMuted.copy(alpha = 0.40f),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = dashedStroke
                        )

                        if (isDaytime && safeProgress != null) {
                            val p = animatedProgressState.value.coerceIn(0f, 1f)
                            val sweep = p * 180f
                            val activeArcTint = lerp(accentColor, solarColor, 0.55f)
                            if (sweep > 0.5f) {
                                drawArc(
                                    color = activeArcTint.copy(alpha = 0.22f),
                                    startAngle = 180f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(
                                        width = solidStroke.width * 2.1f,
                                        cap = StrokeCap.Round
                                    )
                                )
                                drawArc(
                                    color = activeArcTint,
                                    startAngle = 180f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = solidStroke
                                )
                            }

                            // Glowing solar orb positioned on the horizon arc.
                            val orbRad = (180.0 + p * 180.0) * DEG_TO_RAD
                            val orbCenter = Offset(
                                centerX + cos(orbRad).toFloat() * arcRadius,
                                baselineY + sin(orbRad).toFloat() * arcRadius
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        solarColor.copy(alpha = 0.46f),
                                        Color.Transparent
                                    ),
                                    center = orbCenter,
                                    radius = (arcRadius * 0.28f).coerceAtLeast(18f)
                                ),
                                radius = (arcRadius * 0.28f).coerceAtLeast(18f),
                                center = orbCenter
                            )
                            drawCircle(
                                color = solarColor,
                                radius = (arcRadius * 0.10f).coerceIn(6f, 12f),
                                center = orbCenter
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.90f),
                                radius = (arcRadius * 0.045f).coerceIn(2.5f, 5.5f),
                                center = orbCenter
                            )
                        } else {
                            // Subtle night starfield marks.
                            for (i in starOffsets.indices) {
                                drawCircle(
                                    color = LumeColors.TextSecondary.copy(alpha = if (i % 2 == 0) 0.50f else 0.28f),
                                    radius = if (i % 2 == 0) 2.2f else 1.5f,
                                    center = starOffsets[i]
                                )
                            }
                        }

                        // Accurate illuminated lunar phase disc.
                        drawMoonPhaseDisc(
                            center = moonCenter,
                            radius = moonRadius,
                            phaseFraction = moonInfo.phaseFraction,
                            illuminationPct = moonInfo.illuminationPct,
                            path = moonPath
                        )
                    }
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LumeSpace.Xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leftLabel,
                color = LumeColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                style = TABULAR_NUMS
            )
            Text(
                text = centerLabel,
                color = LumeColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = LumeSpace.Xs)
            )
            Text(
                text = rightLabel,
                color = LumeColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                style = TABULAR_NUMS
            )
        }
    }
}

/**
 * Serene OLED expanding/contracting layered petal breathing guide. Reads `elapsedMsProvider()`
 * strictly inside the draw phase for smooth zero-recomposition 60fps animation.
 */
@Composable
fun BreathingPaceDial(
    pattern: BreathPattern,
    isRunning: Boolean,
    elapsedMsProvider: () -> Long,
    accentColor: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fitSquare()
            .sizeIn(minWidth = LumeTouch.MinTarget, minHeight = LumeTouch.MinTarget)
            .lumePressScale(interactionSource = interactionSource, pressedScale = 0.95f)
            .clip(CircleShape)
            .semantics {
                contentDescription = "${pattern.label} breathing guide. ${if (isRunning) "Running, tap to pause." else "Paused, tap to begin."}"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onToggle()
            }
            .drawWithCache {
                val minDim = min(size.width, size.height)
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = minDim / 2f - 6f

                val phasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    color = LumeColors.TextPrimary.toArgb()
                    textSize = (minDim * 0.115f).coerceAtLeast(13f)
                    letterSpacing = 0.04f
                }
                val countPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    fontFeatureSettings = "tnum"
                    color = LumeColors.TextSecondary.toArgb()
                    textSize = (minDim * 0.17f).coerceAtLeast(16f)
                }
                val idleSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    color = LumeColors.TextSecondary.toArgb()
                    textSize = (minDim * 0.072f).coerceAtLeast(10f)
                }

                onDrawBehind {
                    // Read elapsedMsProvider strictly inside the draw phase.
                    val elapsedMs = if (isRunning) elapsedMsProvider().coerceAtLeast(0L) else 0L
                    val state = if (isRunning) {
                        WidgetDialMath.computeBreathPhase(elapsedMs, pattern)
                    } else {
                        null
                    }
                    val expansion = state?.expansion ?: 0.52f
                    val driftAngleDeg = if (isRunning) {
                        ((elapsedMs % 60_000L).toFloat() / 60_000f) * 360f
                    } else {
                        0f
                    }

                    // Faint outer target halo marking peak inhalation.
                    drawCircle(
                        color = LumeColors.CardBorder.copy(alpha = 0.55f),
                        radius = maxRadius * 0.96f,
                        center = center,
                        style = Stroke(width = 1.5f)
                    )

                    // Soft radial OLED breath glow.
                    val glowRadius = (maxRadius * (0.48f + 0.48f * expansion)).coerceAtLeast(16f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.24f * (0.5f + 0.5f * expansion)),
                                Color.Transparent
                            ),
                            center = center,
                            radius = glowRadius
                        ),
                        radius = glowRadius,
                        center = center
                    )

                    // Six layered translucent lotus petal rings.
                    val petalCount = 6
                    val petalOffset = maxRadius * 0.28f * expansion
                    val petalRadius = (maxRadius * 0.36f * (0.62f + 0.38f * expansion)).coerceAtLeast(8f)
                    val petalStroke = Stroke(width = (minDim * 0.014f).coerceAtLeast(1.4f))

                    for (i in 0 until petalCount) {
                        val angleRad = (driftAngleDeg + i * (360f / petalCount)) * DEG_TO_RAD
                        val pCenter = Offset(
                            center.x + cos(angleRad).toFloat() * petalOffset,
                            center.y + sin(angleRad).toFloat() * petalOffset
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = if (isRunning) 0.14f else 0.09f),
                            radius = petalRadius,
                            center = pCenter
                        )
                        drawCircle(
                            color = accentColor.copy(alpha = if (isRunning) 0.48f else 0.30f),
                            radius = petalRadius,
                            center = pCenter,
                            style = petalStroke
                        )
                    }

                    // Crisp dark contrast core so center typography stays >= 4.5:1 legible.
                    val coreRadius = (maxRadius * 0.36f).coerceAtLeast(24f)
                    drawCircle(
                        color = LumeColors.Background.copy(alpha = 0.86f),
                        radius = coreRadius,
                        center = center
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = if (isRunning) 0.65f else 0.32f),
                        radius = coreRadius,
                        center = center,
                        style = Stroke(width = (minDim * 0.012f).coerceAtLeast(1.2f))
                    )

                    val native = drawContext.canvas.nativeCanvas
                    if (state != null) {
                        native.drawText(
                            state.phaseLabel,
                            center.x,
                            center.y - minDim * 0.018f,
                            phasePaint
                        )
                        native.drawText(
                            state.secondsLeftInPhase.toString(),
                            center.x,
                            center.y + minDim * 0.135f,
                            countPaint
                        )
                    } else {
                        native.drawText(
                            "TAP",
                            center.x,
                            center.y + minDim * 0.01f,
                            phasePaint
                        )
                        native.drawText(
                            pattern.label,
                            center.x,
                            center.y + minDim * 0.11f,
                            idleSubPaint
                        )
                    }
                }
            }
    )
}
