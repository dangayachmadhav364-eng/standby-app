package com.personal.standby.ui.faces

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.dp
import com.personal.standby.prefs.BeatMode
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun DrawScope.drawBreguetHand(
    center: Offset,
    angleRad: Double,
    length: Float,
    tailLength: Float,
    ringOffsetFraction: Float,
    ringRadius: Float,
    shaftWidth: Float,
    handColor: Color,
    shadowPath: Path,
    handPath: Path
) {
    val dx = cos(angleRad).toFloat()
    val dy = sin(angleRad).toFloat()
    val tx = -dy
    val ty = dx

    val ringCenter = Offset(center.x + dx * (length * ringOffsetFraction), center.y + dy * (length * ringOffsetFraction))
    val shaftEnd = Offset(ringCenter.x - dx * ringRadius * 0.85f, ringCenter.y - dy * ringRadius * 0.85f)
    val tipStart = Offset(ringCenter.x + dx * ringRadius * 0.85f, ringCenter.y + dy * ringRadius * 0.85f)
    val tip = Offset(center.x + dx * length, center.y + dy * length)
    val tail = Offset(center.x - dx * tailLength, center.y - dy * tailLength)

    val sOx = 2f
    val sOy = 3f
    drawLine(
        color = Color.Black.copy(alpha = 0.42f),
        start = Offset(tail.x + sOx, tail.y + sOy),
        end = Offset(shaftEnd.x + sOx, shaftEnd.y + sOy),
        strokeWidth = shaftWidth,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.Black.copy(alpha = 0.42f),
        radius = ringRadius,
        center = Offset(ringCenter.x + sOx, ringCenter.y + sOy),
        style = Stroke(width = shaftWidth * 0.72f)
    )
    shadowPath.reset()
    shadowPath.moveTo(tip.x + sOx, tip.y + sOy)
    shadowPath.lineTo(tipStart.x + tx * (shaftWidth * 0.55f) + sOx, tipStart.y + ty * (shaftWidth * 0.55f) + sOy)
    shadowPath.lineTo(tipStart.x - tx * (shaftWidth * 0.55f) + sOx, tipStart.y - ty * (shaftWidth * 0.55f) + sOy)
    shadowPath.close()
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.42f))

    // Main shaft & counterweight
    drawLine(
        color = handColor,
        start = tail,
        end = shaftEnd,
        strokeWidth = shaftWidth,
        cap = StrokeCap.Round
    )
    // Open pomme / Breguet moon ring
    drawCircle(
        color = handColor,
        radius = ringRadius,
        center = ringCenter,
        style = Stroke(width = (shaftWidth * 0.68f).coerceAtLeast(1.6f))
    )
    // Tapered needle tip beyond the moon ring
    handPath.reset()
    handPath.moveTo(tip.x, tip.y)
    handPath.lineTo(tipStart.x + tx * (shaftWidth * 0.52f), tipStart.y + ty * (shaftWidth * 0.52f))
    handPath.lineTo(tipStart.x - tx * (shaftWidth * 0.52f), tipStart.y - ty * (shaftWidth * 0.52f))
    handPath.close()
    drawPath(handPath, color = handColor)
}

