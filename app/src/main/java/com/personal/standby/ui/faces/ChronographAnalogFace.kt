package com.personal.standby.ui.faces

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.prefs.BeatMode
import com.personal.standby.ui.theme.LumeColors
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun DrawScope.drawBezelPusher(
    center: Offset,
    radius: Float,
    hourPos: Float,
    depressed: Boolean,
    stemColor: Color,
    capColor: Color
) {
    val rad = (hourPos / 12.0) * 2.0 * PI - PI / 2.0
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    val tx = -dy
    val ty = dx

    val stemInner = radius * 0.96f
    val stemOuter = if (depressed) radius * 1.03f else radius * 1.07f

    drawLine(
        color = stemColor,
        start = Offset(center.x + dx * stemInner, center.y + dy * stemInner),
        end = Offset(center.x + dx * stemOuter, center.y + dy * stemOuter),
        strokeWidth = (radius * 0.055f).coerceAtLeast(4.5f),
        cap = StrokeCap.Butt
    )

    val capCx = center.x + dx * stemOuter
    val capCy = center.y + dy * stemOuter
    val halfCap = radius * 0.072f
    drawLine(
        color = capColor,
        start = Offset(capCx - tx * halfCap, capCy - ty * halfCap),
        end = Offset(capCx + tx * halfCap, capCy + ty * halfCap),
        strokeWidth = (radius * 0.044f).coerceAtLeast(4.2f),
        cap = StrokeCap.Round
    )
}

