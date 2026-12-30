package com.personal.standby.ui.faces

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
import androidx.compose.ui.unit.dp
import com.personal.standby.prefs.BeatMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun DrawScope.drawMinimalTaperedHand(
    center: Offset,
    angleRad: Double,
    length: Float,
    tailLength: Float,
    baseHalfWidth: Float,
    tipHalfWidth: Float,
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

    val sOx = 1.8f
    val sOy = 2.6f
    shadowPath.reset()
    shadowPath.moveTo(tip.x + tx * tipHalfWidth + sOx, tip.y + ty * tipHalfWidth + sOy)
    shadowPath.lineTo(tail.x + tx * baseHalfWidth + sOx, tail.y + ty * baseHalfWidth + sOy)
    shadowPath.lineTo(tail.x - tx * baseHalfWidth + sOx, tail.y - ty * baseHalfWidth + sOy)
    shadowPath.lineTo(tip.x - tx * tipHalfWidth + sOx, tip.y - ty * tipHalfWidth + sOy)
    shadowPath.close()
    drawPath(shadowPath, color = Color.Black.copy(alpha = 0.38f))

    handPath.reset()
    handPath.moveTo(tip.x + tx * tipHalfWidth, tip.y + ty * tipHalfWidth)
    handPath.lineTo(tail.x + tx * baseHalfWidth, tail.y + ty * baseHalfWidth)
    handPath.lineTo(tail.x - tx * baseHalfWidth, tail.y - ty * baseHalfWidth)
    handPath.lineTo(tip.x - tx * tipHalfWidth, tip.y - ty * tipHalfWidth)
    handPath.close()
    drawPath(handPath, color = color)
}

@Composable
fun MinimalAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shadowPath = remember { Path() }
    val handPath = remember { Path() }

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

            // Whisper-subtle dark vignette dial fading to pure OLED black
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF121318), Color(0xFF08090C), Color(0xFF020203)),
                    center = Offset(center.x, center.y - radius * 0.08f),
                    radius = radius * 1.12f
                ),
                radius = radius,
                center = center
            )

            // Hairline precision bezel & chapter ring
            drawCircle(
                color = Color(0xFF31333E),
                radius = radius,
                center = center,
                style = Stroke(width = (radius * 0.009f).coerceAtLeast(1f))
            )
            drawCircle(
                color = Color(0xFF1D1F28),
                radius = radius * 0.90f,
                center = center,
                style = Stroke(width = (radius * 0.005f).coerceAtLeast(0.7f))
            )

            // Delicate low-contrast minute ticks
            for (i in 0 until 60) {
                if (i % 5 == 0) continue
                val rad = (i * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color(0xFF3E414E),
                    start = Offset(
                        center.x + (radius * 0.875f * cos(rad)).toFloat(),
                        center.y + (radius * 0.875f * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (radius * 0.90f * cos(rad)).toFloat(),
                        center.y + (radius * 0.90f * sin(rad)).toFloat()
                    ),
                    strokeWidth = (radius * 0.005f).coerceAtLeast(0.7f),
                    cap = StrokeCap.Round
                )
            }

            // 12 sculpted Bauhaus dot indices
            for (i in 0 until 12) {
                val rad = (i * 30.0 - 90.0) * (PI / 180.0)
                val r = radius * 0.885f
                val cx = center.x + (r * cos(rad)).toFloat()
                val cy = center.y + (r * sin(rad)).toFloat()
                val isQuarter = i % 3 == 0
                val dotRadius = when {
                    i == 0 -> radius * 0.030f
                    isQuarter -> radius * 0.023f
                    else -> radius * 0.012f
                }
                if (i == 0) {
                    drawCircle(
                        color = accentColor.copy(alpha = 0.28f),
                        radius = dotRadius * 1.9f,
                        center = Offset(cx, cy),
                        style = Stroke(width = (radius * 0.007f).coerceAtLeast(0.9f))
                    )
                }
                drawCircle(
                    color = when {
                        i == 0 -> accentColor
                        isQuarter -> Color(0xFFF2F3F7)
                        else -> Color(0xFFB4B7C4)
                    },
                    radius = dotRadius,
                    center = Offset(cx, cy)
                )
            }

            // Slender tapered hands with balanced counterweights
            val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
            drawMinimalTaperedHand(
                center = center,
                angleRad = hRad,
                length = radius * 0.50f,
                tailLength = radius * 0.11f,
                baseHalfWidth = radius * 0.018f,
                tipHalfWidth = radius * 0.007f,
                color = Color(0xFFF5F6FA),
                shadowPath = shadowPath,
                handPath = handPath
            )

            val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
            drawMinimalTaperedHand(
                center = center,
                angleRad = mRad,
                length = radius * 0.78f,
                tailLength = radius * 0.13f,
                baseHalfWidth = radius * 0.013f,
                tipHalfWidth = radius * 0.005f,
                color = Color(0xFFDDE0EA),
                shadowPath = shadowPath,
                handPath = handPath
            )

            // Continuous sweeping hair-thin second hand with open ring counterweight
            val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
            val sDx = cos(sRad).toFloat()
            val sDy = sin(sRad).toFloat()
            drawLine(
                color = accentColor,
                start = Offset(center.x - sDx * radius * 0.18f, center.y - sDy * radius * 0.18f),
                end = Offset(center.x + sDx * radius * 0.85f, center.y + sDy * radius * 0.85f),
                strokeWidth = (radius * 0.009f).coerceAtLeast(1.1f),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentColor,
                radius = (radius * 0.024f).coerceAtLeast(2.2f),
                center = Offset(center.x - sDx * radius * 0.13f, center.y - sDy * radius * 0.13f),
                style = Stroke(width = (radius * 0.008f).coerceAtLeast(1f))
            )

            // Precision multi-layer pinion cap
            drawCircle(color = Color(0xFF3E414E), radius = radius * 0.038f, center = center)
            drawCircle(color = accentColor, radius = radius * 0.025f, center = center)
            drawCircle(color = Color(0xFF0A0B0F), radius = radius * 0.010f, center = center)
        }
    }
}
