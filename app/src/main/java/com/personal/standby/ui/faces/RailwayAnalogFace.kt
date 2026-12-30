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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.personal.standby.prefs.BeatMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun DrawScope.drawStationBatonHand(
    center: Offset,
    angleRad: Double,
    length: Float,
    tailLength: Float,
    tipHalfWidth: Float,
    tailHalfWidth: Float,
    color: Color,
    shadowPath: Path,
    handPath: Path
) {
    val dx = cos(angleRad).toFloat()
    val dy = sin(angleRad).toFloat()
    val tx = -dy
    val ty = dx

    val tip = Offset(center.x + dx * length, center.y + dy * length)
    val tail = Offset(center.x - dx * tailLength, center.y - dy * tailLength)

    val sOx = 2.4f
    val sOy = 3.4f
    shadowPath.reset()
    shadowPath.moveTo(tip.x + tx * tipHalfWidth + sOx, tip.y + ty * tipHalfWidth + sOy)
    shadowPath.lineTo(tail.x + tx * tailHalfWidth + sOx, tail.y + ty * tailHalfWidth + sOy)
    shadowPath.lineTo(tail.x - tx * tailHalfWidth + sOx, tail.y - ty * tailHalfWidth + sOy)
    shadowPath.lineTo(tip.x - tx * tipHalfWidth + sOx, tip.y - ty * tipHalfWidth + sOy)
    shadowPath.close()
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.45f))

    handPath.reset()
    handPath.moveTo(tip.x + tx * tipHalfWidth, tip.y + ty * tipHalfWidth)
    handPath.lineTo(tail.x + tx * tailHalfWidth, tail.y + ty * tailHalfWidth)
    handPath.lineTo(tail.x - tx * tailHalfWidth, tail.y - ty * tailHalfWidth)
    handPath.lineTo(tip.x - tx * tipHalfWidth, tip.y - ty * tipHalfWidth)
    handPath.close()
    drawPath(handPath, color = color)
}

@Composable
fun RailwayAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shadowPath = remember { Path() }
    val handPath = remember { Path() }
    val brandPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(232, 234, 242)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val subPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.rgb(142, 146, 160)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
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

            // Crisp matte obsidian dial with subtle center depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF14151B), Color(0xFF0A0B0F), Color(0xFF040406)),
                    center = Offset(center.x, center.y - radius * 0.08f),
                    radius = radius * 1.12f
                ),
                radius = radius,
                center = center
            )

            // Brushed steel bezel rim
            drawCircle(
                color = Color(0xFF4B4F5E),
                radius = radius,
                center = center,
                style = Stroke(width = (radius * 0.020f).coerceAtLeast(2f))
            )
            drawCircle(
                color = Color(0xFF232630),
                radius = radius * 0.968f,
                center = center,
                style = Stroke(width = (radius * 0.008f).coerceAtLeast(1f))
            )

            // High-contrast Swiss station rectangular indices
            for (i in 0 until 60) {
                val rad = (i * 6.0 - 90.0) * (PI / 180.0)
                val isHour = i % 5 == 0
                val isQuarter = i % 15 == 0
                val innerR = when {
                    isQuarter -> radius * 0.71f
                    isHour -> radius * 0.73f
                    else -> radius * 0.845f
                }
                val outerR = radius * 0.935f
                drawLine(
                    color = if (isHour) Color(0xFFF5F6FA) else Color(0xFF9EA2B2),
                    start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                    end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                    strokeWidth = when {
                        isQuarter -> radius * 0.060f
                        isHour -> radius * 0.052f
                        else -> radius * 0.017f
                    },
                    cap = StrokeCap.Butt
                )
            }

            // Minimalist station dial signature
            brandPaint.textSize = (radius * 0.080f).coerceAtLeast(if (compact) 7.5f else 10f)
            subPaint.textSize = (radius * 0.042f).coerceAtLeast(if (compact) 5.5f else 7.5f)
            drawContext.canvas.nativeCanvas.drawText("LUME", center.x, center.y - radius * 0.31f, brandPaint)
            drawContext.canvas.nativeCanvas.drawText("RAILWAY", center.x, center.y - radius * 0.225f, subPaint)

            // Iconic slightly tapered flat-ended Swiss baton hands
            val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
            drawStationBatonHand(
                center = center,
                angleRad = hRad,
                length = radius * 0.56f,
                tailLength = radius * 0.16f,
                tipHalfWidth = radius * 0.028f,
                tailHalfWidth = radius * 0.040f,
                color = Color(0xFFF5F6FA),
                shadowPath = shadowPath,
                handPath = handPath
            )

            val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
            drawStationBatonHand(
                center = center,
                angleRad = mRad,
                length = radius * 0.82f,
                tailLength = radius * 0.19f,
                tipHalfWidth = radius * 0.020f,
                tailHalfWidth = radius * 0.032f,
                color = Color(0xFFF5F6FA),
                shadowPath = shadowPath,
                handPath = handPath
            )

            // Iconic continuously sweeping lollipop second hand with elevation shadow
            val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
            val sDx = cos(sRad).toFloat()
            val sDy = sin(sRad).toFloat()
            val tipCenter = Offset(center.x + radius * 0.64f * sDx, center.y + radius * 0.64f * sDy)
            val tailStart = Offset(center.x - radius * 0.25f * sDx, center.y - radius * 0.25f * sDy)

            drawLine(
                color = Color.Black.copy(alpha = 0.40f),
                start = Offset(tailStart.x + 2f, tailStart.y + 3f),
                end = Offset(tipCenter.x + 2f, tipCenter.y + 3f),
                strokeWidth = radius * 0.018f,
                cap = StrokeCap.Butt
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.40f),
                radius = radius * 0.070f,
                center = Offset(tipCenter.x + 2f, tipCenter.y + 3f)
            )

            drawLine(
                color = accentColor,
                start = tailStart,
                end = tipCenter,
                strokeWidth = radius * 0.018f,
                cap = StrokeCap.Butt
            )
            drawCircle(color = accentColor, radius = radius * 0.068f, center = tipCenter)

            // Multi-layer central metallic pinion cap
            drawCircle(color = Color(0xFF424656), radius = radius * 0.052f, center = center)
            drawCircle(color = accentColor, radius = radius * 0.038f, center = center)
            drawCircle(color = Color(0xFF0A0B0F), radius = radius * 0.014f, center = center)
        }
    }
}