@Composable
fun RomanAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val locale = LocalLocale.current.platformLocale
    val numerals = remember { listOf("XII", "I", "II", "III", "IIII", "V", "VI", "VII", "VIII", "IX", "X", "XI") }
    val dayFormat = remember(locale) { SimpleDateFormat("d", locale) }
    val dayOfMonth = remember(minuteEpoch, locale) {
        dayFormat.format(Date(minuteEpoch * 60_000L))
    }

    val shadowPath = remember { Path() }
    val handPath = remember { Path() }
    val numeralPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(240, 236, 226)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
    }
    val brandPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(236, 232, 222)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }
    val subPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(156, 152, 146)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
    }
    val datePaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(245, 241, 232)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else Color.Black)
            .padding(all = if (compact) 4.dp else 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = (min(maxWidth.value, maxHeight.value) * if (compact) 0.94f else 0.88f).dp
        Canvas(modifier = Modifier.size(dialSize)) {
            val angles = computeAnalogAngles(timeMillisProvider(), beatMode)
            val radius = size.minDimension * 0.485f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Warm obsidian radial dial fading to OLED black at the rim
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF17161B), Color(0xFF0C0B0E), Color(0xFF040405)),
                    center = Offset(center.x, center.y - radius * 0.10f),
                    radius = radius * 1.12f
                ),
                radius = radius,
                center = center
            )

            // Delicate outer chamfered metallic rim
            drawCircle(
                color = Color(0xFF4A4744),
                radius = radius,
                center = center,
                style = Stroke(width = (radius * 0.014f).coerceAtLeast(1.4f))
            )

            // Subtle guilloché concentric rings inside the Roman numeral chapter
            for (rIdx in 1..4) {
                drawCircle(
                    color = Color(0xFF26242C).copy(alpha = 0.50f),
                    radius = radius * (0.14f + rIdx * 0.105f),
                    center = center,
                    style = Stroke(width = (radius * 0.004f).coerceAtLeast(0.7f))
                )
            }

            // Double chemin-de-fer railroad minute track
            drawCircle(Color(0xFF464348), radius * 0.945f, center, style = Stroke((radius * 0.008f).coerceAtLeast(1f)))
            drawCircle(Color(0xFF464348), radius * 0.880f, center, style = Stroke((radius * 0.008f).coerceAtLeast(1f)))
            for (i in 0 until 60) {
                val rad = (i * 6.0 - 90.0) * (PI / 180.0)
                val isHour = i % 5 == 0
                drawLine(
                    color = when {
                        i == 0 -> accentColor
                        isHour -> Color(0xFFD6D0C4)
                        else -> Color(0xFF565258)
                    },
                    start = Offset(center.x + (radius * 0.880f * cos(rad)).toFloat(), center.y + (radius * 0.880f * sin(rad)).toFloat()),
                    end = Offset(center.x + (radius * 0.945f * cos(rad)).toFloat(), center.y + (radius * 0.945f * sin(rad)).toFloat()),
                    strokeWidth = (radius * if (isHour) 0.016f else 0.007f).coerceAtLeast(if (isHour) 1.4f else 0.7f)
                )
            }

            // Inner chapter bezel framing the guilloché well
            drawCircle(Color(0xFF333036), radius * 0.595f, center, style = Stroke((radius * 0.006f).coerceAtLeast(0.8f)))

            // Roman numerals
            numeralPaint.textSize = (radius * 0.155f).coerceAtLeast(if (compact) 9f else 11f)
            val textR = radius * 0.735f
            numerals.forEachIndexed { idx, numeral ->
                val rad = (idx * 30.0 - 90.0) * (PI / 180.0)
                val x = center.x + (textR * cos(rad)).toFloat()
                val y = center.y + (textR * sin(rad)).toFloat() - (numeralPaint.descent() + numeralPaint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(numeral, x, y, numeralPaint)
            }

            // Signature micro-typography
            brandPaint.textSize = (radius * 0.082f).coerceAtLeast(if (compact) 7.5f else 10f)
            subPaint.textSize = (radius * 0.042f).coerceAtLeast(if (compact) 5.5f else 7.5f)
            drawContext.canvas.nativeCanvas.drawText("LUME", center.x, center.y - radius * 0.30f, brandPaint)
            drawContext.canvas.nativeCanvas.drawText("CLASSIQUE", center.x, center.y - radius * 0.215f, subPaint)

            // Framed mechanical date aperture at 6 o'clock
            val dateW = radius * 0.185f
            val dateH = radius * 0.145f
            val dateCenter = Offset(center.x, center.y + radius * 0.39f)
            val dateTopLeft = Offset(dateCenter.x - dateW / 2f, dateCenter.y - dateH / 2f)
            drawRoundRect(
                color = Color(0xFF070709),
                topLeft = dateTopLeft,
                size = Size(dateW, dateH),
                cornerRadius = CornerRadius(radius * 0.020f, radius * 0.020f)
            )
            drawRoundRect(
                color = Color(0xFF635F5A),
                topLeft = dateTopLeft,
                size = Size(dateW, dateH),
                cornerRadius = CornerRadius(radius * 0.020f, radius * 0.020f),
                style = Stroke(width = (radius * 0.011f).coerceAtLeast(1.1f))
            )
            datePaint.textSize = (radius * 0.090f).coerceAtLeast(if (compact) 7.5f else 10f)
            drawContext.canvas.nativeCanvas.drawText(
                dayOfMonth,
                dateCenter.x,
                dateCenter.y - (datePaint.descent() + datePaint.ascent()) / 2f,
                datePaint
            )

            // Breguet pomme hour & minute hands
            val ivoryHand = Color(0xFFF3EEE3)
            val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
            drawBreguetHand(
                center = center,
                angleRad = hRad,
                length = radius * 0.52f,
                tailLength = radius * 0.11f,
                ringOffsetFraction = 0.68f,
                ringRadius = radius * 0.044f,
                shaftWidth = (radius * 0.030f).coerceAtLeast(2.4f),
                handColor = ivoryHand,
                shadowPath = shadowPath,
                handPath = handPath
            )

            val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
            drawBreguetHand(
                center = center,
                angleRad = mRad,
                length = radius * 0.78f,
                tailLength = radius * 0.13f,
                ringOffsetFraction = 0.74f,
                ringRadius = radius * 0.036f,
                shaftWidth = (radius * 0.022f).coerceAtLeast(2f),
                handColor = ivoryHand,
                shadowPath = shadowPath,
                handPath = handPath
            )

            // Sweeping second hand with open ring counterweight
            val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
            val sDx = cos(sRad).toFloat()
            val sDy = sin(sRad).toFloat()
            drawLine(
                color = accentColor,
                start = Offset(center.x - sDx * radius * 0.22f, center.y - sDy * radius * 0.22f),
                end = Offset(center.x + sDx * radius * 0.86f, center.y + sDy * radius * 0.86f),
                strokeWidth = (radius * 0.012f).coerceAtLeast(1.4f),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentColor,
                radius = (radius * 0.030f).coerceAtLeast(2.6f),
                center = Offset(center.x - sDx * radius * 0.16f, center.y - sDy * radius * 0.16f),
                style = Stroke(width = (radius * 0.011f).coerceAtLeast(1.2f))
            )

            // Multi-layer central metallic pinion cap
            drawCircle(color = Color(0xFF4A4744), radius = radius * 0.048f, center = center)
            drawCircle(color = accentColor, radius = radius * 0.033f, center = center)
            drawCircle(color = Color(0xFF0A0A0D), radius = radius * 0.013f, center = center)
        }
    }
}
