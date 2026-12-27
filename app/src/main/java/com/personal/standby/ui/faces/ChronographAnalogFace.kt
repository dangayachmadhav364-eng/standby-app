package com.personal.standby.ui.faces

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.prefs.BeatMode
import com.personal.standby.ui.theme.LumeColors
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

private fun DrawScope.drawBezelPusher(
    center: Offset,
    radius: Float,
    hourPos: Float,
    depressed: Boolean,
    collarColor: Color,
    stemColor: Color,
    capColor: Color
) {
    val rad = (hourPos / 12.0) * 2.0 * PI - PI / 2.0
    val dx = cos(rad).toFloat()
    val dy = sin(rad).toFloat()
    val tx = -dy
    val ty = dx

    val collarInner = radius * 0.99f
    val collarOuter = radius * 1.032f
    val stemOuter = if (depressed) radius * 1.055f else radius * 1.095f

    // Metallic pusher collar
    drawLine(
        color = collarColor,
        start = Offset(center.x + dx * collarInner, center.y + dy * collarInner),
        end = Offset(center.x + dx * collarOuter, center.y + dy * collarOuter),
        strokeWidth = (radius * 0.088f).coerceAtLeast(6f),
        cap = StrokeCap.Butt
    )

    // Piston stem
    drawLine(
        color = stemColor,
        start = Offset(center.x + dx * collarOuter, center.y + dy * collarOuter),
        end = Offset(center.x + dx * stemOuter, center.y + dy * stemOuter),
        strokeWidth = (radius * 0.056f).coerceAtLeast(4.5f),
        cap = StrokeCap.Butt
    )

    // Wide fluted cap
    val capCx = center.x + dx * stemOuter
    val capCy = center.y + dy * stemOuter
    val halfCap = radius * 0.078f
    drawLine(
        color = capColor,
        start = Offset(capCx - tx * halfCap, capCy - ty * halfCap),
        end = Offset(capCx + tx * halfCap, capCy + ty * halfCap),
        strokeWidth = (radius * 0.044f).coerceAtLeast(4f),
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawWindingCrown(center: Offset, radius: Float) {
    val crownInner = radius * 1.00f
    val crownOuter = radius * 1.088f
    val crownHalfH = radius * 0.086f

    // Crown guards flanking 3 o'clock
    val guardColor = Color(0xFF2B2D38)
    drawLine(
        color = guardColor,
        start = Offset(center.x + radius * 0.99f, center.y - crownHalfH * 1.25f),
        end = Offset(center.x + radius * 1.045f, center.y - crownHalfH * 0.88f),
        strokeWidth = (radius * 0.038f).coerceAtLeast(3f),
        cap = StrokeCap.Round
    )
    drawLine(
        color = guardColor,
        start = Offset(center.x + radius * 0.99f, center.y + crownHalfH * 1.25f),
        end = Offset(center.x + radius * 1.045f, center.y + crownHalfH * 0.88f),
        strokeWidth = (radius * 0.038f).coerceAtLeast(3f),
        cap = StrokeCap.Round
    )

    // Crown body
    drawRoundRect(
        color = Color(0xFF474A57),
        topLeft = Offset(center.x + crownInner, center.y - crownHalfH),
        size = Size(crownOuter - crownInner, crownHalfH * 2f),
        cornerRadius = CornerRadius(radius * 0.022f, radius * 0.022f)
    )
    // Knurled ridges
    val ridgeCount = 5
    for (r in 0 until ridgeCount) {
        val frac = (r + 0.5f) / ridgeCount
        val ry = center.y - crownHalfH + frac * crownHalfH * 2f
        drawLine(
            color = Color(0xFF888C9E),
            start = Offset(center.x + crownInner + radius * 0.015f, ry),
            end = Offset(center.x + crownOuter - radius * 0.01f, ry),
            strokeWidth = (radius * 0.010f).coerceAtLeast(1f)
        )
    }
}

private fun DrawScope.drawSnailedSubdial(
    subCenter: Offset,
    subR: Float,
    tickCount: Int,
    majorStep: Int,
    accentTicks: Set<Int>,
    labels: List<Pair<Int, String>>,
    handAngleRad: Double,
    handColor: Color,
    accentColor: Color,
    labelPaint: Paint,
    compact: Boolean
) {
    // Recessed matte subdial well
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF151720), Color(0xFF0A0B0F)),
            center = subCenter,
            radius = subR
        ),
        radius = subR,
        center = subCenter
    )

    // Concentric azurage / snailing rings
    if (!compact) {
        for (ring in 1..4) {
            drawCircle(
                color = Color(0xFF232634).copy(alpha = 0.55f),
                radius = subR * (ring * 0.19f),
                center = subCenter,
                style = Stroke(width = (subR * 0.014f).coerceAtLeast(0.8f))
            )
        }
    }

    // Metallic chamfered rim
    drawCircle(
        color = Color(0xFF444858),
        radius = subR,
        center = subCenter,
        style = Stroke(width = (subR * 0.036f).coerceAtLeast(1.2f))
    )

    // Precision radial ticks
    val degPerTick = 360.0 / tickCount.toDouble()
    for (i in 0 until tickCount) {
        val rad = (i * degPerTick - 90.0) * (PI / 180.0)
        val isMajor = i % majorStep == 0
        val isAccent = i in accentTicks
        val innerFactor = when {
            isMajor -> 0.72f
            isAccent -> 0.75f
            else -> 0.83f
        }
        drawLine(
            color = when {
                isAccent -> accentColor
                isMajor -> Color(0xFFEAEAF2)
                else -> Color(0xFF6B6E80)
            },
            start = Offset(
                subCenter.x + (subR * innerFactor * cos(rad)).toFloat(),
                subCenter.y + (subR * innerFactor * sin(rad)).toFloat()
            ),
            end = Offset(
                subCenter.x + (subR * 0.93f * cos(rad)).toFloat(),
                subCenter.y + (subR * 0.93f * sin(rad)).toFloat()
            ),
            strokeWidth = when {
                isMajor || isAccent -> (subR * 0.038f).coerceAtLeast(1.3f)
                else -> (subR * 0.018f).coerceAtLeast(0.8f)
            },
            cap = StrokeCap.Round
        )
    }

    // Subdial numerals
    if (!compact) {
        labels.forEach { (tickIndex, text) ->
            val rad = (tickIndex * degPerTick - 90.0) * (PI / 180.0)
            val lx = subCenter.x + (subR * 0.50f * cos(rad)).toFloat()
            val ly = subCenter.y + (subR * 0.50f * sin(rad)).toFloat() -
                (labelPaint.descent() + labelPaint.ascent()) / 2f
            drawContext.canvas.nativeCanvas.drawText(text, lx, ly, labelPaint)
        }
    }

    // Tapered subdial hand with tail counterweight
    val dx = cos(handAngleRad).toFloat()
    val dy = sin(handAngleRad).toFloat()
    val tx = -dy
    val ty = dx
    val tip = Offset(subCenter.x + dx * subR * 0.80f, subCenter.y + dy * subR * 0.80f)
    val tail = Offset(subCenter.x - dx * subR * 0.22f, subCenter.y - dy * subR * 0.22f)
    val baseW = (subR * 0.068f).coerceAtLeast(1.8f)

    val handPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(subCenter.x + tx * baseW, subCenter.y + ty * baseW)
        lineTo(tail.x, tail.y)
        lineTo(subCenter.x - tx * baseW, subCenter.y - ty * baseW)
        close()
    }
    drawPath(handPath, color = handColor)
    drawCircle(color = Color(0xFFD0D4E0), radius = (subR * 0.11f).coerceAtLeast(2.2f), center = subCenter)
    drawCircle(color = Color(0xFF14151D), radius = (subR * 0.045f).coerceAtLeast(1f), center = subCenter)
}

