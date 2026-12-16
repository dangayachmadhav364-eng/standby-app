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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun ClassicAnalogFace(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos {
                nowMillis = System.currentTimeMillis()
            }
        }
    }

    val calendar = remember { Calendar.getInstance() }
    calendar.timeInMillis = nowMillis

    val millis = calendar.get(Calendar.MILLISECOND)
    val seconds = calendar.get(Calendar.SECOND) + millis / 1000f
    val minutes = calendar.get(Calendar.MINUTE) + seconds / 60f
    val hours = (calendar.get(Calendar.HOUR) % 12) + minutes / 60f

    val dayFormat = remember { SimpleDateFormat("EEEE", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    val dateObj = remember(nowMillis / 60_000L) { Date(nowMillis) }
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
            min(maxHeight.value * 0.88f, maxWidth.value * 0.48f).dp
        } else {
            min(maxWidth.value * 0.82f, maxHeight.value * 0.52f).dp
        }

        if (isLandscape) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                ClassicAnalogDial(
                    hours = hours,
                    minutes = minutes,
                    seconds = seconds,
                    accentColor = accentColor,
                    modifier = Modifier.size(dialSize)
                )
                Spacer(modifier = Modifier.width(44.dp))
                DateReadout(
                    dayLabel = dayLabel,
                    dateLabel = dateLabel,
                    accentColor = accentColor,
                    alignment = Alignment.Start
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ClassicAnalogDial(
                    hours = hours,
                    minutes = minutes,
                    seconds = seconds,
                    accentColor = accentColor,
                    modifier = Modifier.size(dialSize)
                )
                Spacer(modifier = Modifier.height(32.dp))
                DateReadout(
                    dayLabel = dayLabel,
                    dateLabel = dateLabel,
                    accentColor = accentColor,
                    alignment = Alignment.CenterHorizontally
                )
            }
        }
    }
}

@Composable
private fun DateReadout(
    dayLabel: String,
    dateLabel: String,
    accentColor: Color,
    alignment: Alignment.Horizontal
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = dayLabel,
            color = accentColor,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = dateLabel,
            color = Color(0xFFEAEAEA),
            fontSize = 36.sp,
            fontWeight = FontWeight.Light
        )
    }
}

@Composable
private fun ClassicAnalogDial(
    hours: Float,
    minutes: Float,
    seconds: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Subtle outer bezel ring
        drawCircle(
            color = Color(0xFF1F1F1F),
            radius = radius * 0.98f,
            center = center,
            style = Stroke(width = radius * 0.015f)
        )

        // 60 minute/hour indices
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
            val strokeWidth = when {
                isQuarter -> radius * 0.032f
                isHour -> radius * 0.022f
                else -> radius * 0.010f
            }
            val color = when {
                isQuarter -> Color(0xFFFFFFFF)
                isHour -> Color(0xFFD0D0D0)
                else -> Color(0xFF555555)
            }

            drawLine(
                color = color,
                start = Offset(
                    center.x + (innerR * cos(angleRad)).toFloat(),
                    center.y + (innerR * sin(angleRad)).toFloat()
                ),
                end = Offset(
                    center.x + (outerR * cos(angleRad)).toFloat(),
                    center.y + (outerR * sin(angleRad)).toFloat()
                ),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        // Hour hand
        val hourAngleRad = (hours * 30.0 - 90.0) * (PI / 180.0)
        drawLine(
            color = Color(0xFFF5F5F5),
            start = Offset(
                center.x - (radius * 0.12f * cos(hourAngleRad)).toFloat(),
                center.y - (radius * 0.12f * sin(hourAngleRad)).toFloat()
            ),
            end = Offset(
                center.x + (radius * 0.50f * cos(hourAngleRad)).toFloat(),
                center.y + (radius * 0.50f * sin(hourAngleRad)).toFloat()
            ),
            strokeWidth = radius * 0.048f,
            cap = StrokeCap.Round
        )

        // Minute hand
        val minuteAngleRad = (minutes * 6.0 - 90.0) * (PI / 180.0)
        drawLine(
            color = Color(0xFFFFFFFF),
            start = Offset(
                center.x - (radius * 0.14f * cos(minuteAngleRad)).toFloat(),
                center.y - (radius * 0.14f * sin(minuteAngleRad)).toFloat()
            ),
            end = Offset(
                center.x + (radius * 0.74f * cos(minuteAngleRad)).toFloat(),
                center.y + (radius * 0.74f * sin(minuteAngleRad)).toFloat()
            ),
            strokeWidth = radius * 0.032f,
            cap = StrokeCap.Round
        )

        // Continuously sweeping second hand with counterweight tail
        val secondAngleRad = (seconds * 6.0 - 90.0) * (PI / 180.0)
        drawLine(
            color = accentColor,
            start = Offset(
                center.x - (radius * 0.22f * cos(secondAngleRad)).toFloat(),
                center.y - (radius * 0.22f * sin(secondAngleRad)).toFloat()
            ),
            end = Offset(
                center.x + (radius * 0.84f * cos(secondAngleRad)).toFloat(),
                center.y + (radius * 0.84f * sin(secondAngleRad)).toFloat()
            ),
            strokeWidth = radius * 0.015f,
            cap = StrokeCap.Round
        )

        // Center pinion cap
        drawCircle(
            color = accentColor,
            radius = radius * 0.045f,
            center = center
        )
        drawCircle(
            color = Color.Black,
            radius = radius * 0.018f,
            center = center
        )
    }
}
