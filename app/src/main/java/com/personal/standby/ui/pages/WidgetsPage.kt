package com.personal.standby.ui.pages

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.data.CalendarEventItem
import com.personal.standby.data.WeatherRepository
import com.personal.standby.data.WeatherSnapshot
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NowPlayingState
import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.components.CycleIcon
import com.personal.standby.ui.components.MusicPlaceholderIcon
import com.personal.standby.ui.components.PauseIcon
import com.personal.standby.ui.components.PlayIcon
import com.personal.standby.ui.components.SkipNextIcon
import com.personal.standby.ui.components.SkipPreviousIcon
import com.personal.standby.ui.components.StopwatchCard
import com.personal.standby.ui.faces.StandByClockFaceHost
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.theme.LumeColors
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun WidgetsPage(
    leftWidget: WidgetType,
    rightWidget: WidgetType,
    accentColor: Color,
    beatMode: BeatMode,
    selectedFace: ClockFaceId = ClockFaceId.CLASSIC,
    use24Hour: Boolean = true,
    useFahrenheit: Boolean = false,
    worldTimeCitiesCsv: String = WorldTimeCatalog.DEFAULT_CSV,
    onSelectLeft: (WidgetType) -> Unit = { _ -> },
    onSelectRight: (WidgetType) -> Unit = { _ -> },
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    weather: WeatherSnapshot?,
    upcomingEvents: List<CalendarEventItem>,
    privacyRedacted: Boolean = false,
    nextAlarmLabel: String?,
    telemetry: BatteryTelemetry,
    nowPlaying: NowPlayingState,
    mediaBridge: MediaControllerBridge,
    nightModeActive: Boolean,
    onCycleLeft: () -> Unit,
    onCycleRight: () -> Unit,
    onOpenChargingPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(start = 22.dp, top = 16.dp, end = 22.dp, bottom = 58.dp)
    ) {
        val isLandscape = maxWidth > maxHeight
        val allTypes = remember { WidgetType.entries }
        val leftPager = rememberPagerState(
            initialPage = leftWidget.ordinal.coerceIn(0, allTypes.lastIndex),
            pageCount = { allTypes.size }
        )
        val rightPager = rememberPagerState(
            initialPage = rightWidget.ordinal.coerceIn(0, allTypes.lastIndex),
            pageCount = { allTypes.size }
        )

        LaunchedEffect(leftWidget) {
            if (leftPager.currentPage != leftWidget.ordinal) {
                leftPager.scrollToPage(leftWidget.ordinal)
            }
        }
        LaunchedEffect(leftPager.settledPage) {
            val settled = allTypes[leftPager.settledPage]
            if (settled != leftWidget) onSelectLeft(settled)
        }
        LaunchedEffect(rightWidget) {
            if (rightPager.currentPage != rightWidget.ordinal) {
                rightPager.scrollToPage(rightWidget.ordinal)
            }
        }
        LaunchedEffect(rightPager.settledPage) {
            val settled = allTypes[rightPager.settledPage]
            if (settled != rightWidget) onSelectRight(settled)
        }

        val leftStack: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod) {
                VerticalPager(state = leftPager, modifier = Modifier.fillMaxSize()) { idx ->
                    WidgetSlot(
                        type = allTypes[idx],
                        accentColor = accentColor,
                        beatMode = beatMode,
                        selectedFace = selectedFace,
                        use24Hour = use24Hour,
                        useFahrenheit = useFahrenheit,
                        worldTimeCitiesCsv = worldTimeCitiesCsv,
                        timeMillisProvider = timeMillisProvider,
                        minuteEpoch = minuteEpoch,
                        weather = weather,
                        upcomingEvents = upcomingEvents,
                        privacyRedacted = privacyRedacted,
                        nextAlarmLabel = nextAlarmLabel,
                        telemetry = telemetry,
                        nowPlaying = nowPlaying,
                        mediaBridge = mediaBridge,
                        nightModeActive = nightModeActive,
                        onCycle = onCycleLeft,
                        onOpenChargingPanel = onOpenChargingPanel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                VerticalStackDots(
                    count = allTypes.size,
                    selected = leftPager.currentPage,
                    accentColor = accentColor,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 5.dp)
                )
            }
        }

        val rightStack: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod) {
                VerticalPager(state = rightPager, modifier = Modifier.fillMaxSize()) { idx ->
                    WidgetSlot(
                        type = allTypes[idx],
                        accentColor = accentColor,
                        beatMode = beatMode,
                        selectedFace = selectedFace,
                        use24Hour = use24Hour,
                        useFahrenheit = useFahrenheit,
                        worldTimeCitiesCsv = worldTimeCitiesCsv,
                        timeMillisProvider = timeMillisProvider,
                        minuteEpoch = minuteEpoch,
                        weather = weather,
                        upcomingEvents = upcomingEvents,
                        privacyRedacted = privacyRedacted,
                        nextAlarmLabel = nextAlarmLabel,
                        telemetry = telemetry,
                        nowPlaying = nowPlaying,
                        mediaBridge = mediaBridge,
                        nightModeActive = nightModeActive,
                        onCycle = onCycleRight,
                        onOpenChargingPanel = onOpenChargingPanel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                VerticalStackDots(
                    count = allTypes.size,
                    selected = rightPager.currentPage,
                    accentColor = accentColor,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 5.dp)
                )
            }
        }

        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                leftStack(Modifier.weight(1f).fillMaxHeight())
                rightStack(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                leftStack(Modifier.weight(1f).fillMaxWidth())
                rightStack(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun WidgetSlot(
    type: WidgetType,
    accentColor: Color,
    beatMode: BeatMode,
    selectedFace: ClockFaceId = ClockFaceId.CLASSIC,
    use24Hour: Boolean = true,
    useFahrenheit: Boolean = false,
    worldTimeCitiesCsv: String = WorldTimeCatalog.DEFAULT_CSV,
    onSelectLeft: (WidgetType) -> Unit = { _ -> },
    onSelectRight: (WidgetType) -> Unit = { _ -> },
    timeMillisProvider: () -> Long,
    minuteEpoch: Long,
    weather: WeatherSnapshot?,
    upcomingEvents: List<CalendarEventItem>,
    privacyRedacted: Boolean = false,
    nextAlarmLabel: String?,
    telemetry: BatteryTelemetry,
    nowPlaying: NowPlayingState,
    mediaBridge: MediaControllerBridge,
    nightModeActive: Boolean,
    onCycle: () -> Unit,
    onOpenChargingPanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(LumeColors.CardSurface)
            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        when (type) {
            WidgetType.CLOCK -> {
                StandByClockFaceHost(
                    faceId = selectedFace,
                    accentColor = accentColor,
                    beatMode = beatMode,
                    use24Hour = use24Hour,
                    timeMillisProvider = timeMillisProvider,
                    minuteEpoch = minuteEpoch,
                    secondEpoch = timeMillisProvider() / 1000L,
                    isOverheating = telemetry.isOverheating,
                    nextAlarmLabel = nextAlarmLabel,
                    worldTimeCitiesCsv = worldTimeCitiesCsv,
                    compact = true,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetType.CALENDAR -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (privacyRedacted) "UPCOMING · PRIVATE" else "UPCOMING & ALARM",
                        color = accentColor,
                        fontSize = 12.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (upcomingEvents.isEmpty()) {
                        Text(
                            text = "No upcoming events in the next 3 days",
                            color = LumeColors.TextSecondary,
                            fontSize = 16.sp
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            upcomingEvents.take(3).forEachIndexed { idx, ev ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(30.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(if (idx == 0) accentColor else Color(0xFF3E3E4C))
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = ev.title,
                                            color = LumeColors.TextPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ev.timeLabel,
                                            color = LumeColors.TextSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = if (!nextAlarmLabel.isNullOrBlank()) "Next Alarm · $nextAlarmLabel" else "No active alarm",
                        color = accentColor,
                        fontSize = 13.sp,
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
                        text = (weather?.cityLabel ?: "WEATHER").uppercase(androidx.compose.ui.platform.LocalLocale.current.platformLocale),
                        color = accentColor,
                        fontSize = 12.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (weather != null) {
                        Column {
                            Text(WeatherRepository.formatTemp(weather.currentTempC, useFahrenheit), color = LumeColors.TextPrimary, fontSize = 52.sp, fontWeight = FontWeight.Light)
                            Text("${weather.conditionText} · Feels ${WeatherRepository.formatTemp(weather.apparentTempC, useFahrenheit)}", color = LumeColors.TextSecondary, fontSize = 14.sp)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            weather.hourly.take(4).forEach { h ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(h.hourLabel, color = LumeColors.TextMuted, fontSize = 12.sp)
                                    Text("${WeatherRepository.convertTemp(h.tempC, useFahrenheit)}°", color = LumeColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    } else {
                        Text("Loading Open-Meteo...", color = LumeColors.TextSecondary, fontSize = 16.sp)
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
                    Text("BATTERY · TAP FOR GRAPH", color = accentColor, fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
                    Column {
                        Text("${telemetry.percent}%", color = LumeColors.TextPrimary, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = String.format(Locale.US, "%.1f W · %.1f °C", telemetry.watts, telemetry.tempC),
                            color = if (telemetry.isOverheating) Color(0xFFFF4D4D) else LumeColors.TextSecondary,
                            fontSize = 16.sp
                        )
                    }
                    Text(telemetry.chargingLabel, color = accentColor, fontSize = 14.sp)
                }
            }

            WidgetType.STOPWATCH -> {
                StopwatchCard(accentColor = accentColor, compact = true, modifier = Modifier.fillMaxSize())
            }

            WidgetType.MEDIA -> {
                CompactMediaWidget(
                    nowPlaying = nowPlaying,
                    mediaBridge = mediaBridge,
                    accentColor = accentColor,
                    nightModeActive = nightModeActive
                )
            }
        }

        // Crisp 40dp corner cycle button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(38.dp)
                .clip(CircleShape)
                .clickable { onCycle() },
            contentAlignment = Alignment.Center
        ) {
            CycleIcon(color = LumeColors.TextMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun CompactMediaWidget(
    nowPlaying: NowPlayingState,
    mediaBridge: MediaControllerBridge,
    accentColor: Color,
    nightModeActive: Boolean
) {
    val haptic = LocalHapticFeedback.current
    val onAccent = LumeColors.onAccentColor(accentColor)
    var livePosMs by remember { mutableLongStateOf(nowPlaying.positionMs) }

    LaunchedEffect(nowPlaying) {
        if (!nowPlaying.isPlaying) {
            livePosMs = nowPlaying.positionMs
        } else {
            while (true) {
                val delta = (SystemClock.elapsedRealtime() - nowPlaying.lastPositionUpdateElapsedMs)
                    .coerceAtLeast(0L)
                livePosMs = (nowPlaying.positionMs + (delta * nowPlaying.playbackSpeed).toLong())
                    .coerceIn(0L, nowPlaying.durationMs.coerceAtLeast(1L))
                delay(500L)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "NOW PLAYING",
            color = accentColor,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (nowPlaying.albumArt != null) {
                    Image(
                        bitmap = nowPlaying.albumArt.asImageBitmap(),
                        contentDescription = "Album artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (nightModeActive) 0.45f else 1f)
                    )
                } else {
                    MusicPlaceholderIcon(color = accentColor, modifier = Modifier.size(30.dp))
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (!nowPlaying.hasPermission) "Media Access Off" else nowPlaying.title,
                    color = LumeColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        !nowPlaying.hasPermission -> "Grant Notification Access in Settings"
                        nowPlaying.artist.isNotBlank() -> nowPlaying.artist
                        else -> "Play music in any app"
                    },
                    color = LumeColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                val frac = if (nowPlaying.durationMs > 0L) {
                    (livePosMs.toFloat() / nowPlaying.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = accentColor,
                    trackColor = Color(0xFF262632),
                    strokeCap = StrokeCap.Round
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mediaBridge.previous()
                    },
                contentAlignment = Alignment.Center
            ) {
                SkipPreviousIcon(color = LumeColors.TextPrimary, modifier = Modifier.size(20.dp))
            }

            Spacer(modifier = Modifier.width(18.dp))

            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mediaBridge.playPause()
                    },
                contentAlignment = Alignment.Center
            ) {
                if (nowPlaying.isPlaying) {
                    PauseIcon(color = onAccent, modifier = Modifier.size(20.dp))
                } else {
                    PlayIcon(color = onAccent, modifier = Modifier.size(20.dp))
                }
            }

            Spacer(modifier = Modifier.width(18.dp))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mediaBridge.next()
                    },
                contentAlignment = Alignment.Center
            ) {
                SkipNextIcon(color = LumeColors.TextPrimary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun VerticalStackDots(
    count: Int,
    selected: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (i in 0 until count) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(if (i == selected) 10.dp else 4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (i == selected) accentColor else Color(0xFF3E3E4C))
            )
        }
    }
}
