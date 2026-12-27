package com.personal.standby.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import java.util.Locale

@Composable
fun ChargingPanelOverlay(
    telemetry: BatteryTelemetry,
    accentColor: Color,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val curveReveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (telemetry.isOverheating) {
            curveReveal.snapTo(1f)
        } else {
            curveReveal.animateTo(1f, LumeMotion.curveRevealSpec())
        }
    }

    val timeFullStr = if (telemetry.timeToFullMillis > 0L) {
        val totalMin = telemetry.timeToFullMillis / 60_000L
        val h = totalMin / 60
        val m = totalMin % 60
        if (h > 0) "${h}h ${m}m" else "${m}m"
    } else "Estimating"

    val peakWatts = telemetry.sessionHistory.maxOfOrNull { it.watts }?.coerceAtLeast(telemetry.watts) ?: telemetry.watts
    val chartCeilingW = peakWatts.coerceAtLeast(15f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LumeColors.ScrimOverlay)
            .padding(LumeSpace.Xxl),
        verticalArrangement = Arrangement.spacedBy(LumeSpace.Lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "CHARGING TELEMETRY",
                    color = accentColor,
                    fontSize = 12.sp,
                    letterSpacing = 1.8.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${telemetry.percent}% · ${telemetry.chargingLabel}",
                        color = LumeColors.TextPrimary,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (telemetry.isOverheating) {
                        LumeStatusBadge(
                            text = "THERMAL GUARD",
                            fgColor = LumeColors.DangerRed,
                            bgColor = LumeColors.DangerRedBg
                        )
                    }
                }
            }
            LumeSecondaryPillButton(text = "Done", onClick = onClose)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Md)
        ) {
            MetricTile("POWER", String.format(Locale.US, "%.1f W", telemetry.watts), accentColor, Modifier.weight(1f))
            MetricTile(
                "TEMP",
                String.format(Locale.US, "%.1f °C", telemetry.tempC),
                if (telemetry.isOverheating) LumeColors.DangerRed else LumeColors.TextPrimary,
                Modifier.weight(1f)
            )
            MetricTile("TO FULL", timeFullStr, LumeColors.TextPrimary, Modifier.weight(1f))
            MetricTile(
                "V / mA",
                String.format(Locale.US, "%.2fV · %.0f", telemetry.voltageVolts, telemetry.currentMa),
                LumeColors.TextSecondary,
                Modifier.weight(1f)
            )
        }

        // Session Watts Graph Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(LumeRadius.Card))
                .background(LumeColors.CardSurface)
                .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Card))
                .padding(LumeSpace.Lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SESSION POWER CURVE",
                    color = LumeColors.TextSecondary,
                    fontSize = 11.5.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format(Locale.US, "Peak %.1f W", peakWatts),
                    color = accentColor,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(LumeSpace.Md))
            Box(modifier = Modifier.fillMaxSize()) {
                val samples = telemetry.sessionHistory
                if (samples.size < 2) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "COLLECTING POWER SAMPLES",
                            color = LumeColors.TextSecondary,
                            fontSize = 12.sp,
                            letterSpacing = 1.2.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Keep plugged in — wattage history plots live as battery telemetry updates",
                            color = LumeColors.TextMuted,
                            fontSize = 12.5.sp
                        )
                    }
                } else {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        for (i in 0..3) {
                            val y = h * (i / 3f)
                            drawLine(LumeColors.Divider, Offset(0f, y), Offset(w, y), strokeWidth = 1.5f)
                        }
                        val linePath = Path()
                        val areaPath = Path()
                        var lastX = 0f
                        var lastY = h
                        samples.forEachIndexed { idx, s ->
                            val x = w * (idx.toFloat() / (samples.size - 1).coerceAtLeast(1))
                            val y = h - (s.watts / chartCeilingW).coerceIn(0f, 1f) * (h * 0.88f)
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                areaPath.moveTo(x, h)
                                areaPath.lineTo(x, y)
                            } else {
                                linePath.lineTo(x, y)
                                areaPath.lineTo(x, y)
                            }
                            lastX = x
                            lastY = y
                        }
                        areaPath.lineTo(lastX, h)
                        areaPath.close()

                        val revealRight = (w * curveReveal.value).coerceIn(0f, w)
                        clipRect(right = revealRight) {
                            drawPath(
                                path = areaPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(accentColor.copy(alpha = 0.28f), Color.Transparent)
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = accentColor,
                                style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                            )
                        }
                        if (curveReveal.value > 0.92f) {
                            val dotAlpha = ((curveReveal.value - 0.92f) / 0.08f).coerceIn(0f, 1f)
                            drawCircle(accentColor.copy(alpha = 0.30f * dotAlpha), radius = 12f, center = Offset(lastX, lastY))
                            drawCircle(accentColor.copy(alpha = dotAlpha), radius = 5.5f, center = Offset(lastX, lastY))
                        }
                    }
                    Text(
                        text = String.format(Locale.US, "%.0fW", chartCeilingW),
                        color = LumeColors.TextMuted,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                    Text(
                        text = "0W",
                        color = LumeColors.TextMuted,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, valueColor: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(LumeRadius.Tile))
            .background(LumeColors.CardSurface)
            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Tile))
            .padding(LumeSpace.Md)
    ) {
        Text(
            text = label,
            color = LumeColors.TextMuted,
            fontSize = 10.5.sp,
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(LumeSpace.Xs))
        Text(
            text = value,
            color = valueColor,
            fontSize = 17.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}