private fun DrawScope.drawFacetedHand(
    center: Offset,
    angleRad: Double,
    length: Float,
    tailLength: Float,
    baseHalfWidth: Float,
    bodyColor: Color,
    lumeColor: Color
) {
    val dx = cos(angleRad).toFloat()
    val dy = sin(angleRad).toFloat()
    val tx = -dy
    val ty = dx

    val tip = Offset(center.x + dx * length, center.y + dy * length)
    val shoulder = Offset(center.x + dx * (length * 0.78f), center.y + dy * (length * 0.78f))
    val tail = Offset(center.x - dx * tailLength, center.y - dy * tailLength)

    // Subtle elevation shadow for depth over recessed subdials
    val shadowOffset = Offset(2.5f, 3.5f)
    val shadowPath = Path().apply {
        moveTo(tip.x + shadowOffset.x, tip.y + shadowOffset.y)
        lineTo(shoulder.x + tx * (baseHalfWidth * 0.72f) + shadowOffset.x, shoulder.y + ty * (baseHalfWidth * 0.72f) + shadowOffset.y)
        lineTo(tail.x + tx * (baseHalfWidth * 0.85f) + shadowOffset.x, tail.y + ty * (baseHalfWidth * 0.85f) + shadowOffset.y)
        lineTo(tail.x - tx * (baseHalfWidth * 0.85f) + shadowOffset.x, tail.y - ty * (baseHalfWidth * 0.85f) + shadowOffset.y)
        lineTo(shoulder.x - tx * (baseHalfWidth * 0.72f) + shadowOffset.x, shoulder.y - ty * (baseHalfWidth * 0.72f) + shadowOffset.y)
        close()
    }
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.45f))

    // Metallic faceted hand silhouette
    val handPath = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(shoulder.x + tx * (baseHalfWidth * 0.74f), shoulder.y + ty * (baseHalfWidth * 0.74f))
        lineTo(center.x + tx * baseHalfWidth, center.y + ty * baseHalfWidth)
        lineTo(tail.x + tx * (baseHalfWidth * 0.65f), tail.y + ty * (baseHalfWidth * 0.65f))
        lineTo(tail.x - tx * (baseHalfWidth * 0.65f), tail.y - ty * (baseHalfWidth * 0.65f))
        lineTo(center.x - tx * baseHalfWidth, center.y - ty * baseHalfWidth)
        lineTo(shoulder.x - tx * (baseHalfWidth * 0.74f), shoulder.y - ty * (baseHalfWidth * 0.74f))
        close()
    }
    drawPath(handPath, color = bodyColor)

    // Luminous Super-LumiNova center channel
    drawLine(
        color = lumeColor,
        start = Offset(center.x + dx * (length * 0.14f), center.y + dy * (length * 0.14f)),
        end = Offset(center.x + dx * (length * 0.75f), center.y + dy * (length * 0.75f)),
        strokeWidth = (baseHalfWidth * 0.85f).coerceAtLeast(2f),
        cap = StrokeCap.Round
    )
}

