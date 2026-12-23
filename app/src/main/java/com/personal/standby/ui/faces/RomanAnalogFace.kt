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
import androidx.compose.ui.graphics.Color
import com.personal.standby.prefs.BeatMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun RomanAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    modifier: Modifier = Modifier
) {
    val numerals = remember { listOf("XII", "I", "II", "III", "IIII", "V", "VI", "VII", "VIII", "IX", "X", "XI") }
    val dayOfMonth = remember(minuteEpoch) {
        SimpleDateFormat("d", Locale.getDefault()).format(Date(minuteEpoch * 60_000L))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        val dialSize = (min(maxWidth.value, maxHeight.value) * 0.88f).dp
        Canvas(modifier = Modifier.size(dialSize)) {
            val angles = computeAnalogAngles(timeMillisProvider(), beatMode)
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Double chemin-de-fer railroad minute track
            drawCircle(Color(0xFF333333), radius * 0.96f, center, style = Stroke(radius * 0.008f))
            drawCircle(Color(0xFF333333), radius * 0.90f, center, style = Stroke(radius * 0.008f))
            for (i in 0 until 60) {
                val rad = (i * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = if (i % 5 == 0) Color(0xFFB8B8B8) else Color(0xFF444444),
                    start = Offset(center.x + (radius * 0.90f * cos(rad)).toFloat(), center.y + (radius * 0.90f * sin(rad)).toFloat()),
                    end = Offset(center.x + (radius * 0.96f * cos(rad)).toFloat(), center.y + (radius * 0.96f * sin(rad)).toFloat()),
                    strokeWidth = if (i % 5 == 0) radius * 0.016f else radius * 0.007f
                )
            }

            // Roman numerals
            val paint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.rgb(240, 236, 226)
                textAlign = Paint.Align.CENTER
                textSize = radius * 0.17f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val textR = radius * 0.74f
            numerals.forEachIndexed { idx, numeral ->
                val rad = (idx * 30.0 - 90.0) * (PI / 180.0)
                val x = center.x + (textR * cos(rad)).toFloat()
                val y = center.y + (textR * sin(rad)).toFloat() - (paint.descent() + paint.ascent()) / 2f
                drawContext.canvas.nativeCanvas.drawText(numeral, x, y, paint)
            }

            // Date aperture at 6 o'clock
            val datePaint = Paint().apply {
                isAntiAlias = true
                color = android.graphics.Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = radius * 0.11f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val dateY = center.y + radius * 0.44f
            drawContext.canvas.nativeCanvas.drawText(dayOfMonth, center.x, dateY, datePaint)

            // Breguet-inspired hour & minute hands
            val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = Color(0xFFF5F0E6),
                start = Offset(center.x - (radius * 0.10f * cos(hRad)).toFloat(), center.y - (radius * 0.10f * sin(hRad)).toFloat()),
                end = Offset(center.x + (radius * 0.48f * cos(hRad)).toFloat(), center.y + (radius * 0.48f * sin(hRad)).toFloat()),
                strokeWidth = radius * 0.036f,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color(0xFFF5F0E6),
                radius = radius * 0.045f,
                center = Offset(center.x + (radius * 0.34f * cos(hRad)).toFloat(), center.y + (radius * 0.34f * sin(hRad)).toFloat()),
                style = Stroke(radius * 0.014f)
            )

            val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = Color(0xFFF5F0E6),
                start = Offset(center.x - (radius * 0.12f * cos(mRad)).toFloat(), center.y - (radius * 0.12f * sin(mRad)).toFloat()),
                end = Offset(center.x + (radius * 0.72f * cos(mRad)).toFloat(), center.y + (radius * 0.72f * sin(mRad)).toFloat()),
                strokeWidth = radius * 0.024f,
                cap = StrokeCap.Round
            )

            // Sweeping second hand
            val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = accentColor,
                start = Offset(center.x - (radius * 0.20f * cos(sRad)).toFloat(), center.y - (radius * 0.20f * sin(sRad)).toFloat()),
                end = Offset(center.x + (radius * 0.85f * cos(sRad)).toFloat(), center.y + (radius * 0.85f * sin(sRad)).toFloat()),
                strokeWidth = radius * 0.012f,
                cap = StrokeCap.Round
            )

            drawCircle(color = accentColor, radius = radius * 0.036f, center = center)
        }
    }
}
