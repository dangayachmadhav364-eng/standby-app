package com.personal.standby.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.alarm.AlarmJsonCodec
import com.personal.standby.alarm.AlarmReceiver
import com.personal.standby.alarm.AlarmScheduler
import com.personal.standby.alarm.AlarmStateBus
import com.personal.standby.alarm.SunriseRampPolicy
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.data.CalendarEventItem
import com.personal.standby.data.CalendarRepository
import com.personal.standby.data.DisplaySleepPolicy
import com.personal.standby.data.MotionWakeMonitor
import com.personal.standby.data.WeatherRepository
import com.personal.standby.data.WeatherSnapshot
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NotificationAlertBus
import com.personal.standby.media.NowPlayingState
import com.personal.standby.media.SleepSoundEngine
import com.personal.standby.media.SleepTimerManager
import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.DisplaySleepMode
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.prefs.WidgetType
import com.personal.standby.security.PrivacyRedactor
import com.personal.standby.ui.components.AlarmsTimersOverlay
import com.personal.standby.ui.components.ChargingPanelOverlay
import com.personal.standby.ui.components.LiveActivityPill
import com.personal.standby.ui.components.LumePrimaryPillButton
import com.personal.standby.ui.components.LumeSecondaryPillButton
import com.personal.standby.ui.components.LumeSegmentedTabs
import com.personal.standby.ui.components.NotificationBannerOverlay
import com.personal.standby.ui.components.StopwatchCard
import com.personal.standby.ui.components.TuneIcon
import com.personal.standby.ui.components.WorldCityPickerSheet
import com.personal.standby.ui.components.WorldCitySlotEditor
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
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import com.personal.standby.widget.AnalogDialWidgetProvider
import com.personal.standby.widget.BatteryGaugeWidgetProvider
import com.personal.standby.widget.LiveClockWidgetProvider
import com.personal.standby.widget.QuickDockWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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
    var activeOverlay by remember { mutableStateOf(ActiveOverlay.NONE) }
    var lastOverlay by remember { mutableStateOf(ActiveOverlay.FACE_PICKER) }
    val displayOverlay = if (activeOverlay != ActiveOverlay.NONE) activeOverlay else lastOverlay

    var cityPickerSlot by remember { mutableStateOf<Int?>(null) }
    var lastCityPickerSlot by remember { mutableIntStateOf(0) }

    val ringingAlert by AlarmStateBus.ringing.collectAsState()
    var lastRingingAlert by remember { mutableStateOf(ringingAlert) }
    val displayRingingAlert = ringingAlert ?: lastRingingAlert

    val rawNotifAlert by NotificationAlertBus.active.collectAsState()
    val notifAlert = if (settings.standByNotificationsEnabled && ringingAlert == null) rawNotifAlert else null

    // Hardware-grade monochrome red Night Mode RenderEffect (zero green/blue subpixels lit on OLED)
    val nightModeRenderEffect = remember {
        val redScale = 0.92f
        val matrix = ColorMatrix(
            floatArrayOf(
                0.2126f * redScale, 0.7152f * redScale, 0.0722f * redScale, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix)).asComposeRenderEffect()
    }

    // Active running timer countdown for the top-center Live Activity pill
    val runningTimers = remember(settings.timersJson) {
        AlarmJsonCodec.decodeTimers(settings.timersJson).filter { it.isRunning && it.endEpochMillis > 0L }
    }
    var activeTimerRemainingMs by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(runningTimers) {
        if (runningTimers.isEmpty()) {
            activeTimerRemainingMs = null
            return@LaunchedEffect
        }
        while (true) {
            val now = System.currentTimeMillis()
            val soonest = runningTimers.minOfOrNull { it.endEpochMillis - now }
            if (soonest == null || soonest <= 0L) {
                activeTimerRemainingMs = null
                break
            }
            activeTimerRemainingMs = soonest
            delay(1_000L)
        }
    }

    androidx.compose.runtime.SideEffect {
        if (activeOverlay != ActiveOverlay.NONE && lastOverlay != activeOverlay) {
            lastOverlay = activeOverlay
        }
        cityPickerSlot?.let { slot ->
            if (lastCityPickerSlot != slot) {
                lastCityPickerSlot = slot
            }
        }
        if (ringingAlert != null && lastRingingAlert != ringingAlert) {
            lastRingingAlert = ringingAlert
        }
    }

    val locale = LocalLocale.current.platformLocale
    val alarmScheduler = remember(context) { AlarmScheduler(context) }
    val dayFormatter = remember(locale) { SimpleDateFormat("EEE", locale) }
    val nextAlarmTriggerMs = remember(minuteEpoch, settings.alarmsJson, alarmScheduler) {
        alarmScheduler.getNextSystemAlarmMillis()
    }
    val nextAlarmLabel = remember(nextAlarmTriggerMs, use24Hour, dayFormatter) {
        nextAlarmTriggerMs?.let {
            val day = dayFormatter.format(Date(it))
            "$day ${TimeFormatHelper.formatShortTime(it, use24Hour)}"
        }
    }

    // Pre-alarm Sunrise Wake-Up Ramp (warm wash + gentle Activity brightness lift)
    var sunriseRamp by remember { mutableStateOf(SunriseRampPolicy.INACTIVE) }
    LaunchedEffect(settings.sunriseRampEnabled, settings.sunriseRampMinutes, nextAlarmTriggerMs) {
        if (!settings.sunriseRampEnabled || nextAlarmTriggerMs == null) {
            sunriseRamp = SunriseRampPolicy.INACTIVE
            return@LaunchedEffect
        }
        while (true) {
            val state = SunriseRampPolicy.evaluate(
                nowMillis = System.currentTimeMillis(),
                nextAlarmEpochMs = nextAlarmTriggerMs,
                enabled = true,
                rampDurationMinutes = settings.sunriseRampMinutes.coerceIn(5, 15)
            )
            sunriseRamp = state
            delay(if (state.active) 1_000L else 5_000L)
        }
    }

    // Gently lift window brightness during sunrise ramp when hosted by an Activity, restoring cleanly after
    val localContext = LocalContext.current
    val hostActivity = remember(localContext) { localContext.findActivity() }
    val savedBrightnessRef = remember(hostActivity) { floatArrayOf(Float.NaN) }
    DisposableEffect(hostActivity) {
        onDispose {
            val activity = hostActivity
            val saved = savedBrightnessRef[0]
            if (activity != null && !saved.isNaN()) {
                try {
                    val lp = activity.window.attributes
                    lp.screenBrightness = saved
                    activity.window.attributes = lp
                } catch (_: Exception) {}
                savedBrightnessRef[0] = Float.NaN
            }
        }
    }
    LaunchedEffect(hostActivity, sunriseRamp.active, sunriseRamp.targetBrightness, telemetry.isOverheating) {
        val activity = hostActivity ?: return@LaunchedEffect
        try {
            val lp = activity.window.attributes
            if (sunriseRamp.active && !telemetry.isOverheating) {
                if (savedBrightnessRef[0].isNaN()) {
                    savedBrightnessRef[0] = lp.screenBrightness
                }
                val target = sunriseRamp.targetBrightness.coerceIn(0.05f, 0.75f)
                if (lp.screenBrightness != target) {
                    lp.screenBrightness = target
                    activity.window.attributes = lp
                }
            } else if (!savedBrightnessRef[0].isNaN()) {
                lp.screenBrightness = savedBrightnessRef[0]
                activity.window.attributes = lp
                savedBrightnessRef[0] = Float.NaN
            }
        } catch (_: Exception) {}
    }

    // Keep home screen widget SharedPreferences mirror synced without main-thread DataStore reads
    LaunchedEffect(
        settings.accentColorArgb,
        settings.overlayLaunchEnabled,
        nextAlarmLabel,
        settings.homeWidgetBg,
        settings.showHomeWidgetLabels,
        settings.widgetVisualStyle
    ) {
        LiveClockWidgetProvider.syncPrefs(
            context = context,
            accentColorArgb = settings.accentColorArgb,
            overlayLaunchEnabled = settings.overlayLaunchEnabled,
            nextAlarmLabel = nextAlarmLabel,
            homeWidgetBg = settings.homeWidgetBg.name,
            showWidgetLabels = settings.showHomeWidgetLabels,
            widgetMono = settings.widgetVisualStyle == com.personal.standby.prefs.WidgetVisualStyle.MONO
        )
        AnalogDialWidgetProvider.refreshAll(context)
        BatteryGaugeWidgetProvider.refreshAll(context)
        QuickDockWidgetProvider.refreshAll(context)
    }

    // Display Sleep (*Never*, *20s*, *Auto in Dark*) + Nudge/Tap-to-Wake
    var wakeSeq by remember { mutableIntStateOf(0) }
    var isDisplayAsleep by remember { mutableStateOf(false) }
    LaunchedEffect(
        settings.displaySleepMode,
        nightModeActive,
        wakeSeq,
        activeOverlay,
        cityPickerSlot,
        ringingAlert,
        notifAlert,
        sunriseRamp.active,
        horizontalPagerState.currentPage,
        verticalFacePagerState.currentPage
    ) {
        isDisplayAsleep = false
        if (settings.displaySleepMode == DisplaySleepMode.NEVER || sunriseRamp.active) return@LaunchedEffect
        delay(DisplaySleepPolicy.SLEEP_IDLE_MS)
        isDisplayAsleep = DisplaySleepPolicy.shouldSleep(
            mode = settings.displaySleepMode,
            nightModeActive = nightModeActive,
            hasActiveOverlay = activeOverlay != ActiveOverlay.NONE || cityPickerSlot != null,
            hasRingingAlert = ringingAlert != null,
            hasNotificationBanner = notifAlert != null,
            idleDurationMs = DisplaySleepPolicy.SLEEP_IDLE_MS
        )
    }

    if (isDisplayAsleep) {
        DisposableEffect(context) {
            val monitor = MotionWakeMonitor(context) {
                isDisplayAsleep = false
                wakeSeq++
            }
            monitor.start()
            onDispose { monitor.stop() }
        }
    }

    // Auto-fading bedside HUD state (fades out after 4s of inactivity, wakes on tap or swipe)
    var hudInteractionSeq by remember { mutableIntStateOf(0) }
    var hudVisible by remember { mutableStateOf(true) }
    LaunchedEffect(
        settings.autoFadeHudEnabled,
        hudInteractionSeq,
        activeOverlay,
        cityPickerSlot,
        ringingAlert,
        horizontalPagerState.currentPage,
        verticalFacePagerState.currentPage
    ) {
        if (!settings.autoFadeHudEnabled || activeOverlay != ActiveOverlay.NONE || cityPickerSlot != null || ringingAlert != null) {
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

    // Global Media Sleep Timer watcher: pauses playback & stops offline sleep sounds even after swiping away
    LaunchedEffect(SleepTimerManager.endEpochMs) {
        val targetEnd = SleepTimerManager.endEpochMs
        if (targetEnd <= 0L) return@LaunchedEffect
        val waitMs = targetEnd - System.currentTimeMillis()
        if (waitMs > 0L) delay(waitMs)
        if (SleepTimerManager.endEpochMs == targetEnd && targetEnd > 0L) {
            SleepTimerManager.cancel()
            mediaBridge.pause()
            SleepSoundEngine.stop()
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
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .graphicsLayer {
                renderEffect = if (nightModeActive) nightModeRenderEffect else null
            }
            .pointerInput(settings.autoFadeHudEnabled) {
                detectTapGestures(
                    onTap = {
                        wakeSeq++
                        if (settings.autoFadeHudEnabled) {
                            hudVisible = true
                            hudInteractionSeq++
                        }
                    },
                    onDoubleTap = { onExit() },
                    onLongPress = {
                        wakeSeq++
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
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (!telemetry.isOverheating) {
                                val offset = (horizontalPagerState.currentPage - page) +
                                    horizontalPagerState.currentPageOffsetFraction
                                val s = LumeMotion.pagerScale(offset, minScale = 0.94f)
                                scaleX = s
                                scaleY = s
                                alpha = LumeMotion.pagerAlpha(offset, minAlpha = 0.35f)
                            }
                        }
                ) {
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
                                homeLat = settings.weatherLat,
                                homeLon = settings.weatherLon,
                                homeCityLabel = settings.weatherCityLabel,
                                onCycleWorldCity = { idx ->
                                    val updated = WorldTimeCatalog.cycleCityAt(settings.worldTimeCitiesCsv, idx)
                                    scope.launch { prefs.setWorldTimeCitiesCsv(updated) }
                                },
                                onOpenCityPicker = { slot ->
                                    wakeSeq++
                                    hudInteractionSeq++
                                    cityPickerSlot = slot
                                },
                                sunriseEpochMs = weather?.sunriseEpochMs,
                                sunsetEpochMs = weather?.sunsetEpochMs,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (!telemetry.isOverheating) {
                                            val fOffset = (verticalFacePagerState.currentPage - faceIdx) +
                                                verticalFacePagerState.currentPageOffsetFraction
                                            val s = LumeMotion.pagerScale(fOffset, minScale = 0.92f)
                                            scaleX = s
                                            scaleY = s
                                            alpha = LumeMotion.pagerAlpha(fOffset, minAlpha = 0.30f)
                                        }
                                    }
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
                            smartStackEnabled = settings.smartStackEnabled,
                            idleChromeFadeEnabled = settings.idleChromeFadeEnabled,
                            albumGlowEnabled = settings.ambientAlbumGlowEnabled,
                            onUserInteraction = {
                                wakeSeq++
                                if (settings.autoFadeHudEnabled) {
                                    hudVisible = true
                                    hudInteractionSeq++
                                }
                            },
                            controlsVisible = if (settings.idleChromeFadeEnabled) hudVisible else true,
                            monoWidgetStyle = settings.widgetVisualStyle == com.personal.standby.prefs.WidgetVisualStyle.MONO,
                            worldClocksAsList = settings.worldClocksLayout == com.personal.standby.prefs.WorldClocksLayout.LIST,
                            defaultBatteryMetric = try {
                                com.personal.standby.ui.components.BatteryDialMetric.valueOf(settings.defaultBatteryMetric)
                            } catch (_: Exception) {
                                com.personal.standby.ui.components.BatteryDialMetric.PERCENT
                            },
                            defaultWeatherMetric = try {
                                com.personal.standby.ui.components.WeatherDialMetric.valueOf(settings.defaultWeatherMetric)
                            } catch (_: Exception) {
                                com.personal.standby.ui.components.WeatherDialMetric.TEMP
                            },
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
                            },
                            onCycleWorldCity = { idx ->
                                val updated = WorldTimeCatalog.cycleCityAt(settings.worldTimeCitiesCsv, idx)
                                scope.launch { prefs.setWorldTimeCitiesCsv(updated) }
                            },
                            onOpenCityPicker = { slot ->
                                wakeSeq++
                                hudInteractionSeq++
                                cityPickerSlot = slot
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
        }

        // Discreet top-left Dial & Movement Switcher trigger (fades out cleanly after 4s)
        if (showHud) {
            val tuneInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .displayCutoutPadding()
                    .offset { if (settings.burnInProtectionEnabled) shiftOffsets[shiftIndex] else IntOffset.Zero }
                    .padding(all = 12.dp)
                    .lumePressScale(tuneInteraction, pressedScale = 0.90f, enabled = hudVisible)
                    .size(44.dp)
                    .graphicsLayer { alpha = 0.55f * hudAlpha }
                    .clip(CircleShape)
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                    .clickable(interactionSource = tuneInteraction, indication = null, enabled = hudVisible) {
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

            // Bottom HUD: Accessible morphing page indicator dots + bedside utility pill bar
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
                    val dotMinPx = with(density) { 6.dp.roundToPx() }
                    val dotMaxPx = with(density) { 20.dp.roundToPx() }
                    val dotHeightPx = with(density) { 5.dp.roundToPx() }
                    for (i in 0..3) {
                        val dotInteraction = remember(i) { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .lumePressScale(dotInteraction, pressedScale = 0.86f, enabled = hudVisible)
                                .height(24.dp)
                                .clickable(interactionSource = dotInteraction, indication = null, enabled = hudVisible) {
                                    hudInteractionSeq++
                                    scope.launch { horizontalPagerState.animateScrollToPage(i) }
                                }
                                .padding(horizontal = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .layout { measurable, constraints ->
                                        val continuous = horizontalPagerState.currentPage +
                                            horizontalPagerState.currentPageOffsetFraction
                                        val activeFrac = LumeMotion.dotActiveFraction(i, continuous)
                                        val w = (dotMinPx + (dotMaxPx - dotMinPx) * activeFrac).roundToInt()
                                        val placeable = measurable.measure(
                                            constraints.copy(
                                                minWidth = w,
                                                maxWidth = w,
                                                minHeight = dotHeightPx,
                                                maxHeight = dotHeightPx
                                            )
                                        )
                                        layout(w, dotHeightPx) { placeable.placeRelative(0, 0) }
                                    }
                                    .clip(RoundedCornerShape(LumeRadius.Pill))
                                    .drawBehind {
                                        val continuous = horizontalPagerState.currentPage +
                                            horizontalPagerState.currentPageOffsetFraction
                                        val activeFrac = LumeMotion.dotActiveFraction(i, continuous)
                                        drawRect(lerp(LumeColors.ElevatedBorder, accentColor, activeFrac))
                                    }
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
                        if (telemetry.isOverheating) {
                            String.format(Locale.US, "%.0fW · %d%% · %.0f°C", telemetry.watts, telemetry.percent, telemetry.tempC)
                        } else {
                            String.format(Locale.US, "%.0fW · %d%%", telemetry.watts, telemetry.percent)
                        },
                        if (telemetry.isOverheating) LumeColors.DangerRed else LumeColors.TextSecondary,
                        enabled = hudVisible
                    ) {
                        hudInteractionSeq++
                        activeOverlay = ActiveOverlay.CHARGING
                    }
                }
            }
        }

        // Smooth spring-animated overlays (displayOverlay keeps exit frame visible until fade finishes)
        AnimatedVisibility(
            visible = activeOverlay != ActiveOverlay.NONE,
            enter = fadeIn(LumeMotion.sheetFadeIn()) +
                scaleIn(initialScale = 0.94f, animationSpec = LumeMotion.sheetSpring()) +
                slideInVertically(initialOffsetY = { it / 22 }),
            exit = fadeOut(LumeMotion.sheetFadeOut()) +
                scaleOut(targetScale = 0.96f, animationSpec = LumeMotion.sheetFadeOut()) +
                slideOutVertically(targetOffsetY = { it / 28 })
        ) {
            when (displayOverlay) {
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
                            .padding(all = LumeSpace.Xxl),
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
            enter = fadeIn(LumeMotion.sheetFadeIn()) +
                scaleIn(initialScale = 0.92f, animationSpec = LumeMotion.sheetSpring()),
            exit = fadeOut(LumeMotion.sheetFadeOut()) +
                scaleOut(targetScale = 0.95f, animationSpec = LumeMotion.sheetFadeOut())
        ) {
            displayRingingAlert?.let { alert ->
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

        // Floating top-center iPhone StandBy-style Live Activity pill (timer countdown or Now Playing waveform)
        if (activeOverlay == ActiveOverlay.NONE && ringingAlert == null && notifAlert == null) {
            LiveActivityPill(
                timerRemainingMs = activeTimerRemainingMs,
                isMediaPlaying = nowPlaying.isPlaying && horizontalPagerState.currentPage != 2,
                mediaTitle = nowPlaying.title,
                accentColor = accentColor,
                nightModeActive = nightModeActive,
                isOverheating = telemetry.isOverheating,
                onTapTimer = {
                    wakeSeq++
                    hudInteractionSeq++
                    activeOverlay = ActiveOverlay.ALARMS
                },
                onTapMedia = {
                    wakeSeq++
                    hudInteractionSeq++
                    scope.launch { horizontalPagerState.animateScrollToPage(2) }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .displayCutoutPadding()
                    .offset { if (settings.burnInProtectionEnabled) shiftOffsets[shiftIndex] else IntOffset.Zero }
                    .padding(top = 12.dp)
            )
        }

        // Glanceable full-screen notification takeover with tap-to-reveal privacy
        NotificationBannerOverlay(
            alert = notifAlert,
            accentColor = accentColor,
            tapToReveal = settings.notificationTapToReveal,
            nightModeActive = nightModeActive,
            onDismiss = {
                wakeSeq++
                NotificationAlertBus.dismiss(notifAlert?.key)
            }
        )

        // Interactive World City Picker overlay (glass sheet respecting Night Mode & overheating)
        AnimatedVisibility(
            visible = cityPickerSlot != null,
            enter = fadeIn(LumeMotion.sheetFadeIn()),
            exit = fadeOut(LumeMotion.sheetFadeOut())
        ) {
            WorldCityPickerSheet(
                slotIndex = cityPickerSlot ?: lastCityPickerSlot,
                currentCsv = settings.worldTimeCitiesCsv,
                accentColor = accentColor,
                nightModeActive = nightModeActive,
                isOverheating = telemetry.isOverheating,
                use24Hour = use24Hour,
                minuteEpoch = minuteEpoch,
                onSelectCity = { slot, code ->
                    val updated = WorldCitySlotEditor.replaceCitySlot(settings.worldTimeCitiesCsv, slot, code)
                    scope.launch { prefs.setWorldTimeCitiesCsv(updated) }
                    cityPickerSlot = null
                    hudInteractionSeq++
                },
                onDismiss = {
                    cityPickerSlot = null
                    hudInteractionSeq++
                }
            )
        }

        // Pure OLED #000000 Display Sleep curtain (wakes on tap or MotionWakeMonitor nudge)
        AnimatedVisibility(
            visible = isDisplayAsleep,
            enter = fadeIn(tween(durationMillis = 420)),
            exit = fadeOut(tween(durationMillis = 220))
        ) {
            val wakeInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable(interactionSource = wakeInteraction, indication = null) {
                        isDisplayAsleep = false
                        wakeSeq++
                        hudVisible = true
                        hudInteractionSeq++
                    }
            )
        }
    }

    // Sunrise Wake-Up Ramp warm wash sits outside the red RenderEffect layer so dawn amber/gold stays true
    if (sunriseRamp.active && !telemetry.isOverheating) {
        val rampColor = Color(sunriseRamp.argbColor)
        val rampAlpha = (0.04f + 0.34f * sunriseRamp.progress).coerceIn(0f, 0.38f)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val horizonCenter = Offset(size.width * 0.5f, size.height * 0.92f)
                    val radius = size.maxDimension * 0.95f
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                rampColor.copy(alpha = rampAlpha),
                                rampColor.copy(alpha = rampAlpha * 0.42f),
                                Color.Transparent
                            ),
                            center = horizonCenter,
                            radius = radius
                        )
                    )
                }
        )
    }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun PillAction(label: String, color: Color, enabled: Boolean = true, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .lumePressScale(interactionSource, pressedScale = 0.92f, enabled = enabled)
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(LumeRadius.Pill))
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled) {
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
    val activeAccent by animateColorAsState(
        targetValue = Color(selectedAccent),
        animationSpec = tween(durationMillis = 200, easing = LumeMotion.CrownEase),
        label = "pickerAccent"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LumeColors.ScrimOverlay)
            .padding(all = LumeSpace.Xl),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 760.dp)
                .clip(RoundedCornerShape(LumeRadius.Overlay))
                .background(LumeColors.CardSurface)
                .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(LumeRadius.Overlay))
                .padding(all = LumeSpace.Xl),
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

            // 10 Clock Faces Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                items(
                    items = ClockFaceId.entries,
                    key = { it.name },
                    contentType = { "clockFaceChip" }
                ) { face ->
                    val active = face == selectedFace
                    val chipInteraction = remember(face.name) { MutableInteractionSource() }
                    val chipBg by animateColorAsState(
                        targetValue = if (active) LumeColors.SelectedSurface else LumeColors.ElevatedSurface,
                        animationSpec = tween(durationMillis = 180, easing = LumeMotion.CrownEase),
                        label = "faceChipBg"
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = if (active) activeAccent else LumeColors.CardBorder,
                        animationSpec = tween(durationMillis = 180, easing = LumeMotion.CrownEase),
                        label = "faceChipBorder"
                    )
                    Box(
                        modifier = Modifier
                            .lumePressScale(chipInteraction, pressedScale = 0.93f)
                            .heightIn(min = LumeTouch.CompactTarget)
                            .clip(RoundedCornerShape(LumeRadius.Chip))
                            .background(chipBg)
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = chipBorder,
                                shape = RoundedCornerShape(LumeRadius.Chip)
                            )
                            .clickable(interactionSource = chipInteraction, indication = null) {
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
                        val swatchInteraction = remember(argb) { MutableInteractionSource() }
                        val swatchScale = animateFloatAsState(
                            targetValue = if (active) 1.14f else 1.0f,
                            animationSpec = LumeMotion.microSpring(),
                            label = "swatchScale"
                        )
                        Box(
                            modifier = Modifier
                                .lumePressScale(swatchInteraction, pressedScale = 0.86f)
                                .size(LumeTouch.CompactTarget)
                                .clickable(interactionSource = swatchInteraction, indication = null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPickAccent(argb)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .graphicsLayer {
                                        val s = swatchScale.value
                                        scaleX = s
                                        scaleY = s
                                    }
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
