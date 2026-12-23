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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun WorldTimeAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    modifier: Modifier = Modifier
) {
    val zones = remember {
        listOf(
            "DEL" to "Asia/Kolkata",
            "LON" to "Europe/London",
            "NYC" to "America/New_York",
            "TYO" to "Asia/Tokyo"
        )
    }
    val zoneTimes = remember(minuteEpoch) {
        val d = Date(minuteEpoch * 60_000L)
        zones.map { (code, tzId) ->
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault()).apply {
                timeZone = TimeZone.getTimeZone(tzId)
            }
            code to fmt.format(d)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize = if (isLandscape) {
            min(maxHeight.value * 0.84f, maxWidth.value * 0.46f).dp
        } else {
            min(maxWidth.value * 0.78f, maxHeight.value * 0.48f).dp
        }

        val dial: @Composable () -> Unit = {
            Canvas(modifier = Modifier.size(dialSize)) {
                val now = timeMillisProvider()
                val angles = computeAnalogAngles(now, beatMode)
                val utcAngles = computeAnalogAngles(now, beatMode, TimeZone.getTimeZone("UTC"))
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer 24-hour ring
                drawCircle(Color(0xFF262626), radius * 0.96f, center, style = Stroke(radius * 0.02f))
                for (i in 0 until 24) {
                    val rad = (i * 15.0 - 90.0) * (PI / 180.0)
                    val isMajor = i % 6 == 0
                    drawLine(
                        color = if (isMajor) accentColor else Color(0xFF666666),
                        start = Offset(center.x + (radius * (if (isMajor) 0.80f else 0.87f) * cos(rad)).toFloat(), center.y + (radius * (if (isMajor) 0.80f else 0.87f) * sin(rad)).toFloat()),
                        end = Offset(center.x + (radius * 0.94f * cos(rad)).toFloat(), center.y + (radius * 0.94f * sin(rad)).toFloat()),
                        strokeWidth = if (isMajor) radius * 0.024f else radius * 0.010f
                    )
                }

                // 24h UTC GMT hand
                val utcHour24 = (((now % 86_400_000L) + 86_400_000L) % 86_400_000L) / 3_600_000.0
                val gmtRad = (utcHour24 * 15.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color(0xFF3A86FF),
                    start = center,
                    end = Offset(center.x + (radius * 0.68f * cos(gmtRad)).toFloat(), center.y + (radius * 0.68f * sin(gmtRad)).toFloat()),
                    strokeWidth = radius * 0.016f,
                    cap = StrokeCap.Round
                )

                // Local hour & minute hands
                val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = center,
                    end = Offset(center.x + (radius * 0.48f * cos(hRad)).toFloat(), center.y + (radius * 0.48f * sin(hRad)).toFloat()),
                    strokeWidth = radius * 0.044f,
                    cap = StrokeCap.Round
                )
                val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = center,
                    end = Offset(center.x + (radius * 0.72f * cos(mRad)).toFloat(), center.y + (radius * 0.72f * sin(mRad)).toFloat()),
                    strokeWidth = radius * 0.028f,
                    cap = StrokeCap.Round
                )

                // Continuous sweeping second hand
                val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = accentColor,
                    start = Offset(center.x - (radius * 0.20f * cos(sRad)).toFloat(), center.y - (radius * 0.20f * sin(sRad)).toFloat()),
                    end = Offset(center.x + (radius * 0.84f * cos(sRad)).toFloat(), center.y + (radius * 0.84f * sin(sRad)).toFloat()),
                    strokeWidth = radius * 0.014f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = accentColor, radius = radius * 0.04f, center = center)
            }
        }

        val zoneList: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                zoneTimes.forEach { (code, t) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(code, color = accentColor, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text(t, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
                    }
                }
            }
        }

        if (isLandscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.width(40.dp))
                zoneList()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.height(24.dp))
                zoneList()
            }
        }
    }
}
