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
fun MinimalAnalogFace(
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

            // 12 Bauhaus dots only
            for (i in 0 until 12) {
                val rad = (i * 30.0 - 90.0) * (PI / 180.0)
                val r = radius * 0.88f
                val dotRadius = if (i % 3 == 0) radius * 0.026f else radius * 0.012f
                drawCircle(
                    color = if (i == 0) accentColor else Color(0xFFCCCCCC),
                    radius = dotRadius,
                    center = Offset(center.x + (r * cos(rad)).toFloat(), center.y + (r * sin(rad)).toFloat())
                )
            }

            // Ultra-thin hands
            val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = Color.White,
                start = center,
                end = Offset(center.x + (radius * 0.48f * cos(hRad)).toFloat(), center.y + (radius * 0.48f * sin(hRad)).toFloat()),
                strokeWidth = radius * 0.028f,
                cap = StrokeCap.Round
            )

            val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = Color(0xFFE0E0E0),
                start = center,
                end = Offset(center.x + (radius * 0.76f * cos(mRad)).toFloat(), center.y + (radius * 0.76f * sin(mRad)).toFloat()),
                strokeWidth = radius * 0.018f,
                cap = StrokeCap.Round
            )

            // Continuous sweeping hair-thin second hand
            val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
            drawLine(
                color = accentColor,
                start = Offset(center.x - (radius * 0.16f * cos(sRad)).toFloat(), center.y - (radius * 0.16f * sin(sRad)).toFloat()),
                end = Offset(center.x + (radius * 0.84f * cos(sRad)).toFloat(), center.y + (radius * 0.84f * sin(sRad)).toFloat()),
                strokeWidth = radius * 0.009f,
                cap = StrokeCap.Round
            )

            drawCircle(color = accentColor, radius = radius * 0.028f, center = center)
        }
    }
}
