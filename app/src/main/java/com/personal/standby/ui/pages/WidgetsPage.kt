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
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.data.CalendarEventItem
import com.personal.standby.data.WeatherRepository
import com.personal.standby.data.WeatherSnapshot
import java.util.Locale
import java.util.TimeZone
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NowPlayingState
import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.components.BatteryDialMetric
import com.personal.standby.ui.components.CycleIcon
import com.personal.standby.ui.components.LumeEmptyStateCard
import com.personal.standby.ui.components.LumeStatusBadge
import com.personal.standby.ui.components.MusicPlaceholderIcon
import com.personal.standby.ui.components.PauseIcon
import com.personal.standby.ui.components.PlayIcon
import com.personal.standby.ui.components.SkipNextIcon
import com.personal.standby.ui.components.SkipPreviousIcon
import com.personal.standby.ui.components.StopwatchCard
import com.personal.standby.ui.components.WeatherDialMetric
import com.personal.standby.ui.faces.StandByClockFaceHost
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val IDLE_CHROME_FADE_MS = 5_000L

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
    onOpenCityPicker: ((Int) -> Unit)? = null,
    onCycleWorldCity: ((Int) -> Unit)? = null,
    smartStackEnabled: Boolean = false,
    idleChromeFadeEnabled: Boolean = true,
    albumGlowEnabled: Boolean = true,
    onUserInteraction: () -> Unit = {},
    controlsVisible: Boolean = true,
    monoWidgetStyle: Boolean = false,
    worldClocksAsList: Boolean = true,
    defaultBatteryMetric: BatteryDialMetric = BatteryDialMetric.PERCENT,
    defaultWeatherMetric: WeatherDialMetric = WeatherDialMetric.TEMP,
    modifier: Modifier = Modifier
) {
    val widgetAccent = if (monoWidgetStyle && !nightModeActive) LumeColors.TextPrimary else accentColor
    val allTypes = remember { WidgetType.entries }
    val leftPager = rememberPagerState(
        initialPage = leftWidget.ordinal.coerceIn(0, allTypes.lastIndex),
        pageCount = { allTypes.size }
    )
    val rightPager = rememberPagerState(
        initialPage = rightWidget.ordinal.coerceIn(0, allTypes.lastIndex),
        pageCount = { allTypes.size }
    )

    // Idle chrome auto-fade state (local wake + 5s timeout, honoring parent controlsVisible)
    var localControlsAwake by remember { mutableStateOf(true) }
    var lastInteractionMs by remember { mutableLongStateOf(0L) }
    var wokeAtElapsedMs by remember { mutableLongStateOf(0L) }
    val currentOnUserInteraction by rememberUpdatedState(onUserInteraction)
    val currentOnSelectLeft by rememberUpdatedState(onSelectLeft)
    val currentOnSelectRight by rememberUpdatedState(onSelectRight)
    val currentLeftWidget by rememberUpdatedState(leftWidget)
    val currentRightWidget by rememberUpdatedState(rightWidget)
    val currentUpcomingEvents by rememberUpdatedState(upcomingEvents)

    val effectiveChromeVisible = !idleChromeFadeEnabled || (controlsVisible && localControlsAwake)
    val chromeAlphaState = animateFloatAsState(
        targetValue = if (effectiveChromeVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (effectiveChromeVisible) 200 else 650),
        label = "widgetsChromeAlpha"
    )
    val isFastCharging = telemetry.pluggedType != 0 &&
        SmartStackPolicy.isFastChargingWatts(telemetry.watts)

    val markInteraction = {
        val now = SystemClock.elapsedRealtime()
        if (!effectiveChromeVisible) {
            wokeAtElapsedMs = now
        }
        localControlsAwake = true
        lastInteractionMs = now
        currentOnUserInteraction()
    }
    val currentMarkInteraction by rememberUpdatedState(markInteraction)
    val canCycleNow: () -> Boolean = {
        !idleChromeFadeEnabled || (
            chromeAlphaState.value > 0.15f &&
                (SystemClock.elapsedRealtime() - wokeAtElapsedMs) >= 250L
            )
    }

    LaunchedEffect(idleChromeFadeEnabled, controlsVisible, lastInteractionMs) {
        if (!idleChromeFadeEnabled || !controlsVisible) return@LaunchedEffect
        localControlsAwake = true
        delay(IDLE_CHROME_FADE_MS)
        localControlsAwake = false
    }

    // Smart Stack manual-override and programmatic-scroll tracking (right stack only)
    var lastManualRightSwipeMs by remember { mutableLongStateOf(0L) }
    var lastAutoSwitchedRight by remember { mutableStateOf<WidgetType?>(null) }
    var pendingAutoTargetRight by remember { mutableStateOf<WidgetType?>(null) }

    // Ambient album glow extracted off the main thread only when a MEDIA widget is visible
    val mediaVisible = allTypes.getOrNull(leftPager.currentPage) == WidgetType.MEDIA ||
        allTypes.getOrNull(rightPager.currentPage) == WidgetType.MEDIA
    var extractedGlow by remember { mutableLongStateOf(0xFF000000L) }
    LaunchedEffect(
        nowPlaying.albumArt,
        albumGlowEnabled,
        nightModeActive,
        telemetry.isOverheating,
        mediaVisible
    ) {
        extractedGlow = if (
            !mediaVisible ||
            !albumGlowEnabled ||
            nightModeActive ||
            telemetry.isOverheating ||
            nowPlaying.albumArt == null ||
            nowPlaying.albumArt.isRecycled
        ) {
            0xFF000000L
        } else {
            withContext(Dispatchers.Default) {
                AlbumGlowExtractor.extractFromBitmap(nowPlaying.albumArt)
            }
        }
    }
    val glowColorState = animateColorAsState(
        targetValue = Color(extractedGlow),
        animationSpec = tween(durationMillis = 700),
        label = "widgetAlbumGlow"
    )

    LaunchedEffect(leftWidget) {
        if (leftPager.currentPage != leftWidget.ordinal) {
            leftPager.scrollToPage(leftWidget.ordinal)
        }
    }
    LaunchedEffect(leftPager.settledPage) {
        val settled = allTypes[leftPager.settledPage]
        if (settled != currentLeftWidget) {
            currentMarkInteraction()
            currentOnSelectLeft(settled)
        }
    }
    LaunchedEffect(rightWidget) {
        if (pendingAutoTargetRight == rightWidget) {
            pendingAutoTargetRight = null
        }
        if (rightPager.currentPage != rightWidget.ordinal) {
            rightPager.scrollToPage(rightWidget.ordinal)
        }
    }
    LaunchedEffect(rightPager.settledPage) {
        val settled = allTypes[rightPager.settledPage]
        if (settled != currentRightWidget) {
            val wasProgrammatic = pendingAutoTargetRight == settled || lastAutoSwitchedRight == settled
            if (wasProgrammatic) {
                if (pendingAutoTargetRight == settled) pendingAutoTargetRight = null
            } else {
                lastManualRightSwipeMs = SystemClock.elapsedRealtime()
                lastAutoSwitchedRight = null
                pendingAutoTargetRight = null
                currentMarkInteraction()
            }
            currentOnSelectRight(settled)
        } else if (pendingAutoTargetRight == settled) {
            pendingAutoTargetRight = null
        }
    }

    LaunchedEffect(
        smartStackEnabled,
        minuteEpoch,
        telemetry.isOverheating,
        isFastCharging,
        nowPlaying.isPlaying,
        weather?.precipProbabilityPct,
        upcomingEvents,
        lastManualRightSwipeMs
    ) {
        if (!smartStackEnabled) {
            lastAutoSwitchedRight = null
            pendingAutoTargetRight = null
            return@LaunchedEffect
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!SmartStackPolicy.shouldAutoSwitch(nowElapsed, lastManualRightSwipeMs)) {
            val remainingMs = (
                SmartStackPolicy.DEFAULT_MANUAL_OVERRIDE_COOLDOWN_MS -
                    (nowElapsed - lastManualRightSwipeMs)
                ).coerceAtLeast(0L)
            if (remainingMs > 0L) {
                delay(remainingMs)
            }
            if (!SmartStackPolicy.shouldAutoSwitch(SystemClock.elapsedRealtime(), lastManualRightSwipeMs)) {
                return@LaunchedEffect
            }
        }
        val nowWallMs = System.currentTimeMillis()
        val hasImminent = currentUpcomingEvents.any { ev ->
            SmartStackPolicy.isEventImminent(
                startMillis = ev.startMillis,
                endMillis = ev.endMillis,
                allDay = ev.allDay,
                nowMillis = nowWallMs
            )
        }
        val inputs = SmartStackInputs(
            isOverheating = telemetry.isOverheating,
            isMediaPlaying = nowPlaying.isPlaying,
            hasImminentEventWithin30Min = hasImminent,
            precipProbabilityPct = weather?.precipProbabilityPct ?: 0,
            isFastCharging = isFastCharging
        )
        val recommended = SmartStackPolicy.recommendWidget(inputs)
        if (recommended == null) {
            lastAutoSwitchedRight = null
        } else if (recommended != currentRightWidget && recommended != lastAutoSwitchedRight) {
            pendingAutoTargetRight = recommended
            try {
                rightPager.animateScrollToPage(recommended.ordinal)
                lastAutoSwitchedRight = recommended
                if (currentRightWidget != recommended) {
                    currentOnSelectRight(recommended)
                }
            } catch (e: CancellationException) {
                if (pendingAutoTargetRight == recommended) {
                    pendingAutoTargetRight = null
                }
                throw e
            }
        }
    }

    val handleCycleLeft = {
        currentMarkInteraction()
        onCycleLeft()
    }
    val handleCycleRight = {
        currentMarkInteraction()
        lastManualRightSwipeMs = SystemClock.elapsedRealtime()
        lastAutoSwitchedRight = null
        pendingAutoTargetRight = null
        onCycleRight()
    }
    val chromeAlphaProvider: () -> Float = { chromeAlphaState.value }
    val glowColorProvider: () -> Color = { glowColorState.value }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(LumeColors.Background)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    currentMarkInteraction()
                }
            }
            .padding(
                start = LumeSpace.Xl,
                top = LumeSpace.Lg,
                end = LumeSpace.Xl,
                bottom = 58.dp
            )
    ) {
        val isLandscape = maxWidth > maxHeight

        val leftStack: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod) {
                VerticalPager(state = leftPager, modifier = Modifier.fillMaxSize()) { idx ->
                    WidgetSlot(
                        type = allTypes[idx],
                        accentColor = widgetAccent,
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
                        glowColorProvider = glowColorProvider,
                        chromeAlphaProvider = chromeAlphaProvider,
                        canCycleNow = canCycleNow,
                        onWakeChrome = currentMarkInteraction,
                        onCycle = handleCycleLeft,
                        onOpenChargingPanel = onOpenChargingPanel,
                        onOpenCityPicker = onOpenCityPicker,
                        onCycleWorldCity = onCycleWorldCity,
                        worldClocksAsList = worldClocksAsList,
                        defaultBatteryMetric = defaultBatteryMetric,
                        defaultWeatherMetric = defaultWeatherMetric,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        val rightStack: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod) {
                VerticalPager(state = rightPager, modifier = Modifier.fillMaxSize()) { idx ->
                    WidgetSlot(
                        type = allTypes[idx],
                        accentColor = widgetAccent,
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
                        glowColorProvider = glowColorProvider,
                        chromeAlphaProvider = chromeAlphaProvider,
                        canCycleNow = canCycleNow,
                        onWakeChrome = currentMarkInteraction,
                        onCycle = handleCycleRight,
                        onOpenChargingPanel = onOpenChargingPanel,
                        onOpenCityPicker = onOpenCityPicker,
                        onCycleWorldCity = onCycleWorldCity,
                        worldClocksAsList = worldClocksAsList,
                        defaultBatteryMetric = defaultBatteryMetric,
                        defaultWeatherMetric = defaultWeatherMetric,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Lg)
            ) {
                leftStack(Modifier.weight(1f).fillMaxHeight())
                rightStack(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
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
    glowColorProvider: () -> Color,
    chromeAlphaProvider: () -> Float,
    canCycleNow: () -> Boolean,
    onWakeChrome: () -> Unit,
    onCycle: () -> Unit,
    onOpenChargingPanel: () -> Unit,
    onOpenCityPicker: ((Int) -> Unit)? = null,
    onCycleWorldCity: ((Int) -> Unit)? = null,
    worldClocksAsList: Boolean = true,
    defaultBatteryMetric: BatteryDialMetric = BatteryDialMetric.PERCENT,
    defaultWeatherMetric: WeatherDialMetric = WeatherDialMetric.TEMP,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale
    val glowModifier = if (type == WidgetType.MEDIA) {
        Modifier.drawBehind {
            val c = glowColorProvider()
            if (c != Color.Black && c.alpha > 0f) {
                val radius = size.minDimension * 0.49f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            c.copy(alpha = 0.48f),
                            c.copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(glowModifier)
            .padding(all = LumeSpace.Lg)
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = LumeTouch.CompactTarget),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
                    ) {
                        Text(
                            text = "UPCOMING & ALARM",
                            color = accentColor,
                            fontSize = 11.5.sp,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (privacyRedacted) {
                            LumeStatusBadge(
                                text = "PRIVATE",
                                fgColor = LumeColors.SetupAmber,
                                bgColor = LumeColors.SetupAmberBg
                            )
                        }
                    }

                    if (upcomingEvents.isEmpty()) {
                        LumeEmptyStateCard(
                            title = if (privacyRedacted) "EVENTS HIDDEN" else "CLEAR SCHEDULE",
                            subtitle = if (privacyRedacted) {
                                "Unlock device to view upcoming events"
                            } else {
                                "No upcoming events in the next 3 days"
                            },
                            accentColor = LumeColors.TextSecondary,
                            framed = false,
                            modifier = Modifier.padding(vertical = LumeSpace.Xs)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            upcomingEvents.take(3).forEachIndexed { idx, ev ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(LumeRadius.Pill))
                                            .background(if (idx == 0) accentColor else LumeColors.ElevatedBorder)
                                    )
                                    Spacer(modifier = Modifier.width(LumeSpace.Md))
                                    Column {
                                        Text(
                                            text = ev.title,
                                            color = LumeColors.TextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ev.timeLabel,
                                            color = LumeColors.TextSecondary,
                                            fontSize = 12.5.sp,
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                        HorizontalDivider(color = LumeColors.Divider, thickness = 1.dp)
                        Text(
                            text = if (!nextAlarmLabel.isNullOrBlank()) "Next Alarm · $nextAlarmLabel" else "No active alarm",
                            color = if (!nextAlarmLabel.isNullOrBlank()) accentColor else LumeColors.TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            WidgetType.WEATHER -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = WeatherRepository.formatTemp(weather.currentTempC, useFahrenheit),
                                color = LumeColors.TextPrimary,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Light,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                            Text(
                                text = "${weather.conditionText} · Feels ${WeatherRepository.formatTemp(weather.apparentTempC, useFahrenheit)}",
                                color = LumeColors.TextSecondary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val rainPart = weather.precipProbabilityPct?.let { "Rain $it%" }
                            val uvPart = weather.uvIndex?.let { String.format(Locale.US, "UV %.0f", it) }
                            val metaLine = listOfNotNull(rainPart, uvPart).joinToString(" · ").ifEmpty {
                                val sr = weather.sunriseEpochMs
                                val ss = weather.sunsetEpochMs
                                if (sr != null && ss != null) {
                                    val tz = TimeZone.getDefault()
                                    "↑ ${WeatherRepository.formatSunTime(sr, tz, use24Hour)} · ↓ ${WeatherRepository.formatSunTime(ss, tz, use24Hour)}"
                                } else {
                                    ""
                                }
                            }
                            if (metaLine.isNotEmpty()) {
                                Text(
                                    text = metaLine,
                                    color = LumeColors.TextMuted,
                                    fontSize = 12.sp,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                            HorizontalDivider(color = LumeColors.Divider, thickness = 1.dp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                weather.hourly.take(4).forEach { h ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = h.hourLabel,
                                            color = LumeColors.TextMuted,
                                            fontSize = 12.sp,
                                            style = TextStyle(fontFeatureSettings = "tnum")
                                        )
                                        Text(
                                            text = "${WeatherRepository.convertTemp(h.tempC, useFahrenheit)}°",
                                            color = LumeColors.TextPrimary,
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            style = TextStyle(fontFeatureSettings = "tnum")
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
                            framed = false
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                    }
                }
            }

            WidgetType.BATTERY -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenChargingPanel()
                        },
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
                            fontWeight = FontWeight.Bold
                        )
                        if (telemetry.isOverheating) {
                            LumeStatusBadge(
                                text = "HOT",
                                fgColor = LumeColors.DangerRed,
                                bgColor = LumeColors.DangerRedBg
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${telemetry.percent}%",
                            color = LumeColors.TextPrimary,
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f W · %.1f °C", telemetry.watts, telemetry.tempC),
                            color = if (telemetry.isOverheating) LumeColors.DangerRed else LumeColors.TextSecondary,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                        HorizontalDivider(color = LumeColors.Divider, thickness = 1.dp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = telemetry.chargingLabel,
                                color = accentColor,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "TAP FOR GRAPH",
                                color = LumeColors.TextMuted,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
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

            WidgetType.WORLD_CLOCKS -> {
                WorldClocksWidget(
                    worldTimeCitiesCsv = worldTimeCitiesCsv,
                    use24Hour = use24Hour,
                    timeMillisProvider = timeMillisProvider,
                    accentColor = accentColor,
                    onOpenCityPicker = onOpenCityPicker,
                    onCycleCity = onCycleWorldCity,
                    showAsList = worldClocksAsList,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetType.TIMER_DIAL -> {
                TimerDialWidget(
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetType.SUN_MOON -> {
                SunMoonWidget(
                    weather = weather,
                    use24Hour = use24Hour,
                    timeMillisProvider = timeMillisProvider,
                    accentColor = accentColor,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetType.NIGHT_SOUND -> {
                SleepSoundsWidget(
                    accentColor = accentColor,
                    nightModeActive = nightModeActive,
                    modifier = Modifier.fillMaxSize()
                )
            }

            WidgetType.FOCUS_BREATH -> {
                BreathingFocusWidget(
                    accentColor = accentColor,
                    nightModeActive = nightModeActive,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Bedside-sized 44dp corner cycle button with haptic feedback and draw-phase idle fade
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(LumeTouch.CompactTarget)
                .graphicsLayer { alpha = chromeAlphaProvider() }
                .clip(CircleShape)
                .clickable {
                    if (canCycleNow()) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycle()
                    } else {
                        onWakeChrome()
                    }
                },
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = LumeTouch.CompactTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
        ) {
            Text(
                text = "NOW PLAYING",
                color = accentColor,
                fontSize = 11.5.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold
            )
            if (!nowPlaying.hasPermission) {
                LumeStatusBadge(
                    text = "ACCESS OFF",
                    fgColor = LumeColors.SetupAmber,
                    bgColor = LumeColors.SetupAmberBg
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val artShape = RoundedCornerShape(LumeRadius.Chip)
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(artShape)
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, artShape),
                contentAlignment = Alignment.Center
            ) {
                val art = nowPlaying.albumArt
                if (art != null && !art.isRecycled) {
                    Image(
                        bitmap = art.asImageBitmap(),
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

            Spacer(modifier = Modifier.width(LumeSpace.Md))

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
                Spacer(modifier = Modifier.height(LumeSpace.Sm))
                val frac = if (nowPlaying.durationMs > 0L) {
                    (livePosMs.toFloat() / nowPlaying.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(LumeRadius.Pill)),
                    color = accentColor,
                    trackColor = LumeColors.SwitchUncheckedTrack,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val prevInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .lumePressScale(prevInteraction, pressedScale = 0.89f)
                    .size(LumeTouch.CompactTarget)
                    .clip(CircleShape)
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                    .clickable(interactionSource = prevInteraction, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mediaBridge.previous()
                    },
                contentAlignment = Alignment.Center
            ) {
                SkipPreviousIcon(color = LumeColors.TextPrimary, modifier = Modifier.size(20.dp))
            }

            Spacer(modifier = Modifier.width(18.dp))

            val playInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .lumePressScale(playInteraction, pressedScale = 0.90f)
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable(interactionSource = playInteraction, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mediaBridge.playPause()
                    },
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = nowPlaying.isPlaying,
                    transitionSpec = {
                        (fadeIn(tween(140)) + scaleIn(initialScale = 0.72f, animationSpec = LumeMotion.microSpring())) togetherWith
                            (fadeOut(tween(100)) + scaleOut(targetScale = 0.72f, animationSpec = tween(100)))
                    },
                    label = "widgetPlayPauseMorph"
                ) { playing ->
                    if (playing) {
                        PauseIcon(color = onAccent, modifier = Modifier.size(20.dp))
                    } else {
                        PlayIcon(color = onAccent, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.width(18.dp))

            val nextInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .lumePressScale(nextInteraction, pressedScale = 0.89f)
                    .size(LumeTouch.CompactTarget)
                    .clip(CircleShape)
                    .background(LumeColors.ElevatedSurface)
                    .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                    .clickable(interactionSource = nextInteraction, indication = null) {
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
