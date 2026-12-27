package com.personal.standby.ui

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.alarm.AlarmReceiver
import com.personal.standby.alarm.AlarmScheduler
import com.personal.standby.alarm.AlarmStateBus
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.data.BixbyLauncher
import com.personal.standby.data.CalendarEventItem
import com.personal.standby.data.CalendarRepository
import com.personal.standby.data.WeatherRepository
import com.personal.standby.data.WeatherSnapshot
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NowPlayingState
import com.personal.standby.media.SleepTimerManager
import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.prefs.WidgetType
import com.personal.standby.security.PrivacyRedactor
import com.personal.standby.ui.components.AlarmsTimersOverlay
import com.personal.standby.ui.components.LumePrimaryPillButton
import com.personal.standby.ui.components.LumeSecondaryPillButton
import com.personal.standby.ui.components.LumeSegmentedTabs
import com.personal.standby.ui.components.ChargingPanelOverlay
import com.personal.standby.ui.components.StopwatchCard
import com.personal.standby.ui.components.TuneIcon
import com.personal.standby.ui.faces.ChronoStateHolder
import com.personal.standby.ui.faces.ClockTickPolicy
import com.personal.standby.ui.faces.StandByClockFaceHost
import com.personal.standby.ui.faces.TimeFormatHelper
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.faces.rememberAdaptiveFrameTimeState
import com.personal.standby.ui.pages.MediaPage
import com.personal.standby.ui.pages.PhotosPage
import com.personal.standby.ui.pages.WidgetsPage
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ActiveOverlay { NONE, FACE_PICKER, ALARMS, STOPWATCH, CHARGING }