private fun formatChronoTenths(ms: Long): String {
    val totalTenths = ms.coerceAtLeast(0L) / 100L
    val tenths = totalTenths % 10L
    val totalSecs = totalTenths / 10L
    val secs = totalSecs % 60L
    val mins = (totalSecs / 60L) % 60L
    val hrs = totalSecs / 3600L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
    }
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
    val recentLaps = ChronoStateHolder.laps.take(3)
    val cadenceLabel = remember(beatMode) { ChronoStateHolder.movementCadenceLabel(beatMode) }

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
            500 to 7.2, 400 to 9.0, 300 to 12.0, 240 to 15.0,
            200 to 18.0, 180 to 20.0, 160 to 22.5, 150 to 24.0,
            135 to 26.67, 120 to 30.0, 110 to 32.73, 100 to 36.0,
            90 to 40.0, 85 to 42.35, 80 to 45.0, 75 to 48.0,
            70 to 51.43, 65 to 55.38, 60 to 60.0
        )
    }
    val majorTachySet = remember {
        setOf(500, 400, 300, 240, 200, 180, 150, 120, 100, 90, 80, 70, 65, 60)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else Color.Black)
            .padding(horizontal = if (compact) 4.dp else 18.dp, vertical = if (compact) 4.dp else 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize = when {
            compact -> min(maxWidth.value, maxHeight.value) * 0.94f
            isLandscape -> min(maxHeight.value * 0.90f, maxWidth.value * 0.58f)
            else -> min(maxWidth.value * 0.88f, maxHeight.value * 0.58f)
        }.dp

        val dialModifier = if (compact) {
            Modifier.size(dialSize)
        } else {
            Modifier
                .size(dialSize)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val outerR = min(size.width, size.height) * 0.44f
                        val dist = hypot(offset.x - cx, offset.y - cy)
                        if (dist >= outerR * 0.72f) {
                            val deg = Math.toDegrees(atan2((offset.y - cy).toDouble(), (offset.x - cx).toDouble()))
                            // 2 o'clock pusher sits at -30 deg; 4 o'clock pusher sits at +30 deg
                            when {
                                deg in -58.0..-6.0 -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    ChronoStateHolder.toggle()
                                    readoutMs = ChronoStateHolder.elapsedAt(System.currentTimeMillis())
                                }
                                deg in 6.0..58.0 -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (ChronoStateHolder.running) {
                                        ChronoStateHolder.recordLap()
                                    } else {
                                        ChronoStateHolder.reset()
                                        readoutMs = 0L
                                    }
                                }
                            }
                        }
                    }
                }
        }

        val dial: @Composable () -> Unit = {
            Canvas(modifier = dialModifier) {
                val now = timeMillisProvider()
                val angles = computeAnalogAngles(now, beatMode)
                val chronoElapsedMs = ChronoStateHolder.elapsedAt(now)
                val chronoSecs = (chronoElapsedMs / 1000.0) % 60.0
                val chronoMins = ChronoStateHolder.chronoMinutesAt(chronoElapsedMs)
                val chronoHours = ChronoStateHolder.chronoHoursAt(chronoElapsedMs)

                val cal = Calendar.getInstance().apply { timeInMillis = now }
                val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)

                val outerR = size.minDimension * 0.455f
                val dialR = outerR * (if (compact) 0.90f else 0.835f)
                val center = Offset(size.width / 2f, size.height / 2f)

                // 1. Sculpted 2 o'clock & 4 o'clock piston pushers + 3 o'clock knurled crown
                drawBezelPusher(
                    center = center,
                    radius = outerR,
                    hourPos = 2f,
                    depressed = running,
                    collarColor = Color(0xFF333642),
                    stemColor = Color(0xFF565A6B),
                    capColor = if (running) accentColor else Color(0xFFE6E8F0)
                )
                drawWindingCrown(center = center, radius = outerR)
                drawBezelPusher(
                    center = center,
                    radius = outerR,
                    hourPos = 4f,
                    depressed = false,
                    collarColor = Color(0xFF333642),
                    stemColor = Color(0xFF565A6B),
                    capColor = if (running) accentColor else Color(0xFFB4B8C8)
                )

                // 2. Stepped ceramic tachymeter bezel insert with metallic case chamfer
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1A1C25), Color(0xFF0E0F14)),
                        center = center,
                        radius = outerR
                    ),
                    radius = outerR,
                    center = center
                )
                drawCircle(
                    color = Color(0xFF4B4F60),
                    radius = outerR,
                    center = center,
                    style = Stroke(width = (outerR * 0.018f).coerceAtLeast(1.8f))
                )
                drawCircle(
                    color = Color(0xFF2B2E3B),
                    radius = dialR * 1.015f,
                    center = center,
                    style = Stroke(width = (outerR * 0.016f).coerceAtLeast(1.5f))
                )

                // Tachymeter scale markings + engraved bezel numerals
                if (!compact) {
                    val tachyPaint = Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(200, 204, 218)
                        textAlign = Paint.Align.CENTER
                        textSize = (outerR * 0.056f).coerceAtLeast(9.5f)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val tachyTitlePaint = Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(142, 146, 162)
                        textAlign = Paint.Align.CENTER
                        textSize = (outerR * 0.044f).coerceAtLeast(8f)
                        letterSpacing = 0.14f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val labelRad = (24.0 - 90.0) * (PI / 180.0)
                    val tTitleX = center.x + (outerR * 0.918f * cos(labelRad)).toFloat()
                    val tTitleY = center.y + (outerR * 0.918f * sin(labelRad)).toFloat() -
                        (tachyTitlePaint.descent() + tachyTitlePaint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText("TACHY", tTitleX, tTitleY, tachyTitlePaint)

                    tachymeterMarks.forEach { (units, secPos) ->
                        val rad = (secPos * 6.0 - 90.0) * (PI / 180.0)
                        val dotX = center.x + (outerR * 0.858f * cos(rad)).toFloat()
                        val dotY = center.y + (outerR * 0.858f * sin(rad)).toFloat()
                        drawCircle(
                            color = if (units == 60 || units == 120 || units == 300 || units == 500) accentColor else Color(0xFF8C90A4),
                            radius = (outerR * 0.0085f).coerceAtLeast(1.4f),
                            center = Offset(dotX, dotY)
                        )
                        if (units in majorTachySet) {
                            val tx = center.x + (outerR * 0.928f * cos(rad)).toFloat()
                            val ty = center.y + (outerR * 0.928f * sin(rad)).toFloat() -
                                (tachyPaint.descent() + tachyPaint.ascent()) / 2f
                            drawContext.canvas.nativeCanvas.drawText(units.toString(), tx, ty, tachyPaint)
                        }
                    }
                }

                // 3. Deep charcoal radial sunburst main dial
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF171923), Color(0xFF0C0D12), Color(0xFF050508)),
                        center = Offset(center.x, center.y - dialR * 0.12f),
                        radius = dialR * 1.1f
                    ),
                    radius = dialR,
                    center = center
                )

                // Stepped chapter ring border
                drawCircle(
                    color = Color(0xFF282B38),
                    radius = dialR * 0.965f,
                    center = center,
                    style = Stroke(width = (dialR * 0.009f).coerceAtLeast(1f))
                )
                drawCircle(
                    color = Color(0xFF1E202B),
                    radius = dialR * 0.865f,
                    center = center,
                    style = Stroke(width = (dialR * 0.007f).coerceAtLeast(0.8f))
                )

                // 4. Precision 1/5th-second railway track (300 ticks full, 60 ticks compact)
                val totalSubTicks = if (compact) 60 else 300
                val stepDeg = 360.0 / totalSubTicks.toDouble()
                for (i in 0 until totalSubTicks) {
                    val rad = (i * stepDeg - 90.0) * (PI / 180.0)
                    val isSecond = if (compact) true else (i % 5 == 0)
                    val secIdx = if (compact) i else (i / 5)
                    val isFiveSec = isSecond && (secIdx % 5 == 0)
                    val innerF = when {
                        isFiveSec -> 0.875f
                        isSecond -> 0.895f
                        else -> 0.925f
                    }
                    drawLine(
                        color = when {
                            isFiveSec -> Color(0xFFF0F2FA)
                            isSecond -> Color(0xFF9EA2B5)
                            else -> Color(0xFF474A5A)
                        },
                        start = Offset(
                            center.x + (dialR * innerF * cos(rad)).toFloat(),
                            center.y + (dialR * innerF * sin(rad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (dialR * 0.960f * cos(rad)).toFloat(),
                            center.y + (dialR * 0.960f * sin(rad)).toFloat()
                        ),
                        strokeWidth = when {
                            isFiveSec -> (dialR * 0.017f).coerceAtLeast(1.8f)
                            isSecond -> (dialR * 0.009f).coerceAtLeast(1.0f)
                            else -> (dialR * 0.005f).coerceAtLeast(0.6f)
                        },
                        cap = StrokeCap.Butt
                    )
                }

                // 5. Applied beveled metallic baton hour indices + luminous pips
                for (h in 0 until 12) {
                    val rad = (h * 30.0 - 90.0) * (PI / 180.0)
                    val dx = cos(rad).toFloat()
                    val dy = sin(rad).toFloat()
                    val tx = -dy
                    val ty = dx

                    val outerIdx = dialR * 0.855f
                    val innerIdx = when (h) {
                        0 -> dialR * 0.675f
                        3, 6, 9 -> dialR * 0.775f // shortened cleanly around tri-compax subdials
                        else -> dialR * 0.705f
                    }

                    // Luminous outer chapter pip
                    drawCircle(
                        color = if (h == 0) accentColor else Color(0xFFDDE2F0),
                        radius = (dialR * if (h == 0) 0.020f else 0.013f).coerceAtLeast(1.6f),
                        center = Offset(center.x + dx * (dialR * 0.915f), center.y + dy * (dialR * 0.915f))
                    )

                    if (h == 0) {
                        // Signature double baton at 12 o'clock
                        val offsetSpread = dialR * 0.028f
                        for (sign in listOf(-1f, 1f)) {
                            val ox = tx * offsetSpread * sign
                            val oy = ty * offsetSpread * sign
                            drawLine(
                                color = Color(0xFF565A6D),
                                start = Offset(center.x + dx * innerIdx + ox, center.y + dy * innerIdx + oy),
                                end = Offset(center.x + dx * outerIdx + ox, center.y + dy * outerIdx + oy),
                                strokeWidth = (dialR * 0.034f).coerceAtLeast(3.2f),
                                cap = StrokeCap.Butt
                            )
                            drawLine(
                                color = Color(0xFFF6F7FC),
                                start = Offset(center.x + dx * (innerIdx + dialR * 0.015f) + ox, center.y + dy * (innerIdx + dialR * 0.015f) + oy),
                                end = Offset(center.x + dx * (outerIdx - dialR * 0.015f) + ox, center.y + dy * (outerIdx - dialR * 0.015f) + oy),
                                strokeWidth = (dialR * 0.018f).coerceAtLeast(1.8f),
                                cap = StrokeCap.Butt
                            )
                        }
                    } else {
                        drawLine(
                            color = Color(0xFF525668),
                            start = Offset(center.x + dx * innerIdx, center.y + dy * innerIdx),
                            end = Offset(center.x + dx * outerIdx, center.y + dy * outerIdx),
                            strokeWidth = (dialR * 0.036f).coerceAtLeast(3.2f),
                            cap = StrokeCap.Butt
                        )
                        drawLine(
                            color = Color(0xFFF2F4FB),
                            start = Offset(center.x + dx * (innerIdx + dialR * 0.014f), center.y + dy * (innerIdx + dialR * 0.014f)),
                            end = Offset(center.x + dx * (outerIdx - dialR * 0.014f), center.y + dy * (outerIdx - dialR * 0.014f)),
                            strokeWidth = (dialR * 0.018f).coerceAtLeast(1.8f),
                            cap = StrokeCap.Butt
                        )
                    }
                }

                // 6. Upper dial horological signature (12 o'clock)
                if (!compact) {
                    val brandPaint = Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(242, 244, 250)
                        textAlign = Paint.Align.CENTER
                        textSize = (dialR * 0.095f).coerceAtLeast(11f)
                        letterSpacing = 0.24f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val subBrandPaint = Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(154, 158, 174)
                        textAlign = Paint.Align.CENTER
                        textSize = (dialR * 0.048f).coerceAtLeast(8f)
                        letterSpacing = 0.16f
                    }
                    val cadencePaint = Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(120, 124, 140)
                        textAlign = Paint.Align.CENTER
                        textSize = (dialR * 0.040f).coerceAtLeast(7.5f)
                        letterSpacing = 0.12f
                    }
                    drawContext.canvas.nativeCanvas.drawText("LUME", center.x, center.y - dialR * 0.44f, brandPaint)
                    drawContext.canvas.nativeCanvas.drawText("CHRONOGRAPH", center.x, center.y - dialR * 0.34f, subBrandPaint)
                    drawContext.canvas.nativeCanvas.drawText(cadenceLabel, center.x, center.y - dialR * 0.265f, cadencePaint)
                }

                // 7. Framed mechanical Date Window at 4:30
                if (!compact) {
                    val dateRad = (45.0) * (PI / 180.0) // 4:30 position
                    val dateCenter = Offset(
                        center.x + (dialR * 0.565f * cos(dateRad)).toFloat(),
                        center.y + (dialR * 0.565f * sin(dateRad)).toFloat()
                    )
                    val dateW = dialR * 0.165f
                    val dateH = dialR * 0.135f
                    val dateTopLeft = Offset(dateCenter.x - dateW / 2f, dateCenter.y - dateH / 2f)
                    drawRoundRect(
                        color = Color(0xFF07080B),
                        topLeft = dateTopLeft,
                        size = Size(dateW, dateH),
                        cornerRadius = CornerRadius(dialR * 0.022f, dialR * 0.022f)
                    )
                    drawRoundRect(
                        color = Color(0xFF5A5E70),
                        topLeft = dateTopLeft,
                        size = Size(dateW, dateH),
                        cornerRadius = CornerRadius(dialR * 0.022f, dialR * 0.022f),
                        style = Stroke(width = (dialR * 0.012f).coerceAtLeast(1.2f))
                    )
                    val datePaint = Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.rgb(245, 246, 252)
                        textAlign = Paint.Align.CENTER
                        textSize = (dialR * 0.088f).coerceAtLeast(10f)
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        dayOfMonth.toString(),
                        dateCenter.x,
                        dateCenter.y - (datePaint.descent() + datePaint.ascent()) / 2f,
                        datePaint
                    )
                }

                // 8. Classic Tri-Compax Recessed Snailed Subdials (9, 6, and 3 o'clock)
                val subR = dialR * 0.228f
                val subOffset = dialR * 0.445f
                val subNumPaint = Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.rgb(194, 198, 212)
                    textAlign = Paint.Align.CENTER
                    textSize = (subR * 0.28f).coerceAtLeast(8.5f)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }

                // 9 o'clock: 30-Minute Chronograph Counter (accented 3/6/9-min telephone sector markers)
                drawSnailedSubdial(
                    subCenter = Offset(center.x - subOffset, center.y),
                    subR = subR,
                    tickCount = 30,
                    majorStep = 5,
                    accentTicks = setOf(3, 6, 9),
                    labels = listOf(0 to "30", 10 to "10", 20 to "20"),
                    handAngleRad = (chronoMins * 12.0 - 90.0) * (PI / 180.0),
                    handColor = accentColor,
                    accentColor = accentColor,
                    labelPaint = subNumPaint,
                    compact = compact
                )

                // 6 o'clock: 12-Hour Chronograph Totalizer
                drawSnailedSubdial(
                    subCenter = Offset(center.x, center.y + subOffset),
                    subR = subR,
                    tickCount = 24,
                    majorStep = 2,
                    accentTicks = setOf(0),
                    labels = listOf(0 to "12", 6 to "3", 12 to "6", 18 to "9"),
                    handAngleRad = (chronoHours * 30.0 - 90.0) * (PI / 180.0),
                    handColor = accentColor,
                    accentColor = accentColor,
                    labelPaint = subNumPaint,
                    compact = compact
                )

                // 3 o'clock: Continuous Running Seconds
                drawSnailedSubdial(
                    subCenter = Offset(center.x + subOffset, center.y),
                    subR = subR,
                    tickCount = 60,
                    majorStep = 5,
                    accentTicks = setOf(0),
                    labels = listOf(0 to "60", 20 to "20", 40 to "40"),
                    handAngleRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0),
                    handColor = Color(0xFFF2F4FA),
                    accentColor = accentColor,
                    labelPaint = subNumPaint,
                    compact = compact
                )

                // 9. Faceted Luminous Hour & Minute Hands
                val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
                drawFacetedHand(
                    center = center,
                    angleRad = hRad,
                    length = dialR * 0.52f,
                    tailLength = dialR * 0.13f,
                    baseHalfWidth = dialR * 0.034f,
                    bodyColor = Color(0xFFB4B8C6),
                    lumeColor = Color(0xFFFFFFFF)
                )

                val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
                drawFacetedHand(
                    center = center,
                    angleRad = mRad,
                    length = dialR * 0.78f,
                    tailLength = dialR * 0.15f,
                    baseHalfWidth = dialR * 0.025f,
                    bodyColor = Color(0xFFC4C8D6),
                    lumeColor = Color(0xFFFFFFFF)
                )

                // 10. Counterweighted Central Chronograph Sweep Hand + Luminous Arrow Tip
                val centralSec = if (running || ChronoStateHolder.accumulatedMs > 0L) chronoSecs.toFloat() else angles.seconds
                val sRad = (centralSec * 6.0 - 90.0) * (PI / 180.0)
                val sDx = cos(sRad).toFloat()
                val sDy = sin(sRad).toFloat()
                val sTx = -sDy
                val sTy = sDx

                // Open teardrop counterweight tail
                val counterCenter = Offset(center.x - sDx * dialR * 0.19f, center.y - sDy * dialR * 0.19f)
                drawLine(
                    color = accentColor,
                    start = Offset(center.x - sDx * dialR * 0.25f, center.y - sDy * dialR * 0.25f),
                    end = Offset(center.x + sDx * dialR * 0.90f, center.y + sDy * dialR * 0.90f),
                    strokeWidth = (dialR * 0.015f).coerceAtLeast(1.8f),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = accentColor,
                    radius = (dialR * 0.036f).coerceAtLeast(3.2f),
                    center = counterCenter,
                    style = Stroke(width = (dialR * 0.014f).coerceAtLeast(1.6f))
                )

                // Luminous arrow pointer near tip
                val arrowTip = Offset(center.x + sDx * dialR * 0.84f, center.y + sDy * dialR * 0.84f)
                val arrowBase = Offset(center.x + sDx * dialR * 0.72f, center.y + sDy * dialR * 0.72f)
                val arrowW = dialR * 0.026f
                val arrowPath = Path().apply {
                    moveTo(arrowTip.x, arrowTip.y)
                    lineTo(arrowBase.x + sTx * arrowW, arrowBase.y + sTy * arrowW)
                    lineTo(arrowBase.x - sTx * arrowW, arrowBase.y - sTy * arrowW)
                    close()
                }
                drawPath(arrowPath, color = accentColor)
                drawCircle(
                    color = Color.White,
                    radius = (dialR * 0.013f).coerceAtLeast(1.4f),
                    center = Offset(center.x + sDx * dialR * 0.76f, center.y + sDy * dialR * 0.76f)
                )

                // Multi-layer central metallic pinion cap
                drawCircle(color = Color(0xFF424656), radius = dialR * 0.056f, center = center)
                drawCircle(color = accentColor, radius = dialR * 0.040f, center = center)
                drawCircle(color = Color(0xFF0A0B0F), radius = dialR * 0.016f, center = center)
            }
        }

        if (compact) {
            dial()
            return@BoxWithConstraints
        }

        val pusherControls: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        .widthIn(min = 132.dp)
                        .height(44.dp)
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
                        .widthIn(min = 132.dp)
                        .height(44.dp)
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

                if (recentLaps.isNotEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        recentLaps.forEach { lap ->
                            Text(
                                text = "L${lap.number} · ${formatChronoTenths(lap.deltaMs)}",
                                color = if (lap == recentLaps.first()) LumeColors.TextPrimary else LumeColors.TextMuted,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        if (isLandscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.width(24.dp))
                pusherControls()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.height(14.dp))
                pusherControls()
            }
        }
    }
}
