package com.personal.standby.ui.faces

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.prefs.BeatMode
import com.personal.standby.ui.theme.LumeColors
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun WorldTimeAnalogFace(
    accentColor: Color,
    beatMode: BeatMode = BeatMode.CONTINUOUS,
    use24Hour: Boolean = true,
    worldTimeCitiesCsv: String = WorldTimeCatalog.DEFAULT_CSV,
    onCycleCity: ((Int) -> Unit)? = null,
    compact: Boolean = false,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    modifier: Modifier = Modifier
) {
    val cities = remember(worldTimeCitiesCsv) { WorldTimeCatalog.resolveCities(worldTimeCitiesCsv) }
    val epochMs = minuteEpoch * 60_000L
    val zoneEntries = remember(cities, minuteEpoch, use24Hour) {
        cities.map { city ->
            val tz = TimeZone.getTimeZone(city.timeZoneId)
            Triple(
                city,
                TimeFormatHelper.formatShortTime(epochMs, use24Hour, tz),
                Pair(WorldTimeCatalog.formatUtcOffset(tz, epochMs), WorldTimeCatalog.isDaytime(tz, epochMs))
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else Color.Black)
            .padding(if (compact) 4.dp else 24.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val dialSize = when {
            compact -> min(maxWidth.value, maxHeight.value) * 0.90f
            isLandscape -> min(maxHeight.value * 0.84f, maxWidth.value * 0.46f)
            else -> min(maxWidth.value * 0.78f, maxHeight.value * 0.48f)
        }.dp

        val dial: @Composable () -> Unit = {
            Canvas(modifier = Modifier.size(dialSize)) {
                val now = timeMillisProvider()
                val angles = computeAnalogAngles(now, beatMode)
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer 24-hour ring
                drawCircle(Color(0xFF262630), radius * 0.96f, center, style = Stroke(radius * 0.02f))
                for (i in 0 until 24) {
                    val rad = (i * 15.0 - 90.0) * (PI / 180.0)
                    val isMajor = i % 6 == 0
                    drawLine(
                        color = if (isMajor) accentColor else Color(0xFF666672),
                        start = Offset(
                            center.x + (radius * (if (isMajor) 0.80f else 0.87f) * cos(rad)).toFloat(),
                            center.y + (radius * (if (isMajor) 0.80f else 0.87f) * sin(rad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (radius * 0.94f * cos(rad)).toFloat(),
                            center.y + (radius * 0.94f * sin(rad)).toFloat()
                        ),
                        strokeWidth = if (isMajor) radius * 0.024f else radius * 0.010f
                    )
                }

                // 24h UTC GMT hand
                val utcHour24 = (((now % 86_400_000L) + 86_400_000L) % 86_400_000L) / 3_600_000.0
                val gmtRad = (utcHour24 * 15.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color(0xFF3A86FF),
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.68f * cos(gmtRad)).toFloat(),
                        center.y + (radius * 0.68f * sin(gmtRad)).toFloat()
                    ),
                    strokeWidth = radius * 0.016f,
                    cap = StrokeCap.Round
                )

                // Local hour & minute hands
                val hRad = (angles.hours * 30.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.48f * cos(hRad)).toFloat(),
                        center.y + (radius * 0.48f * sin(hRad)).toFloat()
                    ),
                    strokeWidth = radius * 0.044f,
                    cap = StrokeCap.Round
                )
                val mRad = (angles.minutes * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = Color.White,
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.72f * cos(mRad)).toFloat(),
                        center.y + (radius * 0.72f * sin(mRad)).toFloat()
                    ),
                    strokeWidth = radius * 0.028f,
                    cap = StrokeCap.Round
                )

                // Second hand
                val sRad = (angles.seconds * 6.0 - 90.0) * (PI / 180.0)
                drawLine(
                    color = accentColor,
                    start = Offset(
                        center.x - (radius * 0.20f * cos(sRad)).toFloat(),
                        center.y - (radius * 0.20f * sin(sRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (radius * 0.84f * cos(sRad)).toFloat(),
                        center.y + (radius * 0.84f * sin(sRad)).toFloat()
                    ),
                    strokeWidth = radius * 0.014f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = accentColor, radius = radius * 0.04f, center = center)
            }
        }

        if (compact) {
            dial()
            return@BoxWithConstraints
        }

        val zoneList: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                zoneEntries.forEachIndexed { idx, (city, timeText, meta) ->
                    val (offsetText, isDay) = meta
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = onCycleCity != null) { onCycleCity?.invoke(idx) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isDay) accentColor else Color(0xFF3A86FF))
                        )
                        Column {
                            Text(
                                text = city.code,
                                color = accentColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                text = offsetText,
                                color = LumeColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = timeText,
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Light
                        )
                    }
                }
                if (onCycleCity != null) {
                    Text(
                        text = "Tap any city to switch",
                        color = LumeColors.TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 10.dp)
                    )
                }
            }
        }

        if (isLandscape) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.width(36.dp))
                zoneList()
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                dial()
                Spacer(modifier = Modifier.height(22.dp))
                zoneList()
            }
        }
    }
}