@Composable
fun StandByRootScreen(
    context: Context,
    prefs: StandByPreferences,
    settings: StandBySettings,
    telemetry: BatteryTelemetry,
    nowPlaying: NowPlayingState,
    mediaBridge: MediaControllerBridge,
    weatherRepo: WeatherRepository,
    calendarRepo: CalendarRepository,
    nightModeActive: Boolean,
    isDeviceLocked: Boolean = false,
    onExit: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val accentColor = if (nightModeActive) LumeColors.NightCrimson else Color(settings.accentColorArgb)
    val privacyRedacted = PrivacyRedactor.shouldRedact(settings.lockScreenPrivacyEnabled, isDeviceLocked)

    val configuration = LocalConfiguration.current
    val systemIs24Hour = remember(context, configuration) { DateFormat.is24HourFormat(context) }
    val use24Hour = TimeFormatHelper.resolveUse24Hour(settings.timeFormatMode, systemIs24Hour)

    val horizontalPagerState = rememberPagerState(
        initialPage = settings.defaultPage.coerceIn(0, 3),
        pageCount = { 4 }
    )
    val allFaces = remember { ClockFaceId.entries }
    val verticalFacePagerState = rememberPagerState(
        initialPage = allFaces.indexOf(settings.selectedFace).coerceAtLeast(0),
        pageCount = { allFaces.size }
    )

    // Adaptive frame pacing: VSync only when analog sweep or running chrono is actually visible
    val activeFace = allFaces[verticalFacePagerState.currentPage]
    val tickMode = ClockTickPolicy.resolveTickMode(
        currentPage = horizontalPagerState.currentPage,
        selectedFace = activeFace,
        beatMode = settings.beatMode,
        leftWidget = settings.leftWidget,
        rightWidget = settings.rightWidget,
        chronoRunning = ChronoStateHolder.running,
        isOverheating = telemetry.isOverheating
    )
    val frameTimeState = rememberAdaptiveFrameTimeState(tickMode)
    val minuteEpoch by remember { derivedStateOf { frameTimeState.value / 60_000L } }
    val secondEpoch by remember { derivedStateOf { frameTimeState.value / 1000L } }

    var weather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var upcomingEvents by remember { mutableStateOf<List<CalendarEventItem>>(emptyList()) }
    var bixbyStatus by remember { mutableStateOf<String?>(null) }
    var activeOverlay by remember { mutableStateOf(ActiveOverlay.NONE) }

    val ringingAlert by AlarmStateBus.ringing.collectAsState()

    // Auto-fading bedside HUD state (fades out after 4s of inactivity, wakes on tap or swipe)
    var hudInteractionSeq by remember { mutableIntStateOf(0) }
    var hudVisible by remember { mutableStateOf(true) }
    LaunchedEffect(
        settings.autoFadeHudEnabled,
        hudInteractionSeq,
        activeOverlay,
        ringingAlert,
        horizontalPagerState.currentPage,
        verticalFacePagerState.currentPage
    ) {
        if (!settings.autoFadeHudEnabled || activeOverlay != ActiveOverlay.NONE || ringingAlert != null) {
            hudVisible = true
        } else {
            hudVisible = true
            delay(4_000L)
            hudVisible = false
        }
    }
    val hudAlpha by animateFloatAsState(
        targetValue = if (hudVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "hudAlpha"
    )
    val showHud by remember { derivedStateOf { hudAlpha > 0.01f } }

    val locale = LocalLocale.current.platformLocale
    val alarmScheduler = remember(context) { AlarmScheduler(context) }
    val dayFormatter = remember(locale) { SimpleDateFormat("EEE", locale) }
    val nextAlarmLabel = remember(minuteEpoch, settings.alarmsJson, use24Hour, alarmScheduler, dayFormatter) {
        val ms = alarmScheduler.getNextSystemAlarmMillis()
        ms?.let {
            val day = dayFormatter.format(Date(it))
            "$day ${TimeFormatHelper.formatShortTime(it, use24Hour)}"
        }
    }

    // Global Media Sleep Timer watcher: pauses playback cleanly even if user swiped back to Clocks
    LaunchedEffect(SleepTimerManager.endEpochMs) {
        val targetEnd = SleepTimerManager.endEpochMs
        if (targetEnd <= 0L) return@LaunchedEffect
        val waitMs = targetEnd - System.currentTimeMillis()
        if (waitMs > 0L) delay(waitMs)
        if (SleepTimerManager.endEpochMs == targetEnd && targetEnd > 0L) {
            SleepTimerManager.cancel()
            mediaBridge.pause()
        }
    }

    // Periodic Weather (30 min) & deduplicated Calendar (3 min) refresh
    LaunchedEffect(Unit) {
        while (true) {
            weather = weatherRepo.getWeather(forceRefresh = false)
            delay(30 * 60 * 1000L)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            upcomingEvents = calendarRepo.getUpcomingEvents(limit = 5)
            delay(3 * 60 * 1000L)
        }
    }

    // Burn-in protection: shift pixels every 60 seconds when enabled
    var shiftIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(settings.burnInProtectionEnabled) {
        if (!settings.burnInProtectionEnabled) {
            shiftIndex = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(60_000L)
            shiftIndex = (shiftIndex + 1) % 8
        }
    }
    val density = LocalDensity.current
    val shiftOffsets = remember(density) {
        with(density) {
            val s4 = 4.dp.roundToPx()
            val s3 = 3.dp.roundToPx()
            listOf(
                IntOffset(0, 0), IntOffset(s4, s3), IntOffset(s4, -s3), IntOffset(0, -s4),
                IntOffset(-s4, -s3), IntOffset(-s4, s3), IntOffset(-s3, s4), IntOffset(s3, s4)
            )
        }
    }

    // Sync vertical face pager when preference updates externally (e.g. from Settings)
    LaunchedEffect(settings.selectedFace) {
        val target = allFaces.indexOf(settings.selectedFace).coerceAtLeast(0)
        if (verticalFacePagerState.currentPage != target) {
            verticalFacePagerState.scrollToPage(target)
        }
    }

    // Persist vertical face swipe choice
    LaunchedEffect(verticalFacePagerState.settledPage) {
        val face = allFaces[verticalFacePagerState.settledPage]
        if (face != settings.selectedFace) {
            prefs.setSelectedFace(face)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(settings.autoFadeHudEnabled) {
                detectTapGestures(
                    onTap = {
                        if (settings.autoFadeHudEnabled) {
                            hudVisible = true
                            hudInteractionSeq++
                        }
                    },
                    onDoubleTap = { onExit() },
                    onLongPress = {
                        hudVisible = true
                        hudInteractionSeq++
                        activeOverlay = ActiveOverlay.FACE_PICKER
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { if (settings.burnInProtectionEnabled) shiftOffsets[shiftIndex] else IntOffset.Zero }
        ) {
            HorizontalPager(
                state = horizontalPagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (page) {
                    0 -> {
                        VerticalPager(
                            state = verticalFacePagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { faceIdx ->
                            StandByClockFaceHost(
                                faceId = allFaces[faceIdx],
                                accentColor = accentColor,
                                beatMode = settings.beatMode,
                                use24Hour = use24Hour,
                                timeMillisProvider = { frameTimeState.value },
                                minuteEpoch = minuteEpoch,
                                secondEpoch = secondEpoch,
                                isOverheating = telemetry.isOverheating,
                                nextAlarmLabel = nextAlarmLabel,
                                worldTimeCitiesCsv = settings.worldTimeCitiesCsv,
                                onCycleWorldCity = { idx ->
                                    val updated = WorldTimeCatalog.cycleCityAt(settings.worldTimeCitiesCsv, idx)
                                    scope.launch { prefs.setWorldTimeCitiesCsv(updated) }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    1 -> {
                        WidgetsPage(
                            leftWidget = settings.leftWidget,
                            rightWidget = settings.rightWidget,
                            accentColor = accentColor,
                            beatMode = settings.beatMode,
                            selectedFace = activeFace,
                            use24Hour = use24Hour,
                            useFahrenheit = settings.useFahrenheit,
                            worldTimeCitiesCsv = settings.worldTimeCitiesCsv,
                            timeMillisProvider = { frameTimeState.value },
                            minuteEpoch = minuteEpoch,
                            weather = weather,
                            upcomingEvents = remember(upcomingEvents, privacyRedacted) {
                                PrivacyRedactor.redactCalendarEvents(upcomingEvents, privacyRedacted)
                            },
                            privacyRedacted = privacyRedacted,
                            nextAlarmLabel = nextAlarmLabel,
                            telemetry = telemetry,
                            nowPlaying = nowPlaying,
                            mediaBridge = mediaBridge,
                            nightModeActive = nightModeActive,
                            onCycleLeft = {
                                hudInteractionSeq++
                                val next = WidgetType.entries[(settings.leftWidget.ordinal + 1) % WidgetType.entries.size]
                                scope.launch { prefs.setLeftWidget(next) }
                            },
                            onCycleRight = {
                                hudInteractionSeq++
                                val next = WidgetType.entries[(settings.rightWidget.ordinal + 1) % WidgetType.entries.size]
                                scope.launch { prefs.setRightWidget(next) }
                            },
                            onSelectLeft = { next ->
                                hudInteractionSeq++
                                scope.launch { prefs.setLeftWidget(next) }
                            },
                            onSelectRight = { next ->
                                hudInteractionSeq++
                                scope.launch { prefs.setRightWidget(next) }
                            },
                            onOpenChargingPanel = {
                                hudInteractionSeq++
                                activeOverlay = ActiveOverlay.CHARGING
                            }
                        )
                    }

                    2 -> {
                        MediaPage(
                            nowPlaying = nowPlaying,
                            mediaBridge = mediaBridge,
                            accentColor = accentColor,
                            nightModeActive = nightModeActive,
                            ambientGlowEnabled = settings.ambientAlbumGlowEnabled,
                            isOverheating = telemetry.isOverheating
                        )
                    }

                    3 -> {
                        PhotosPage(
                            context = context,
                            folderTreeUri = settings.photoTreeUri,
                            accentColor = accentColor,
                            minuteEpoch = minuteEpoch,
                            isOverheating = telemetry.isOverheating,
                            privacyRedacted = privacyRedacted,
                            use24Hour = use24Hour,
                            nightModeActive = nightModeActive
                        )
                    }
                }
            }
        }

        // Discreet top-left Dial & Movement Switcher trigger (fades out cleanly after 4s)
        if (showHud) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .displayCutoutPadding()
                    .offset { if (settings.burnInProtectionEnabled) shiftOffsets[shiftIndex] else IntOffset.Zero }
                    .padding(12.dp)
                    .size(44.dp)
                    .graphicsLayer { alpha = 0.55f * hudAlpha }
                    .clip(CircleShape)
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                    .clickable(enabled = hudVisible) {
                        hudInteractionSeq++
                        activeOverlay = ActiveOverlay.FACE_PICKER
                    },
                contentAlignment = Alignment.Center
            ) {
                TuneIcon(
                    color = if (nightModeActive) LumeColors.NightCrimson else LumeColors.TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Bottom HUD: Accessible page indicator dots + bedside utility pill bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .displayCutoutPadding()
                    .offset { if (settings.burnInProtectionEnabled) shiftOffsets[shiftIndex] else IntOffset.Zero }
                    .padding(bottom = LumeSpace.Sm)
                    .graphicsLayer { alpha = hudAlpha },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0..3) {
                        val selected = horizontalPagerState.currentPage == i
                        Box(
                            modifier = Modifier
                                .height(24.dp)
                                .clickable(enabled = hudVisible) {
                                    hudInteractionSeq++
                                    scope.launch { horizontalPagerState.animateScrollToPage(i) }
                                }
                                .padding(horizontal = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 20.dp else 6.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(LumeRadius.Pill))
                                    .background(if (selected) accentColor else LumeColors.ElevatedBorder)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(LumeRadius.Pill))
                        .background(Color(0xD8101016))
                        .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Pill))
                        .padding(horizontal = LumeSpace.Md, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillAction("Alarms", accentColor, enabled = hudVisible) {
                        hudInteractionSeq++
                        activeOverlay = ActiveOverlay.ALARMS
                    }
                    PillAction("Stopwatch", LumeColors.TextPrimary, enabled = hudVisible) {
                        hudInteractionSeq++
                        activeOverlay = ActiveOverlay.STOPWATCH
                    }
                    PillAction(
                        String.format(Locale.US, "%.0fW · %d%%", telemetry.watts, telemetry.percent),
                        if (telemetry.isOverheating) LumeColors.DangerRed else LumeColors.TextSecondary,
                        enabled = hudVisible
                    ) {
                        hudInteractionSeq++
                        activeOverlay = ActiveOverlay.CHARGING
                    }
                    PillAction("Bixby", LumeColors.InfoBlue, enabled = hudVisible) {
                        hudInteractionSeq++
                        bixbyStatus = if (privacyRedacted) {
                            "Unlock device to use Bixby"
                        } else {
                            BixbyLauncher.launch(context)
                        }
                    }
                }
            }
        }

        // Transient Bixby status feedback
        bixbyStatus?.let { msg ->
            LaunchedEffect(msg) {
                delay(3500L)
                bixbyStatus = null
            }
            Text(
                text = msg,
                color = LumeColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = LumeSpace.Lg)
                    .clip(RoundedCornerShape(LumeRadius.Pill))
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(LumeRadius.Pill))
                    .padding(horizontal = LumeSpace.Lg, vertical = LumeSpace.Sm)
            )
        }

        // Smooth animated overlays
        AnimatedVisibility(
            visible = activeOverlay != ActiveOverlay.NONE,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            when (activeOverlay) {
                ActiveOverlay.FACE_PICKER -> {
                    FaceAndColorPickerOverlay(
                        selectedFace = settings.selectedFace,
                        selectedAccent = settings.accentColorArgb,
                        selectedBeat = settings.beatMode,
                        onPickFace = { face ->
                            scope.launch {
                                prefs.setSelectedFace(face)
                                horizontalPagerState.scrollToPage(0)
                                verticalFacePagerState.scrollToPage(allFaces.indexOf(face))
                            }
                        },
                        onPickAccent = { argb -> scope.launch { prefs.setAccentColor(argb) } },
                        onPickBeat = { mode -> scope.launch { prefs.setBeatMode(mode) } },
                        onClose = { activeOverlay = ActiveOverlay.NONE }
                    )
                }

                ActiveOverlay.ALARMS -> {
                    AlarmsTimersOverlay(
                        context = context,
                        prefs = prefs,
                        settings = settings,
                        accentColor = accentColor,
                        onClose = { activeOverlay = ActiveOverlay.NONE }
                    )
                }

                ActiveOverlay.STOPWATCH -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(LumeColors.ScrimOverlay)
                            .padding(LumeSpace.Xxl),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(LumeSpace.Lg)
                        ) {
                            StopwatchCard(
                                accentColor = accentColor,
                                compact = false,
                                modifier = Modifier
                                    .fillMaxWidth(0.86f)
                                    .widthIn(max = 640.dp)
                            )
                            LumeSecondaryPillButton(
                                text = "Done",
                                onClick = { activeOverlay = ActiveOverlay.NONE }
                            )
                        }
                    }
                }

                ActiveOverlay.CHARGING -> {
                    ChargingPanelOverlay(
                        telemetry = telemetry,
                        accentColor = accentColor,
                        onClose = { activeOverlay = ActiveOverlay.NONE }
                    )
                }

                ActiveOverlay.NONE -> Unit
            }
        }

        // In-Dream Ringing Alarm/Timer Banner
        AnimatedVisibility(
            visible = ringingAlert != null,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(150))
        ) {
            ringingAlert?.let { alert ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(LumeColors.ScrimOverlay),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(LumeSpace.Xl)
                    ) {
                        Text(
                            text = if (alert.isTimer) "TIMER FINISHED" else "ALARM",
                            color = accentColor,
                            fontSize = 15.sp,
                            letterSpacing = 2.8.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = alert.label,
                            color = LumeColors.TextPrimary,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(LumeSpace.Lg)) {
                            if (!alert.isTimer) {
                                LumeSecondaryPillButton(
                                    text = "SNOOZE (${alert.snoozeMinutes}m)",
                                    height = 58.dp,
                                    onClick = {
                                        context.sendBroadcast(
                                            Intent(context, AlarmReceiver::class.java).apply {
                                                action = AlarmReceiver.ACTION_SNOOZE
                                                putExtra(AlarmReceiver.EXTRA_ID, alert.id)
                                                putExtra(AlarmReceiver.EXTRA_LABEL, alert.label)
                                                putExtra(AlarmReceiver.EXTRA_SNOOZE_MIN, alert.snoozeMinutes)
                                            }
                                        )
                                    }
                                )
                            }
                            LumePrimaryPillButton(
                                text = "STOP",
                                accentColor = accentColor,
                                height = 58.dp,
                                onClick = {
                                    context.sendBroadcast(
                                        Intent(context, AlarmReceiver::class.java).apply {
                                            action = AlarmReceiver.ACTION_STOP
                                            putExtra(AlarmReceiver.EXTRA_ID, alert.id)
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Night Mode red tint veil driven by ambient light sensor
        if (nightModeActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x558B0000))
            )
        }
    }
}

@Composable
private fun PillAction(label: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(LumeRadius.Pill))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FaceAndColorPickerOverlay(
    selectedFace: ClockFaceId,
    selectedAccent: Long,
    selectedBeat: BeatMode,
    onPickFace: (ClockFaceId) -> Unit,
    onPickAccent: (Long) -> Unit,
    onPickBeat: (BeatMode) -> Unit,
    onClose: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val activeAccent = Color(selectedAccent)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumeColors.ScrimOverlay)
            .padding(LumeSpace.Xl),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 760.dp)
                .clip(RoundedCornerShape(LumeRadius.Overlay))
                .background(LumeColors.CardSurface)
                .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(LumeRadius.Overlay))
                .padding(LumeSpace.Xl),
            verticalArrangement = Arrangement.spacedBy(LumeSpace.Lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "CUSTOMIZE DIAL",
                        color = activeAccent,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = selectedFace.displayName,
                        color = LumeColors.TextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                LumePrimaryPillButton(
                    text = "Done",
                    accentColor = activeAccent,
                    height = LumeTouch.CompactTarget,
                    onClick = onClose
                )
            }

            // 9 Clock Faces Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                items(ClockFaceId.entries) { face ->
                    val active = face == selectedFace
                    Box(
                        modifier = Modifier
                            .heightIn(min = LumeTouch.CompactTarget)
                            .clip(RoundedCornerShape(LumeRadius.Chip))
                            .background(if (active) LumeColors.SelectedSurface else LumeColors.ElevatedSurface)
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) activeAccent else LumeColors.CardBorder,
                                shape = RoundedCornerShape(LumeRadius.Chip)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPickFace(face)
                            }
                            .padding(horizontal = 15.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = face.displayName,
                            color = if (active) LumeColors.TextPrimary else LumeColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Accents + Beat Movement Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LumeColors.AccentSwatches.forEach { (_, argb) ->
                        val active = argb == selectedAccent
                        Box(
                            modifier = Modifier
                                .size(LumeTouch.CompactTarget)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPickAccent(argb)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        if (active) 3.dp else 1.dp,
                                        if (active) LumeColors.TextPrimary else LumeColors.ElevatedBorder,
                                        CircleShape
                                    )
                            )
                        }
                    }
                }

                val beatLabels = remember { BeatMode.entries.map { it.displayName } }
                LumeSegmentedTabs(
                    labels = beatLabels,
                    selectedIndex = selectedBeat.ordinal,
                    accentColor = activeAccent,
                    onSelect = { idx -> onPickBeat(BeatMode.entries[idx]) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