private fun formatChronoTenths(ms: Long): String {
    val totalTenths = ms.coerceAtLeast(0L) / 100L
    val tenths = totalTenths % 10L
    val totalSecs = totalTenths / 10L
    val secs = totalSecs % 60L
    val mins = (totalSecs / 60L) % 60L
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

@Composable
fun ChronographAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val running = ChronoStateHolder.running
    val onAccent = LumeColors.onAccentColor(accentColor)
    val latestLap = ChronoStateHolder.laps.firstOrNull()

    var readoutMs by remember { mutableLongStateOf(ChronoStateHolder.elapsedAt(System.currentTimeMillis())) }
    LaunchedEffect(running, ChronoStateHolder.accumulatedMs) {
        readoutMs = ChronoStateHolder.elapsedAt(System.currentTimeMillis())
        while (ChronoStateHolder.running) {
            delay(100L)
            readoutMs = ChronoStateHolder.elapsedAt(System.currentTimeMillis())
        }
    }

    val readoutText = formatChronoTenths(readoutMs)
    val tachyUnits = ChronoStateHolder.tachymeterUnitsPerHour(readoutMs)

    val tachymeterMarks = remember {
        listOf(
            60 to 60.0, 65 to 55.38, 70 to 51.43, 80 to 45.0,
            90 to 40.0, 100 to 36.0, 120 to 30.0, 150 to 24.0,
            180 to 20.0, 240 to 15.0, 300 to 12.0, 400 to 9.0, 500 to 7.2
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else Color.Black)
            .padding(horizontal = if (compact) 4.dp else 20.dp, vertical = if (compact) 4.dp else 16.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize = when {
            compact -> min(maxWidth.value, maxHeight.value) * 0.92f
            isLandscape -> min(maxHeight.value * 0.84f, maxWidth.value * 0.54f)
            else -> min(maxWidth.value * 0.82f, maxHeight.value * 0.54f)
        }.dp

        val dial: @Composable () -> Unit = {
            Canvas(modifier = Modifier.size(dialSize)) {
                val now = timeMillisProvider()
                val angles = computeAnalogAngles(now, beatMode)
                val chronoElapsedMs = ChronoStateHolder.elapsedAt(now)
                val chronoSecs = (chronoElapsedMs / 1000.0) % 60.0
                val chronoMins = (chronoElapsedMs / 60_000.0) % 30.0

                val radius = size.minDimension * 0.44f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Sculpted mechanical bezel pushers at 2 o'clock (Start/Pause) & 4 o'clock (Lap/Reset)
                drawBezelPusher(
                    center = center,
                    radius = radius,
                    hourPos = 2f,
                    depressed = running,
                    stemColor = Color(0xFF4A4A54),
                    capColor = if (running) accentColor else LumeColors.TextPrimary
                )
                drawBezelPusher(
                    center = center,
                    radius = radius,
                    hourPos = 4f,
                    depressed = false,
                    stemColor = Color(0xFF4A4A54),
                    capColor = if (running) accentColor else LumeColors.TextSecondary
                )

                // Outer bezel ring
                drawCircle(Color(0xFF282832), radius * 0.99f, center, style = Stroke(radius * 0.032f))

                // Tachymeter scale on outer bezel (hidden only on ultra-small compact cards)
                if (!compact) {
                    val tachyPaint = Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(160, 160, 174)
                        textAlign = Paint.Align.CENTER
                        textSize = (radius * 0.062f).coerceAtLeast(10f)
                    }
                    tachymeterMarks.forEach { (units, secPos) ->
                        val rad = (secPos * 6.0 - 90.0) * (PI / 180.0)
                        val tx = center.x + (radius * 1.07f * cos(rad)).toFloat()
                        val ty = center.y + (radius * 1.07f * sin(rad)).toFloat() -
                            (tachyPaint.descent() + tachyPaint.ascent()) / 2f
                        if (units in setOf(60, 80, 100, 120, 150, 180, 240, 300, 400, 500)) {
                            drawContext.canvas.nativeCanvas.drawText(units.toString(), tx, ty, tachyPaint)
                        }
                    }
                }

                // 60-minute inner track
                for (i in 0 until 60) {
                    val rad = (i * 6.0 - 90.0) * (PI / 180.0)
                    val isHour = i % 5 == 0
                    drawLine(
                        color = if (isHour) Color.White else Color(0xFF666672),
                        start = Offset(
                            center.x + (radius * (if (isHour) 0.78f else 0.85f) * cos(rad)).toFloat(),
                            center.y + (radius * (if (isHour) 0.78f else 0.85f) * sin(rad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (radius * 0.91f * cos(rad)).toFloat(),
                            center.y + (radius * 0.91f * sin(rad)).toFloat()
                        ),
                        strokeWidth = if (isHour) radius * 0.025f else radius * 0.009f,
                        cap = StrokeCap.Round
                    )
                }

                // 30-min chronograph subdial at 9 o'clock
                val leftSubCenter = Offset(center.x - radius * 0.38f, center.y)
                val subR = radius * 0.21f
                drawCircle(Color(0xFF111116), subR, leftSubCenter)
                drawCircle(Color(0xFF3A3A46), subR, leftSubCenter, style = Stroke(radius * 0.009f))
                val cMinRad = (chronoMins * 12.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = accentColor,
                    start = leftSubCenter,
                    end = Offset(
                        leftSubCenter.x + (subR * 0.8f * cos(cMinRad)).toFloat(),
                        leftSubCenter.y + (subR * 0.8f * sin(cMinRad)).toFloat()
                    ),
                    strokeWidth = radius * 0.015f,
                    cap = StrokeCap.Round
                )

                // Running seconds subdial at 3 o'clock
                val rightSubCenter = Offset(center.x + radius * 0.38f, center.y)
                drawCircle(Color(0xFF111116), subR, rightSubCenter)
                drawCircle(Color(0xFF3A3A46), subR, rightSubCenter, style = Stroke(radius * 0.009f))
                val runSecRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = rightSubCenter,
                    end = Offset(
                        rightSubCenter.x + (subR * 0.8f * cos(runSecRad)).toFloat(),
                        rightSubCenter.y + (subR * 0.8f * sin(runSecRad)).toFloat()
                    ),
                    strokeWidth = radius * 0.015f,
                    cap = StrokeCap.Round
                )

                val subLabelPaint = Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.LTGRAY
                    textAlign = Paint.Align.CENTER
                    textSize = radius * 0.075f
                }
                drawContext.canvas.nativeCanvas.drawText("30M", leftSubCenter.x, leftSubCenter.y + subR * 0.56f, subLabelPaint)
                drawContext.canvas.nativeCanvas.drawText("SEC", rightSubCenter.x, rightSubCenter.y + subR * 0.56f, subLabelPaint)

                // Main hour & minute hands
                val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - (radius * 0.10f * cos(hRad)).toFloat(), center.y - (radius * 0.10f * sin(hRad)).toFloat()),
                    end = Offset(center.x + (radius * 0.48f * cos(hRad)).toFloat(), center.y + (radius * 0.48f * sin(hRad)).toFloat()),
                    strokeWidth = radius * 0.044f,
                    cap = StrokeCap.Round
                )
                val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = Offset(center.x - (radius * 0.12f * cos(mRad)).toFloat(), center.y - (radius * 0.12f * sin(mRad)).toFloat()),
                    end = Offset(center.x + (radius * 0.72f * cos(mRad)).toFloat(), center.y + (radius * 0.72f * sin(mRad)).toFloat()),
                    strokeWidth = radius * 0.030f,
                    cap = StrokeCap.Round
                )

                // Central sweeping chrono hand
                val centralSec = if (running || ChronoStateHolder.accumulatedMs > 0L) chronoSecs.toFloat() else angles.seconds
                val sRad = (centralSec * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = accentColor,
                    start = Offset(center.x - (radius * 0.22f * cos(sRad)).toFloat(), center.y - (radius * 0.22f * sin(sRad)).toFloat()),
                    end = Offset(center.x + (radius * 0.86f * cos(sRad)).toFloat(), center.y + (radius * 0.86f * sin(sRad)).toFloat()),
                    strokeWidth = radius * 0.016f,
                    cap = StrokeCap.Round
                )

                drawCircle(color = accentColor, radius = radius * 0.046f, center = center)
                drawCircle(color = Color.Black, radius = radius * 0.018f, center = center)
            }
        }

        if (compact) {
            dial()
            return@BoxWithConstraints
        }

        val pusherControls: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    text = readoutText,
                    color = if (running) accentColor else LumeColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(LumeColors.ElevatedSurface)
                        .border(1.dp, if (running) accentColor else LumeColors.ElevatedBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )

                if (tachyUnits != null) {
                    Text(
                        text = "$tachyUnits U/H",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // 2 o'clock pusher: START / PAUSE
                Row(
                    modifier = Modifier
                        .widthIn(min = 128.dp)
                        .height(46.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (running) accentColor else LumeColors.ElevatedSurface)
                        .border(1.2.dp, if (running) accentColor else LumeColors.ElevatedBorder, RoundedCornerShape(999.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            ChronoStateHolder.toggle()
                            readoutMs = ChronoStateHolder.elapsedAt(System.currentTimeMillis())
                        }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (running) "PAUSE" else "START",
                        color = if (running) onAccent else LumeColors.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                // 4 o'clock pusher: LAP while running, RESET when paused
                Row(
                    modifier = Modifier
                        .widthIn(min = 128.dp)
                        .height(46.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(LumeColors.CardSurface)
                        .border(1.2.dp, if (running) accentColor else LumeColors.CardBorder, RoundedCornerShape(999.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (running) {
                                ChronoStateHolder.recordLap()
                            } else {
                                ChronoStateHolder.reset()
                                readoutMs = 0L
                            }
                        }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (running) "LAP" else "RESET",
                        color = if (running) accentColor else LumeColors.TextSecondary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                if (latestLap != null) {
                    Text(
                        text = "L${latestLap.number} · ${formatChronoTenths(latestLap.deltaMs)}",
                        color = LumeColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        if (isLandscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.width(28.dp))
                pusherControls()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.height(16.dp))
                pusherControls()
            }
        }
    }
}
