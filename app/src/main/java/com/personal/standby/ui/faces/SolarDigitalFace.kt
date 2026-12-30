package com.personal.standby.ui.faces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun SolarDigitalFace(
    accentColor: Color,
    secondEpoch: Long,
    use24Hour: Boolean = true,
    isOverheating: Boolean,
    sunriseEpochMs: Long? = null,
    sunsetEpochMs: Long? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val formatted = remember(secondEpoch, use24Hour) {
        TimeFormatHelper.formatEpoch(secondEpoch * 1000L, use24Hour)
    }
    val minuteEpoch = secondEpoch / 60L
    val solarState = remember(minuteEpoch, sunriseEpochMs, sunsetEpochMs, use24Hour) {
        resolveSolarState(
            nowMs = minuteEpoch * 60_000L,
            use24Hour = use24Hour,
            sunriseEpochMs = sunriseEpochMs,
            sunsetEpochMs = sunsetEpochMs
        )
    }
    val (topColor, bottomColor, glowColor, phaseLabel) = solarState.palette

    val bgModifier = when {
        compact -> Modifier.background(Color.Transparent)
        isOverheating -> Modifier.background(Color.Black)
        else -> Modifier.background(Brush.verticalGradient(listOf(topColor, bottomColor, Color.Black)))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(bgModifier)
            .padding(
                horizontal = if (compact) 4.dp else 24.dp,
                vertical = if (compact) 4.dp else 20.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        val timeSp = if (compact) {
            min(maxWidth.value * 0.22f, maxHeight.value * 0.34f).coerceIn(26f, 74f)
        } else {
            min(maxWidth.value * 0.23f, maxHeight.value * 0.42f).coerceIn(50f, 156f)
        }
        val secSp = if (compact) {
            (timeSp * 0.24f).coerceIn(11f, 18f)
        } else {
            (timeSp * 0.19f).coerceIn(17f, 28f)
        }
        val arcWidth = if (compact) {
            min(maxWidth.value * 0.86f, 240f).dp
        } else {
            min(maxWidth.value * 0.62f, 440f).dp
        }
        val arcHeight = if (compact) {
            (arcWidth.value * 0.22f).coerceIn(28f, 52f).dp
        } else {
            (arcWidth.value * 0.22f).coerceIn(54f, 96f).dp
        }
        val dayProgress = solarState.arcProgress

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!isOverheating) {
                Canvas(
                    modifier = Modifier
                        .width(arcWidth)
                        .height(arcHeight)
                ) {
                    val horizonY = size.height * 0.88f
                    val arcRadiusX = size.width * 0.42f
                    val arcRadiusY = size.height * 0.72f
                    val cx = size.width / 2f

                    // Subtle horizon rule
                    drawLine(
                        color = Color.White.copy(alpha = 0.14f),
                        start = Offset(size.width * 0.04f, horizonY),
                        end = Offset(size.width * 0.96f, horizonY),
                        strokeWidth = if (compact) 1.2f else 1.5f,
                        cap = StrokeCap.Round
                    )

                    // Base solar arc track
                    val ovalTopLeft = Offset(cx - arcRadiusX, horizonY - arcRadiusY)
                    val ovalSize = Size(arcRadiusX * 2f, arcRadiusY * 2f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.12f),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = ovalTopLeft,
                        size = ovalSize,
                        style = Stroke(width = if (compact) 1.8f else 2.5f, cap = StrokeCap.Round)
                    )

                    // Active elapsed solar progress arc
                    val sweep = 180f * dayProgress
                    drawArc(
                        color = accentColor.copy(alpha = if (solarState.isDaytime) 0.78f else 0.45f),
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = ovalTopLeft,
                        size = ovalSize,
                        style = Stroke(width = if (compact) 2.4f else 3.2f, cap = StrokeCap.Round)
                    )

                    // Sun/moon marker along the elliptical arc
                    val theta = PI * (1.0 - dayProgress)
                    val sunX = cx + (arcRadiusX * cos(theta)).toFloat()
                    val sunY = horizonY - (arcRadiusY * sin(theta)).toFloat()
                    val sunCenter = Offset(sunX, sunY)
                    val sunGlowR = (size.height * 0.30f).coerceIn(10f, 28f)
                    val sunOuterR = (size.height * 0.08f).coerceIn(3.5f, 7f)
                    val sunInnerR = (size.height * 0.036f).coerceIn(1.6f, 3.2f)
                    val markerAlpha = if (solarState.isDaytime) 1f else 0.6f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.45f * markerAlpha), Color.Transparent),
                            center = sunCenter,
                            radius = sunGlowR
                        ),
                        radius = sunGlowR,
                        center = sunCenter
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = markerAlpha),
                        radius = sunOuterR,
                        center = sunCenter
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = markerAlpha),
                        radius = sunInnerR,
                        center = sunCenter
                    )
                }

                Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))

                Row(
                    modifier = Modifier.width(arcWidth),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "↑ ${solarState.sunriseLabel}",
                        color = LumeColors.TextMuted,
                        fontSize = if (compact) 9.sp else 11.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "↓ ${solarState.sunsetLabel}",
                        color = LumeColors.TextMuted,
                        fontSize = if (compact) 9.sp else 11.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(LumeRadius.Pill))
                    .background(if (compact) Color.Transparent else Color.Black.copy(alpha = 0.35f))
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(LumeRadius.Pill)
                    )
                    .padding(
                        horizontal = if (compact) 9.dp else 14.dp,
                        vertical = if (compact) 3.dp else 5.dp
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 5.dp else 6.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = if (isOverheating) "SOLAR · THERMAL SAFE" else phaseLabel,
                    color = accentColor,
                    fontSize = if (compact) {
                        (timeSp * 0.14f).coerceIn(9f, 11.5f).sp
                    } else {
                        (timeSp * 0.10f).coerceIn(11.5f, 14f).sp
                    },
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (compact) 1.6.sp else 2.6.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(if (compact) 3.dp else 6.dp))

            Text(
                text = "${formatted.hourCompact}:${formatted.minute}",
                color = LumeColors.TextPrimary,
                fontSize = timeSp.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = if (compact) (-1).sp else (-1.5).sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(if (compact) 1.dp else 2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = formatted.second,
                    color = accentColor.copy(alpha = 0.90f),
                    fontSize = secSp.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (formatted.amPm != null) {
                    Spacer(modifier = Modifier.width(if (compact) 6.dp else 10.dp))
                    Text(
                        text = formatted.amPm,
                        color = LumeColors.TextSecondary,
                        fontSize = if (compact) {
                            (secSp * 0.78f).coerceIn(9.5f, 14f).sp
                        } else {
                            (secSp * 0.72f).coerceIn(13f, 19f).sp
                        },
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = if (compact) 0.9.sp else 1.4.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private data class SolarPalette(
    val topColor: Color,
    val bottomColor: Color,
    val glowColor: Color,
    val phaseLabel: String
)

private data class SolarState(
    val palette: SolarPalette,
    val arcProgress: Float,
    val isDaytime: Boolean,
    val sunriseLabel: String,
    val sunsetLabel: String
)

private fun resolveSolarState(
    nowMs: Long,
    use24Hour: Boolean,
    sunriseEpochMs: Long?,
    sunsetEpochMs: Long?
): SolarState {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
    val minuteOfDay = hourOfDay * 60 + cal.get(Calendar.MINUTE)

    if (
        sunriseEpochMs != null &&
        sunsetEpochMs != null &&
        sunsetEpochMs > sunriseEpochMs
    ) {
        val dayLengthMs = sunsetEpochMs - sunriseEpochMs
        val srCal = Calendar.getInstance().apply { timeInMillis = sunriseEpochMs }
        val ssCal = Calendar.getInstance().apply { timeInMillis = sunsetEpochMs }
        val sameDay = srCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
            srCal.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR) &&
            ssCal.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
            ssCal.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
        if (sameDay && dayLengthMs in 3_600_000L..82_800_000L) {
            val twilightMs = (dayLengthMs / 8L).coerceIn(15L * 60_000L, 60L * 60_000L)
            val palette = when {
                nowMs in (sunriseEpochMs - twilightMs)..(sunriseEpochMs + twilightMs) ->
                    SolarPalette(Color(0xFF3A1D0A), Color(0xFF0A0503), Color(0xFFFF8C42), "DAWN")
                nowMs > (sunriseEpochMs + twilightMs) && nowMs < (sunsetEpochMs - twilightMs) ->
                    SolarPalette(Color(0xFF0A2438), Color(0xFF030A12), Color(0xFF4CC9F0), "DAYLIGHT")
                nowMs in (sunsetEpochMs - twilightMs)..(sunsetEpochMs + twilightMs) ->
                    SolarPalette(Color(0xFF3B1325), Color(0xFF0A0408), Color(0xFFFF5C8A), "DUSK")
                else ->
                    SolarPalette(Color(0xFF0D1026), Color(0xFF000000), Color(0xFF6C8CFF), "NIGHT")
            }
            val progress = ((nowMs - sunriseEpochMs).toDouble() / dayLengthMs.toDouble())
                .toFloat()
                .coerceIn(0f, 1f)
            return SolarState(
                palette = palette,
                arcProgress = progress,
                isDaytime = nowMs in sunriseEpochMs..sunsetEpochMs,
                sunriseLabel = TimeFormatHelper.formatShortTime(sunriseEpochMs, use24Hour),
                sunsetLabel = TimeFormatHelper.formatShortTime(sunsetEpochMs, use24Hour)
            )
        }
    }

    val palette = when (hourOfDay) {
        in 5..8 -> SolarPalette(Color(0xFF3A1D0A), Color(0xFF0A0503), Color(0xFFFF8C42), "DAWN")
        in 9..16 -> SolarPalette(Color(0xFF0A2438), Color(0xFF030A12), Color(0xFF4CC9F0), "DAYLIGHT")
        in 17..20 -> SolarPalette(Color(0xFF3B1325), Color(0xFF0A0408), Color(0xFFFF5C8A), "DUSK")
        else -> SolarPalette(Color(0xFF0D1026), Color(0xFF000000), Color(0xFF6C8CFF), "NIGHT")
    }
    val srComp = TimeFormatHelper.formatClockComponents(6, 0, 0, use24Hour)
    val ssComp = TimeFormatHelper.formatClockComponents(18, 0, 0, use24Hour)
    val fallbackSr = if (srComp.amPm != null) {
        "${srComp.hourCompact}:${srComp.minute} ${srComp.amPm}"
    } else {
        "${srComp.hourTwoDigit}:${srComp.minute}"
    }
    val fallbackSs = if (ssComp.amPm != null) {
        "${ssComp.hourCompact}:${ssComp.minute} ${ssComp.amPm}"
    } else {
        "${ssComp.hourTwoDigit}:${ssComp.minute}"
    }
    return SolarState(
        palette = palette,
        arcProgress = (minuteOfDay / 1440f).coerceIn(0f, 1f),
        isDaytime = hourOfDay in 6..17,
        sunriseLabel = fallbackSr,
        sunsetLabel = fallbackSs
    )
}
