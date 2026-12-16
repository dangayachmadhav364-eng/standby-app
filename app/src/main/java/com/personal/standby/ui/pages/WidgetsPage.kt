package com.personal.standby.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.data.NextCalendarEvent
import com.personal.standby.data.WeatherSnapshot
import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.components.StopwatchCard
import com.personal.standby.ui.faces.ClassicAnalogFace
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WidgetsPage(
    leftWidget: WidgetType,
    rightWidget: WidgetType,
    accentColor: Color,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    weather: WeatherSnapshot?,
    nextEvent: NextCalendarEvent?,
    nextAlarmLabel: String?,
    telemetry: BatteryTelemetry,
    onCycleLeft: () -> Unit,
    onCycleRight: () -> Unit,
    onOpenChargingPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        val isLandscape = maxWidth > maxHeight
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                WidgetSlot(
                    type = leftWidget,
                    accentColor = accentColor,
                    timeMillisProvider = timeMillisProvider,
                    minuteEpoch = minuteEpoch,
                    weather = weather,
                    nextEvent = nextEvent,
                    nextAlarmLabel = nextAlarmLabel,
                    telemetry = telemetry,
                    onCycle = onCycleLeft,
                    onOpenChargingPanel = onOpenChargingPanel,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                WidgetSlot(
                    type = rightWidget,
                    accentColor = accentColor,
                    timeMillisProvider = timeMillisProvider,
                    minuteEpoch = minuteEpoch,
                    weather = weather,
                    nextEvent = nextEvent,
                    nextAlarmLabel = nextAlarmLabel,
                    telemetry = telemetry,
                    onCycle = onCycleRight,
                    onOpenChargingPanel = onOpenChargingPanel,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                WidgetSlot(
                    type = leftWidget,
                    accentColor = accentColor,
                    timeMillisProvider = timeMillisProvider,
                    minuteEpoch = minuteEpoch,
                    weather = weather,
                    nextEvent = nextEvent,
                    nextAlarmLabel = nextAlarmLabel,
                    telemetry = telemetry,
                    onCycle = onCycleLeft,
                    onOpenChargingPanel = onOpenChargingPanel,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                WidgetSlot(
                    type = rightWidget,
                    accentColor = accentColor,
                    timeMillisProvider = timeMillisProvider,
                    minuteEpoch = minuteEpoch,
                    weather = weather,
                    nextEvent = nextEvent,
                    nextAlarmLabel = nextAlarmLabel,
                    telemetry = telemetry,
                    onCycle = onCycleRight,
                    onOpenChargingPanel = onOpenChargingPanel,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun WidgetSlot(
    type: WidgetType,
    accentColor: Color,
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    weather: WeatherSnapshot?,
    nextEvent: NextCalendarEvent?,
    nextAlarmLabel: String?,
    telemetry: BatteryTelemetry,
    onCycle: () -> Unit,
    onOpenChargingPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color(0xFF0D0D0D), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        when (type) {
            WidgetType.CLOCK -> {
                ClassicAnalogFace(
                    accentColor = accentColor,
                    timeMillisProvider = timeMillisProvider,
                    minuteEpoch = minuteEpoch,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetType.CALENDAR -> {
                val timeFmt = remember { SimpleDateFormat("EEE, HH:mm", Locale.getDefault()) }
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("CALENDAR & ALARM", color = accentColor, fontSize = 13.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = nextEvent?.title ?: "No upcoming events",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2
                        )
                        if (nextEvent != null) {
                            Text(
                                text = timeFmt.format(Date(nextEvent.startMillis)),
                                color = Color(0xFFAAAAAA),
                                fontSize = 16.sp
                            )
                        }
                    }
                    Text(
                        text = if (!nextAlarmLabel.isNullOrBlank()) "Next Alarm: $nextAlarmLabel" else "No active alarm",
                        color = accentColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            WidgetType.WEATHER -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = (weather?.cityLabel ?: "WEATHER").uppercase(Locale.getDefault()),
                        color = accentColor,
                        fontSize = 13.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (weather != null) {
                        Column {
                            Text("${weather.currentTempC}°", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light)
                            Text("${weather.conditionText} • Feels ${weather.apparentTempC}°", color = Color(0xFFBBBBBB), fontSize = 15.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weather.hourly.take(4).forEach { h ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(h.hourLabel, color = Color(0xFF888888), fontSize = 12.sp)
                                    Text("${h.tempC}°", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else {
                        Text("Loading Open-Meteo...", color = Color(0xFF999999), fontSize = 18.sp)
                        Spacer(modifier = Modifier.height(1.dp))
                    }
                }
            }

            WidgetType.BATTERY -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { onOpenChargingPanel() },
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("BATTERY • TAP FOR GRAPH", color = accentColor, fontSize = 13.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                    Column {
                        Text("${telemetry.percent}%", color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = String.format(Locale.US, "%.1f W • %.1f °C", telemetry.watts, telemetry.tempC),
                            color = if (telemetry.isOverheating) Color(0xFFFF4D4D) else Color(0xFFBBBBBB),
                            fontSize = 17.sp
                        )
                    }
                    Text(telemetry.chargingLabel, color = accentColor, fontSize = 15.sp)
                }
            }

            WidgetType.STOPWATCH -> {
                StopwatchCard(accentColor = accentColor, compact = true, modifier = Modifier.fillMaxSize())
            }
        }

        // Small corner tap badge to cycle this widget slot
        Text(
            text = "↻",
            color = Color(0xFF666666),
            fontSize = 18.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clickable { onCycle() }
                .padding(4.dp)
        )
    }
}
