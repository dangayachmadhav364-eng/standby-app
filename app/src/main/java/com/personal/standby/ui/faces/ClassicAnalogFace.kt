package com.personal.standby.ui.faces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.personal.standby.prefs.BeatMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun ClassicAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    modifier: Modifier = Modifier
) {
    val dayFormat = remember { SimpleDateFormat("EEEE", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val dateObj = remember(minuteEpoch) { Date(minuteEpoch * 60_000L) }
    val dayLabel = remember(dateObj) { dayFormat.format(dateObj).uppercase(Locale.getDefault()) }
    val dateLabel = remember(dateObj) { dateFormat.format(dateObj) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize: Dp = if (isLandscape) {
            min(maxHeight.value * 0.86f, maxWidth.value * 0.48f).dp
        } else {
            min(maxWidth.value * 0.82f, maxHeight.value * 0.52f).dp
        }

        if (isLandscape) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                ClassicDialCanvas(accentColor, beatMode, timeMillisProvider, Modifier.size(dialSize))
                Spacer(modifier = Modifier.width(44.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(dayLabel, color = accentColor, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(dateLabel, color = Color(0xFFEAEAEA), fontSize = 36.sp, fontWeight = FontWeight.Light)
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ClassicDialCanvas(accentColor, beatMode, timeMillisProvider, Modifier.size(dialSize))
                Spacer(modifier = Modifier.height(28.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(dayLabel, color = accentColor, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(dateLabel, color = Color(0xFFEAEAEA), fontSize = 36.sp, fontWeight = FontWeight.Light)
                }
            }
        }
    }
}

@Composable
private fun ClassicDialCanvas(
    accentColor: Color,
    beatMode: BeatMode,
    timeMillisProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        // Animation time read strictly in draw phase — zero recomposition per frame
        val angles = computeAnalogAngles(timeMillisProvider(), beatMode)
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = Color(0xFF1F1F1F),
            radius = radius * 0.98f,
            center = center,
            style = Stroke(width = radius * 0.015f)
        )

        for (i in 0 until 60) {
            val angleRad = (i * 6.0 - 90.0) * (PI / 180.0)
            val isQuarter = i % 15 == 0
            val isHour = i % 5 == 0
            val outerR = radius * 0.92f
            val innerR = when {
                isQuarter -> radius * 0.76f
                isHour -> radius * 0.80f
                else -> radius * 0.87f
            }
            val stroke = when {
                isQuarter -> radius * 0.032f
                isHour -> radius * 0.022f
                else -> radius * 0.010f
            }
            val color = when {
                isQuarter -> Color.White
                isHour -> Color(0xFFD0D0D0)
                else -> Color(0xFF555555)
            }
            drawLine(
                color = color,
                start = Offset(center.x + (innerR * cos(angleRad)).toFloat(), center.y + (innerR * sin(angleRad)).toFloat()),
                end = Offset(center.x + (outerR * cos(angleRad)).toFloat(), center.y + (outerR * sin(angleRad)).toFloat()),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }

        val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
        drawLine(
            color = Color(0xFFF5F5F5),
            start = Offset(center.x - (radius * 0.12f * cos(hRad)).toFloat(), center.y - (radius * 0.12f * sin(hRad)).toFloat()),
            end = Offset(center.x + (radius * 0.50f * cos(hRad)).toFloat(), center.y + (radius * 0.50f * sin(hRad)).toFloat()),
            strokeWidth = radius * 0.048f,
            cap = StrokeCap.Round
        )

        val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
        drawLine(
            color = Color.White,
            start = Offset(center.x - (radius * 0.14f * cos(mRad)).toFloat(), center.y - (radius * 0.14f * sin(mRad)).toFloat()),
            end = Offset(center.x + (radius * 0.74f * cos(mRad)).toFloat(), center.y + (radius * 0.74f * sin(mRad)).toFloat()),
            strokeWidth = radius * 0.032f,
            cap = StrokeCap.Round
        )

        val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
        drawLine(
            color = accentColor,
            start = Offset(center.x - (radius * 0.22f * cos(sRad)).toFloat(), center.y - (radius * 0.22f * sin(sRad)).toFloat()),
            end = Offset(center.x + (radius * 0.84f * cos(sRad)).toFloat(), center.y + (radius * 0.84f * sin(sRad)).toFloat()),
            strokeWidth = radius * 0.015f,
            cap = StrokeCap.Round
        )

        drawCircle(color = accentColor, radius = radius * 0.045f, center = center)
        drawCircle(color = Color.Black, radius = radius * 0.018f, center = center)
    }
}
