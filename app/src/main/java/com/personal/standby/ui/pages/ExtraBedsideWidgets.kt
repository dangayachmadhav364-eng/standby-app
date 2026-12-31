package com.personal.standby.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.alarm.AlarmJsonCodec
import com.personal.standby.alarm.AlarmScheduler
import com.personal.standby.alarm.StandByTimer
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.data.WeatherRepository
import com.personal.standby.data.WeatherSnapshot
import com.personal.standby.media.SleepSoundEngine
import com.personal.standby.media.SleepSoundType
import com.personal.standby.media.SleepTimerManager
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.ui.components.BatteryDialMetric
import com.personal.standby.ui.components.BatteryGaugeDial
import com.personal.standby.ui.components.BreathPattern
import com.personal.standby.ui.components.BreathingPaceDial
import com.personal.standby.ui.components.LumeEmptyStateCard
import com.personal.standby.ui.components.LumeGlassSurface
import com.personal.standby.ui.components.LumeStatusBadge
import com.personal.standby.ui.components.MiniWorldAnalogDial
import com.personal.standby.ui.components.RotaryCountdownDial
import com.personal.standby.ui.components.RotaryVolumeDial
import com.personal.standby.ui.components.SunMoonHorizonDial
import com.personal.standby.ui.components.WeatherArcDial
import com.personal.standby.ui.components.WeatherDialMetric
import com.personal.standby.ui.components.WidgetDialMath
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone

private const val DIAL_TIMER_SUFFIX = "Dial Timer"
private val TIMER_PRESET_MINUTES = listOf(5, 15, 25, 45)
private val SLEEP_TIMER_PRESETS = listOf(15, 30, 60)
private val SLEEP_SOUND_OPTIONS = listOf(
    SleepSoundType.OFF to "Off",
    SleepSoundType.BROWN_NOISE to "Brown",
    SleepSoundType.PINK_NOISE to "Pink",
    SleepSoundType.SOFT_RAIN to "Rain"
)
private val BREATH_PATTERN_OPTIONS = listOf(
    BreathPattern.BOX to "Box",
    BreathPattern.SLEEP_478 to "4-7-8",
    BreathPattern.COHERENT to "5-5"
)

/**
 * Borderless single-layer #000000 battery dial widget.
 * Tap the gauge to cycle SOC % / Power W / Temp °C; tap the footer action for the charging curve.
 */
@Composable
fun BatteryDialWidget(
    telemetry: BatteryTelemetry,
    accentColor: Color,
    onOpenChargingPanel: () -> Unit,
    initialMetric: BatteryDialMetric = BatteryDialMetric.PERCENT,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var metric by remember(initialMetric) { mutableStateOf(initialMetric) }
    val footerInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = LumeTouch.CompactTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            Text(
                text = "BATTERY",
                color = accentColor,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (telemetry.isOverheating) {
                LumeStatusBadge(
                    text = "HOT",
                    fgColor = LumeColors.DangerRed,
                    bgColor = LumeColors.DangerRedBg
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = LumeSpace.Xs),
            contentAlignment = Alignment.Center
        ) {
            BatteryGaugeDial(
                percent = telemetry.percent,
                watts = telemetry.watts,
                tempC = telemetry.tempC,
                isOverheating = telemetry.isOverheating,
                chargingLabel = telemetry.chargingLabel,
                metric = metric,
                accentColor = accentColor,
                onCycleMetric = { metric = metric.nextMetric() },
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Xs)) {
            HorizontalDivider(color = LumeColors.Divider, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = LumeTouch.CompactTarget)
                    .lumePressScale(footerInteraction, pressedScale = 0.96f)
                    .clip(RoundedCornerShape(LumeRadius.Control))
                    .clickable(
                        interactionSource = footerInteraction,
                        indication = null
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenChargingPanel()
                    }
                    .padding(horizontal = LumeSpace.Xs, vertical = LumeSpace.Xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = telemetry.chargingLabel,
                    color = if (telemetry.isOverheating) LumeColors.DangerRed else accentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "TAP FOR GRAPH",
                    color = LumeColors.TextMuted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = LumeSpace.Sm)
                )
            }
        }
    }
}

/**
 * Borderless single-layer #000000 weather arc dial widget.
 * Tap the arc dial to cycle Temp / Rain % / UV index; shows a 4-hour tabular forecast strip below.
 */
