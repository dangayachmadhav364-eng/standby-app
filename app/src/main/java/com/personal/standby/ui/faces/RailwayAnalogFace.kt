package com.personal.standby.ui.faces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.personal.standby.prefs.BeatMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun RailwayAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    timeMillisProvider: () -> Long,
    modifier: Modifier = Modifier
) {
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

            // High-contrast Swiss station rectangular indices
            for (i in 0 until 60) {
                val rad = (i * 6.0 - 90.0) * (PI / 180.0)
                val isHour = i % 5 == 0
                val innerR = if (isHour) radius * 0.72f else radius * 0.85f
                val outerR = radius * 0.94f
                drawLine(
                    color = if (isHour) Color.White else Color(0xFF9E9E9E),
                    start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                    end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                    strokeWidth = if (isHour) radius * 0.056f else radius * 0.018f,
                    cap = StrokeCap.Butt
                )
            }

            // Bold flat-ended baton hands
            val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = Color.White,
                start = Offset(center.x - (radius * 0.16f * cos(hRad)).toFloat(), center.y - (radius * 0.16f * sin(hRad)).toFloat()),
                end = Offset(center.x + (radius * 0.54f * cos(hRad)).toFloat(), center.y + (radius * 0.54f * sin(hRad)).toFloat()),
                strokeWidth = radius * 0.072f,
                cap = StrokeCap.Butt
            )

            val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = Color.White,
                start = Offset(center.x - (radius * 0.18f * cos(mRad)).toFloat(), center.y - (radius * 0.18f * sin(mRad)).toFloat()),
                end = Offset(center.x + (radius * 0.80f * cos(mRad)).toFloat(), center.y + (radius * 0.80f * sin(mRad)).toFloat()),
                strokeWidth = radius * 0.052f,
                cap = StrokeCap.Butt
            )

            // Iconic continuously sweeping lollipop second hand
            val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
            val tipCenter = Offset(
                center.x + (radius * 0.64f * cos(sRad)).toFloat(),
                center.y + (radius * 0.64f * sin(sRad)).toFloat()
            )
            drawLine(
                color = accentColor,
                start = Offset(center.x - (radius * 0.24f * cos(sRad)).toFloat(), center.y - (radius * 0.24f * sin(sRad)).toFloat()),
                end = tipCenter,
                strokeWidth = radius * 0.018f,
                cap = StrokeCap.Butt
            )
            drawCircle(color = accentColor, radius = radius * 0.068f, center = tipCenter)
            drawCircle(color = accentColor, radius = radius * 0.042f, center = center)
        }
    }
}
