package com.personal.standby.ui.faces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import java.util.Calendar
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun SolarDigitalFace(
    accentColor: Color,
    secondEpoch: Long,
    use24Hour: Boolean = true,
    isOverheating: Boolean,
    modifier: Modifier = Modifier
) {
    val formatted = remember(secondEpoch, use24Hour) {
        TimeFormatHelper.formatEpoch(secondEpoch * 1000L, use24Hour)
    }
    val (hourOfDay, minuteOfDay) = remember(secondEpoch / 60L) {
        val cal = Calendar.getInstance().apply { time = Date(secondEpoch * 1000L) }
        cal.get(Calendar.HOUR_OF_DAY) to (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))
    }

    val (topColor, bottomColor, glowColor, phaseLabel) = when (hourOfDay) {
        in 5..8 -> SolarPalette(Color(0xFF3A1D0A), Color(0xFF0A0503), Color(0xFFFF8C42), "DAWN")
        in 9..16 -> SolarPalette(Color(0xFF0A2438), Color(0xFF030A12), Color(0xFF4CC9F0), "DAYLIGHT")
        in 17..20 -> SolarPalette(Color(0xFF3B1325), Color(0xFF0A0408), Color(0xFFFF5C8A), "DUSK")
        else -> SolarPalette(Color(0xFF0D1026), Color(0xFF000000), Color(0xFF6C8CFF), "NIGHT")
    }

    val bgModifier = if (isOverheating) {
        Modifier.background(Color.Black)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(topColor, bottomColor, Color.Black)))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(bgModifier)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val timeSp = min(maxWidth.value * 0.23f, maxHeight.value * 0.42f).coerceIn(50f, 156f)
        val secSp = (timeSp * 0.19f).coerceIn(17f, 28f)
        val arcWidth = min(maxWidth.value * 0.62f, 440f).dp
        val arcHeight = (arcWidth.value * 0.22f).coerceIn(54f, 96f).dp
        val dayProgress = (minuteOfDay / 1440f).coerceIn(0f, 1f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (!isOverheating) {
                Canvas(
                    modifier = Modifier
                        .width(arcWidth)
                        .height(arcHeight)
                ) {
                    val horizonY = size.height * 0.88f
                    val arcRadiusX = size.width * 0.42f
                    val arcRadiusY = size.height * 0.72f
                    val cx = size.width / 2f

                    // Subtle horizon rule
                    drawLine(
                        color = Color.White.copy(alpha = 0.14f),
                        start = Offset(size.width * 0.04f, horizonY),
                        end = Offset(size.width * 0.96f, horizonY),
                        strokeWidth = 1.5f,
                        cap = StrokeCap.Round
                    )

                    // Base solar arc track
                    val ovalTopLeft = Offset(cx - arcRadiusX, horizonY - arcRadiusY)
                    val ovalSize = Size(arcRadiusX * 2f, arcRadiusY * 2f)
                    drawArc(
                        color = Color.White.copy(alpha = 0.12f),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = ovalTopLeft,
                        size = ovalSize,
                        style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                    )

                    // Active elapsed solar progress arc
                    val sweep = 180f * dayProgress
                    drawArc(
                        color = accentColor.copy(alpha = 0.78f),
                        startAngle = 180f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = ovalTopLeft,
                        size = ovalSize,
                        style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                    )

                    // Sun/moon marker along the elliptical arc
                    val theta = PI * (1.0 - dayProgress)
                    val sunX = cx + (arcRadiusX * cos(theta)).toFloat()
                    val sunY = horizonY - (arcRadiusY * sin(theta)).toFloat()
                    val sunCenter = Offset(sunX, sunY)

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                            center = sunCenter,
                            radius = 28f
                        ),
                        radius = 28f,
                        center = sunCenter
                    )
                    drawCircle(
                        color = accentColor,
                        radius = 7f,
                        center = sunCenter
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 3.2f,
                        center = sunCenter
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(LumeRadius.Pill))
                    .background(Color.Black.copy(alpha = 0.35f))
                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(LumeRadius.Pill))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = if (isOverheating) "SOLAR · THERMAL SAFE" else phaseLabel,
                    color = accentColor,
                    fontSize = (timeSp * 0.10f).coerceIn(11.5f, 14f).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.6.sp,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "${formatted.hourCompact}:${formatted.minute}",
                color = LumeColors.TextPrimary,
                fontSize = timeSp.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-1.5).sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = formatted.second,
                    color = accentColor.copy(alpha = 0.90f),
                    fontSize = secSp.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1
                )
                if (formatted.amPm != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = formatted.amPm,
                        color = LumeColors.TextSecondary,
                        fontSize = (secSp * 0.72f).coerceIn(13f, 19f).sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private data class SolarPalette(
    val topColor: Color,
    val bottomColor: Color,
    val glowColor: Color,
    val phaseLabel: String
)