@Composable
fun WeatherDialWidget(
    weather: WeatherSnapshot?,
    useFahrenheit: Boolean,
    accentColor: Color,
    initialMetric: WeatherDialMetric = WeatherDialMetric.TEMP,
    modifier: Modifier = Modifier
) {
    val locale = LocalLocale.current.platformLocale
    var metric by remember(initialMetric) { mutableStateOf(initialMetric) }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = (weather?.cityLabel ?: "WEATHER").uppercase(locale),
            color = accentColor,
            fontSize = 11.5.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = LumeTouch.CompactTarget)
        )

        if (weather != null) {
            val tempLabel = WeatherRepository.formatTemp(weather.currentTempC, useFahrenheit)
            val dialFraction = WidgetDialMath.weatherFraction(
                metric = metric,
                tempC = weather.currentTempC.toDouble(),
                precipPct = weather.precipProbabilityPct,
                uvIndex = weather.uvIndex
            )
            val centerReadout = when (metric) {
                WeatherDialMetric.TEMP -> tempLabel
                WeatherDialMetric.RAIN -> weather.precipProbabilityPct?.let { "$it%" } ?: "--"
                WeatherDialMetric.UV -> weather.uvIndex?.let {
                    String.format(Locale.US, "%.1f", it)
                } ?: "--"
            }
            val subReadout = when (metric) {
                WeatherDialMetric.TEMP -> "Feels ${WeatherRepository.formatTemp(weather.apparentTempC, useFahrenheit)}"
                WeatherDialMetric.RAIN -> "PRECIP"
                WeatherDialMetric.UV -> uvSeverityLabel(weather.uvIndex)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = LumeSpace.Xs),
                contentAlignment = Alignment.Center
            ) {
                WeatherArcDial(
                    tempLabel = tempLabel,
                    conditionText = weather.conditionText,
                    metric = metric,
                    dialFraction = dialFraction,
                    centerReadout = centerReadout,
                    subReadout = subReadout,
                    accentColor = accentColor,
                    onCycleMetric = { metric = metric.nextMetric() },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                HorizontalDivider(color = LumeColors.Divider, thickness = 1.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weather.hourly.take(4).forEach { point ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = point.hourLabel,
                                color = LumeColors.TextMuted,
                                fontSize = 11.5.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "${WeatherRepository.convertTemp(point.tempC, useFahrenheit)}°",
                                color = LumeColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        } else {
            LumeEmptyStateCard(
                title = "FETCHING FORECAST",
                subtitle = "Loading Open-Meteo conditions...",
                accentColor = LumeColors.TextSecondary,
                framed = false,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.height(1.dp))
        }
    }
}

/**
 * Borderless single-layer #000000 2x2 grid of synchronized analog world clocks.
 * Tap any dial to open the city picker (or cycle its slot as a fallback).
 */
@Composable
fun WorldClocksWidget(
    worldTimeCitiesCsv: String,
    use24Hour: Boolean,
    timeMillisProvider: () -> Long,
    accentColor: Color,
    onOpenCityPicker: ((Int) -> Unit)? = null,
    onCycleCity: ((Int) -> Unit)? = null,
    showAsList: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cities = remember(worldTimeCitiesCsv) {
        WorldTimeCatalog.resolveCities(worldTimeCitiesCsv)
    }
    val interactive = onOpenCityPicker != null || onCycleCity != null
    var sampledNowMs by remember { mutableLongStateOf(timeMillisProvider()) }
    LaunchedEffect(showAsList, timeMillisProvider) {
        if (!showAsList) return@LaunchedEffect
        while (isActive) {
            sampledNowMs = timeMillisProvider()
            delay(30_000L)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = LumeTouch.CompactTarget),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WORLD CLOCKS",
                color = accentColor,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (interactive) {
                Text(
                    text = "TAP TO EDIT",
                    color = LumeColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (showAsList) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = LumeSpace.Sm),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                cities.take(4).forEachIndexed { idx, city ->
                    val tz = remember(city.timeZoneId) { TimeZone.getTimeZone(city.timeZoneId) }
                    val timeText = remember(sampledNowMs, use24Hour, tz) {
                        com.personal.standby.ui.faces.TimeFormatHelper.formatShortTime(sampledNowMs, use24Hour, tz)
                    }
                    val offsetText = remember(sampledNowMs, tz) {
                        WorldTimeCatalog.formatUtcOffset(tz, sampledNowMs)
                    }
                    val rowInteraction = remember(idx) { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LumeRadius.Control))
                            .clickable(
                                enabled = interactive,
                                interactionSource = rowInteraction,
                                indication = null
                            ) {
                                if (onOpenCityPicker != null) {
                                    onOpenCityPicker(idx)
                                } else {
                                    onCycleCity?.invoke(idx)
                                }
                            }
                            .padding(horizontal = LumeSpace.Xs, vertical = LumeSpace.Xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = city.name,
                                color = LumeColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${city.code} · $offsetText",
                                color = LumeColors.TextMuted,
                                fontSize = 11.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                maxLines = 1
                            )
                        }
                        Text(
                            text = timeText,
                            color = accentColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Light,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1
                        )
                    }
                    if (idx < cities.lastIndex.coerceAtMost(3)) {
                        HorizontalDivider(color = LumeColors.Divider, thickness = 1.dp)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = LumeSpace.Sm),
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
                ) {
                    for (idx in 0..1) {
                        val city = cities.getOrNull(idx)
                        if (city != null) {
                            MiniWorldAnalogDial(
                                cityCode = city.code,
                                timeZoneId = city.timeZoneId,
                                timeMillisProvider = timeMillisProvider,
                                use24Hour = use24Hour,
                                accentColor = accentColor,
                                onClick = {
                                    if (onOpenCityPicker != null) {
                                        onOpenCityPicker(idx)
                                    } else {
                                        onCycleCity?.invoke(idx)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
                ) {
                    for (idx in 2..3) {
                        val city = cities.getOrNull(idx)
                        if (city != null) {
                            MiniWorldAnalogDial(
                                cityCode = city.code,
                                timeZoneId = city.timeZoneId,
                                timeMillisProvider = timeMillisProvider,
                                use24Hour = use24Hour,
                                accentColor = accentColor,
                                onClick = {
                                    if (onOpenCityPicker != null) {
                                        onOpenCityPicker(idx)
                                    } else {
                                        onCycleCity?.invoke(idx)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Borderless single-layer #000000 rotary countdown timer dial synced with [StandByPreferences]
 * and [AlarmScheduler] so started/cancelled timers stay consistent with AlarmsTimersOverlay.
 */
@Composable
fun TimerDialWidget(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val prefs = remember(appContext) { StandByPreferences(appContext) }
    val scheduler = remember(appContext) { AlarmScheduler(appContext) }
    val scope = rememberCoroutineScope()
    val settings by prefs.settingsFlow.collectAsState(initial = null)
    val timers = remember(settings?.timersJson) {
        settings?.timersJson?.let { AlarmJsonCodec.decodeTimers(it) } ?: emptyList()
    }
    val activeTimer = remember(timers) {
        timers.firstOrNull { it.isRunning && it.label.endsWith(DIAL_TIMER_SUFFIX) }
            ?: timers.firstOrNull { it.isRunning }
    }

    var selectedMinutes by remember { mutableIntStateOf(15) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(activeTimer?.id, activeTimer?.isRunning, activeTimer?.endEpochMillis) {
        val current = activeTimer
        if (current == null || !current.isRunning) {
            nowMs = System.currentTimeMillis()
            return@LaunchedEffect
        }
        while (isActive) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= current.endEpochMillis) break
            delay(250L)
        }
    }

    val isRunning = activeTimer != null && activeTimer.isRunning && activeTimer.endEpochMillis > nowMs
    val remainingMs = if (activeTimer != null && activeTimer.isRunning) {
        (activeTimer.endEpochMillis - nowMs).coerceAtLeast(0L)
    } else {
        0L
    }
    val remainingFormatted = if (isRunning) formatCountdownMs(remainingMs) else null

    val scheduleOrReplaceDialTimer: (Int) -> Unit = { minutes ->
        val clamped = minutes.coerceIn(1, 60)
        scope.launch {
            val currentTimers = AlarmJsonCodec.decodeTimers(prefs.settingsFlow.first().timersJson)
            currentTimers.filter { it.label.endsWith(DIAL_TIMER_SUFFIX) }.forEach { dialTimer ->
                try {
                    scheduler.cancelTimer(dialTimer.id)
                } catch (_: Exception) {}
            }
            val baseList = currentTimers.filterNot { it.label.endsWith(DIAL_TIMER_SUFFIX) }
            val nextId = (currentTimers.maxOfOrNull { it.id } ?: 1) + 1
            val totalMs = clamped * 60_000L
            val createdAt = System.currentTimeMillis()
            val newTimer = StandByTimer(
                id = nextId,
                label = "${clamped}m $DIAL_TIMER_SUFFIX",
                totalMillis = totalMs,
                remainingMillis = totalMs,
                isRunning = true,
                endEpochMillis = createdAt + totalMs
            )
            nowMs = createdAt
            try {
                scheduler.scheduleTimer(newTimer)
            } catch (_: Exception) {}
            prefs.setTimersJson(AlarmJsonCodec.encodeTimers(baseList + newTimer))
        }
    }

    val startOrCancelTimer: (Int) -> Unit = { minutes ->
        if (isRunning) {
            val cancelId = activeTimer.id
            scope.launch {
                val currentTimers = AlarmJsonCodec.decodeTimers(prefs.settingsFlow.first().timersJson)
                try {
                    scheduler.cancelTimer(cancelId)
                } catch (_: Exception) {}
                val updated = currentTimers.filterNot { it.id == cancelId }
                prefs.setTimersJson(AlarmJsonCodec.encodeTimers(updated))
            }
        } else {
            scheduleOrReplaceDialTimer(minutes)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = LumeTouch.CompactTarget),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TIMER DIAL",
                color = accentColor,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isRunning) "TAP TO STOP" else "DRAG BEZEL",
                color = LumeColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                softWrap = false
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = LumeSpace.Xs),
            contentAlignment = Alignment.Center
        ) {
            RotaryCountdownDial(
                minutes = if (isRunning) {
                    ((remainingMs + 59_999L) / 60_000L).toInt().coerceIn(1, 60)
                } else {
                    selectedMinutes
                },
                minMinutes = 1,
                maxMinutes = 60,
                isRunning = isRunning,
                remainingFormatted = remainingFormatted,
                accentColor = accentColor,
                onMinutesChanged = { next ->
                    if (!isRunning) {
                        selectedMinutes = next.coerceIn(1, 60)
                    }
                },
                onToggleStart = { startOrCancelTimer(selectedMinutes) },
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            TIMER_PRESET_MINUTES.forEach { preset ->
                val selected = !isRunning && selectedMinutes == preset
                BedsideWidgetPill(
                    label = "${preset}m",
                    selected = selected,
                    accentColor = accentColor,
                    reducedTransparency = false,
                    onClick = {
                        selectedMinutes = preset
                        if (isRunning) {
                            scheduleOrReplaceDialTimer(preset)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Borderless single-layer #000000 solar horizon and live lunar phase widget.
 */
@Composable
fun SunMoonWidget(
    weather: WeatherSnapshot?,
    use24Hour: Boolean,
    timeMillisProvider: () -> Long,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var sampledNowMs by remember { mutableLongStateOf(timeMillisProvider()) }
    LaunchedEffect(timeMillisProvider) {
        while (isActive) {
            sampledNowMs = timeMillisProvider()
            delay(60_000L)
        }
    }

    val tz = TimeZone.getDefault()
    val sunriseMs = weather?.sunriseEpochMs
    val sunsetMs = weather?.sunsetEpochMs
    val sunProgress = WidgetDialMath.computeSunArcProgress(sampledNowMs, sunriseMs, sunsetMs)
    val isDaytime = sunProgress != null
    val moonInfo = remember(sampledNowMs / 60_000L) {
        WidgetDialMath.computeMoonPhase(sampledNowMs)
    }

    val leftLabel = if (sunriseMs != null) {
        "↑ ${WeatherRepository.formatSunTime(sunriseMs, tz, use24Hour)}"
    } else {
        "↑ --:--"
    }
    val rightLabel = if (sunsetMs != null) {
        "↓ ${WeatherRepository.formatSunTime(sunsetMs, tz, use24Hour)}"
    } else {
        "↓ --:--"
    }
    val centerLabel = when {
        isDaytime && sunsetMs != null -> formatSpanCompact(sunsetMs - sampledNowMs, suffix = " left")
        sunriseMs != null && sunsetMs != null -> "NIGHT"
        else -> moonInfo.name
    }
    val daylightSummary = if (sunriseMs != null && sunsetMs != null && sunsetMs > sunriseMs) {
        "Daylight ${formatSpanCompact(sunsetMs - sunriseMs)}"
    } else {
        "Awaiting sunrise data"
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = LumeTouch.CompactTarget),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SUN & MOON",
                color = accentColor,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "${moonInfo.name} · ${moonInfo.illuminationPct}%",
                color = LumeColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = LumeSpace.Sm)
                    .clip(RoundedCornerShape(LumeRadius.Pill))
                    .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(LumeRadius.Pill))
                    .padding(horizontal = LumeSpace.Sm, vertical = 3.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = LumeSpace.Xs),
            contentAlignment = Alignment.Center
        ) {
            SunMoonHorizonDial(
                progress = sunProgress,
                isDaytime = isDaytime,
                moonInfo = moonInfo,
                centerLabel = centerLabel,
                leftLabel = leftLabel,
                rightLabel = rightLabel,
                accentColor = accentColor,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Xs)) {
            HorizontalDivider(color = LumeColors.Divider, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = LumeSpace.Xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = daylightSummary,
                    color = LumeColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${moonInfo.illuminationPct}% LIT",
                    color = LumeColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Borderless single-layer #000000 offline ambient sleep sounds widget with rotary volume dial,
 * sound selector pills, and quick sleep timer presets wired to [SleepSoundEngine] & [SleepTimerManager].
 */
@Composable
fun SleepSoundsWidget(
    accentColor: Color,
    nightModeActive: Boolean,
    modifier: Modifier = Modifier
) {
    val activeSound by SleepSoundEngine.activeSound.collectAsState()
    val volume by SleepSoundEngine.volume.collectAsState()
    var lastNonOffSound by remember { mutableStateOf(SleepSoundType.BROWN_NOISE) }

    val timerEndMs = SleepTimerManager.endEpochMs
    var sleepRemainingMs by remember { mutableLongStateOf(SleepTimerManager.remainingMillis()) }

    LaunchedEffect(activeSound) {
        if (activeSound != SleepSoundType.OFF) {
            lastNonOffSound = activeSound
        }
    }

    LaunchedEffect(timerEndMs) {
        if (timerEndMs <= 0L) {
            sleepRemainingMs = 0L
            return@LaunchedEffect
        }
        while (isActive) {
            val rem = SleepTimerManager.remainingMillis()
            sleepRemainingMs = rem
            if (rem <= 0L) break
            delay(1_000L)
        }
    }

    val activeLabel = when (activeSound) {
        SleepSoundType.OFF -> "OFF"
        SleepSoundType.BROWN_NOISE -> "BROWN"
        SleepSoundType.PINK_NOISE -> "PINK"
        SleepSoundType.SOFT_RAIN -> "RAIN"
    }
    val activePresetMinutes = if (sleepRemainingMs > 0L) {
        val roundedMin = ((sleepRemainingMs + 59_999L) / 60_000L).toInt()
        SLEEP_TIMER_PRESETS.firstOrNull { kotlin.math.abs(it - roundedMin) <= 1 }
    } else {
        null
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = LumeTouch.CompactTarget),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SLEEP SOUNDS",
                color = accentColor,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (sleepRemainingMs > 0L) {
                Text(
                    text = SleepTimerManager.formatCountdown(sleepRemainingMs),
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = LumeSpace.Xs),
            contentAlignment = Alignment.Center
        ) {
            RotaryVolumeDial(
                volume = volume,
                activeLabel = activeLabel,
                isActive = activeSound != SleepSoundType.OFF,
                accentColor = accentColor,
                onVolumeChanged = { nextVol ->
                    SleepSoundEngine.setVolume(nextVol)
                },
                onCenterTap = {
                    if (activeSound == SleepSoundType.OFF) {
                        SleepSoundEngine.play(lastNonOffSound)
                    } else {
                        SleepSoundEngine.stop()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Xs)
            ) {
                SLEEP_SOUND_OPTIONS.forEach { (soundType, label) ->
                    BedsideWidgetPill(
                        label = label,
                        selected = activeSound == soundType,
                        accentColor = accentColor,
                        reducedTransparency = nightModeActive,
                        onClick = {
                            if (soundType == SleepSoundType.OFF) {
                                SleepSoundEngine.stop()
                            } else {
                                SleepSoundEngine.play(soundType)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TIMER",
                    color = LumeColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(end = LumeSpace.Xs)
                )
                SLEEP_TIMER_PRESETS.forEach { mins ->
                    val isSelected = activePresetMinutes == mins
                    BedsideWidgetPill(
                        label = "${mins}m",
                        selected = isSelected,
                        accentColor = accentColor,
                        reducedTransparency = nightModeActive,
                        onClick = {
                            if (isSelected) {
                                SleepTimerManager.cancel()
                                sleepRemainingMs = 0L
                            } else {
                                SleepTimerManager.setMinutes(mins)
                                sleepRemainingMs = SleepTimerManager.remainingMillis()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Borderless single-layer #000000 guided breathing widget.
 * Drives smooth 60fps animation via `withFrameNanos` into a `mutableLongStateOf` read strictly
 * inside [BreathingPaceDial]'s draw/graphicsLayer lambda (zero recomposition per frame).
 */
@Composable
fun BreathingFocusWidget(
    accentColor: Color,
    nightModeActive: Boolean,
    modifier: Modifier = Modifier
) {
    var selectedPattern by remember { mutableStateOf(BreathPattern.BOX) }
    var isRunning by remember { mutableStateOf(false) }
    val elapsedMsState = remember { mutableLongStateOf(0L) }

    LaunchedEffect(isRunning, selectedPattern) {
        if (!isRunning) return@LaunchedEffect
        val baseElapsed = elapsedMsState.longValue
        val startNanos = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { frameNanos ->
                val deltaMs = ((frameNanos - startNanos) / 1_000_000L).coerceAtLeast(0L)
                elapsedMsState.longValue = baseElapsed + deltaMs
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = LumeTouch.CompactTarget),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BREATHING",
                color = accentColor,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isRunning) "TAP TO PAUSE" else "TAP TO START",
                color = if (isRunning) accentColor else LumeColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                softWrap = false
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = LumeSpace.Xs),
            contentAlignment = Alignment.Center
        ) {
            BreathingPaceDial(
                pattern = selectedPattern,
                isRunning = isRunning,
                elapsedMsProvider = { elapsedMsState.longValue },
                accentColor = accentColor,
                onToggle = { isRunning = !isRunning },
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            BREATH_PATTERN_OPTIONS.forEach { (pattern, shortLabel) ->
                BedsideWidgetPill(
                    label = shortLabel,
                    selected = selectedPattern == pattern,
                    accentColor = accentColor,
                    reducedTransparency = nightModeActive,
                    onClick = {
                        if (selectedPattern != pattern) {
                            elapsedMsState.longValue = 0L
                            selectedPattern = pattern
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BedsideWidgetPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    reducedTransparency: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val onAccent = LumeColors.onAccentColor(accentColor)
    val pillShape = RoundedCornerShape(LumeRadius.Pill)
    val interaction = remember(label) { MutableInteractionSource() }
    val handleClick = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }

    if (selected) {
        Box(
            modifier = modifier
                .lumePressScale(interaction, pressedScale = 0.92f)
                .heightIn(min = LumeTouch.CompactTarget)
                .clip(pillShape)
                .background(accentColor)
                .border(1.dp, accentColor, pillShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = handleClick
                )
                .padding(horizontal = LumeSpace.Sm, vertical = LumeSpace.Xs),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = onAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        LumeGlassSurface(
            modifier = modifier
                .lumePressScale(interaction, pressedScale = 0.92f)
                .heightIn(min = LumeTouch.CompactTarget)
                .clip(pillShape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = handleClick
                ),
            shape = pillShape,
            accentColor = accentColor,
            reducedTransparency = reducedTransparency
        ) {
            Text(
                text = label,
                color = LumeColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = LumeSpace.Sm, vertical = LumeSpace.Xs)
            )
        }
    }
}

private fun uvSeverityLabel(uvIndex: Double?): String {
    if (uvIndex == null || !uvIndex.isFinite()) return "UV INDEX"
    return when {
        uvIndex < 3.0 -> "LOW UV"
        uvIndex < 6.0 -> "MODERATE"
        uvIndex < 8.0 -> "HIGH UV"
        uvIndex < 11.0 -> "VERY HIGH"
        else -> "EXTREME"
    }
}

private fun formatCountdownMs(ms: Long): String {
    val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun formatSpanCompact(ms: Long, suffix: String = ""): String {
    val totalMin = (ms / 60_000L).coerceAtLeast(0L)
    val h = totalMin / 60L
    val m = totalMin % 60L
    val body = if (h > 0L) "${h}h ${m}m" else "${m}m"
    return body + suffix
}
