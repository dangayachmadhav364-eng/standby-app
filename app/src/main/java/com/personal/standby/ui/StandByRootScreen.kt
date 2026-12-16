package com.personal.standby.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.alarm.AlarmReceiver
import com.personal.standby.alarm.AlarmScheduler
import com.personal.standby.alarm.AlarmStateBus
import com.personal.standby.data.BatteryTelemetry
import com.personal.standby.data.BixbyLauncher
import com.personal.standby.data.CalendarRepository
import com.personal.standby.data.NextCalendarEvent
import com.personal.standby.data.WeatherRepository
import com.personal.standby.data.WeatherSnapshot
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NowPlayingState
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.components.AlarmsTimersOverlay
import com.personal.standby.ui.components.ChargingPanelOverlay
import com.personal.standby.ui.components.StopwatchCard
import com.personal.standby.ui.faces.StandByClockFaceHost
import com.personal.standby.ui.faces.rememberFrameTimeState
import com.personal.standby.ui.pages.MediaPage
import com.personal.standby.ui.pages.PhotosPage
import com.personal.standby.ui.pages.WidgetsPage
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
    onExit: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val accentColor = if (nightModeActive) Color(0xFFB71C1C) else Color(settings.accentColorArgb)

    // Single VSync frame ticker — passed as a lambda so analog faces read it ONLY in Canvas draw phase
    val frameTimeState = rememberFrameTimeState()
    val minuteEpoch by remember { derivedStateOf { frameTimeState.value / 60_000L } }
    val secondEpoch by remember { derivedStateOf { frameTimeState.value / 1000L } }

    var weather by remember { mutableStateOf<WeatherSnapshot?>(null) }
    var nextEvent by remember { mutableStateOf<NextCalendarEvent?>(null) }
    var bixbyStatus by remember { mutableStateOf<String?>(null) }
    var activeOverlay by remember { mutableStateOf(ActiveOverlay.NONE) }

    val ringingAlert by AlarmStateBus.ringing.collectAsState()

    val nextAlarmLabel = remember(minuteEpoch, settings.alarmsJson) {
        val ms = AlarmScheduler(context).getNextSystemAlarmMillis()
        ms?.let { SimpleDateFormat("EEE HH:mm", Locale.getDefault()).format(Date(it)) }
    }

    // Periodic Weather (30 min) & Calendar (5 min) refresh
    LaunchedEffect(Unit) {
        while (true) {
            weather = weatherRepo.getWeather(forceRefresh = false)
            delay(30 * 60 * 1000L)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            nextEvent = calendarRepo.getNextEvent()
            delay(5 * 60 * 1000L)
        }
    }

    // Burn-in protection: shift pixels every 60 seconds
    var shiftIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            shiftIndex = (shiftIndex + 1) % 8
        }
    }
    val shiftOffsets = remember {
        listOf(
            IntOffset(0, 0), IntOffset(6, 4), IntOffset(8, -4), IntOffset(0, -8),
            IntOffset(-6, -4), IntOffset(-8, 4), IntOffset(-4, 8), IntOffset(4, 6)
        )
    }

    val horizontalPagerState = rememberPagerState(initialPage = 0, pageCount = { 4 })
    val allFaces = remember { ClockFaceId.entries }
    val verticalFacePagerState = rememberPagerState(
        initialPage = allFaces.indexOf(settings.selectedFace).coerceAtLeast(0),
        pageCount = { allFaces.size }
    )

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
            // Stage 1 fix: double-tap anywhere on background to exit StandBy
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { onExit() },
                    onLongPress = {
                        if (horizontalPagerState.currentPage == 0) {
                            activeOverlay = ActiveOverlay.FACE_PICKER
                        }
                    }
                )
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { shiftOffsets[shiftIndex] }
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
                                timeMillisProvider = { frameTimeState.value },
                                minuteEpoch = minuteEpoch,
                                secondEpoch = secondEpoch,
                                isOverheating = telemetry.isOverheating,
                                nextAlarmLabel = nextAlarmLabel,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    1 -> {
                        WidgetsPage(
                            leftWidget = settings.leftWidget,
                            rightWidget = settings.rightWidget,
                            accentColor = accentColor,
                            timeMillisProvider = { frameTimeState.value },
                            minuteEpoch = minuteEpoch,
                            weather = weather,
                            nextEvent = nextEvent,
                            nextAlarmLabel = nextAlarmLabel,
                            telemetry = telemetry,
                            onCycleLeft = {
                                val next = WidgetType.entries[(settings.leftWidget.ordinal + 1) % WidgetType.entries.size]
                                scope.launch { prefs.setLeftWidget(next) }
                            },
                            onCycleRight = {
                                val next = WidgetType.entries[(settings.rightWidget.ordinal + 1) % WidgetType.entries.size]
                                scope.launch { prefs.setRightWidget(next) }
                            },
                            onOpenChargingPanel = { activeOverlay = ActiveOverlay.CHARGING }
                        )
                    }

                    2 -> {
                        MediaPage(
                            nowPlaying = nowPlaying,
                            mediaBridge = mediaBridge,
                            accentColor = accentColor
                        )
                    }

                    3 -> {
                        PhotosPage(
                            context = context,
                            folderTreeUri = settings.photoTreeUri,
                            accentColor = accentColor,
                            minuteEpoch = minuteEpoch,
                            isOverheating = telemetry.isOverheating
                        )
                    }
                }
            }
        }

        // Subtle ambient bottom action bar (Alarms, Stopwatch, Charging, Bixby)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0x99121212))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillAction("Alarms", accentColor) { activeOverlay = ActiveOverlay.ALARMS }
            PillAction("Stopwatch", Color(0xFFCCCCCC)) { activeOverlay = ActiveOverlay.STOPWATCH }
            PillAction(
                String.format(Locale.US, "%.0fW • %d%%", telemetry.watts, telemetry.percent),
                if (telemetry.isOverheating) Color(0xFFFF4D4D) else Color(0xFFCCCCCC)
            ) { activeOverlay = ActiveOverlay.CHARGING }
            PillAction("Bixby", Color(0xFF64B5F6)) {
                bixbyStatus = BixbyLauncher.launch(context)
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
                color = Color.White,
                fontSize = 13.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC1E1E1E))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        // Overlays inside DreamService
        when (activeOverlay) {
            ActiveOverlay.FACE_PICKER -> {
                FaceAndColorPickerOverlay(
                    selectedFace = settings.selectedFace,
                    selectedAccent = settings.accentColorArgb,
                    onPickFace = { face ->
                        scope.launch {
                            prefs.setSelectedFace(face)
                            verticalFacePagerState.scrollToPage(allFaces.indexOf(face))
                        }
                    },
                    onPickAccent = { argb -> scope.launch { prefs.setAccentColor(argb) } },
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
                        .background(Color(0xEE000000))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        StopwatchCard(accentColor = accentColor, compact = false, modifier = Modifier.fillMaxWidth(0.85f))
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(onClick = { activeOverlay = ActiveOverlay.NONE }) {
                            Text("Close", color = Color.White)
                        }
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

        // In-Dream Ringing Alarm/Timer Banner (Stop / Snooze with zero full-screen Activity)
        ringingAlert?.let { alert ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xE8000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = if (alert.isTimer) "TIMER FINISHED" else "ALARM",
                        color = accentColor,
                        fontSize = 18.sp,
                        letterSpacing = 3.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(alert.label, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        if (!alert.isTimer) {
                            OutlinedButton(
                                onClick = {
                                    context.sendBroadcast(
                                        Intent(context, AlarmReceiver::class.java).apply {
                                            action = AlarmReceiver.ACTION_SNOOZE
                                            putExtra(AlarmReceiver.EXTRA_ID, alert.id)
                                            putExtra(AlarmReceiver.EXTRA_LABEL, alert.label)
                                            putExtra(AlarmReceiver.EXTRA_SNOOZE_MIN, alert.snoozeMinutes)
                                        }
                                    )
                                },
                                modifier = Modifier.height(64.dp)
                            ) {
                                Text("SNOOZE (${alert.snoozeMinutes}m)", color = Color.White, fontSize = 18.sp)
                            }
                        }
                        Button(
                            onClick = {
                                context.sendBroadcast(
                                    Intent(context, AlarmReceiver::class.java).apply {
                                        action = AlarmReceiver.ACTION_STOP
                                        putExtra(AlarmReceiver.EXTRA_ID, alert.id)
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            modifier = Modifier.height(64.dp)
                        ) {
                            Text("STOP", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Bold)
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
private fun PillAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 4.dp)
    )
}

@Composable
private fun FaceAndColorPickerOverlay(
    selectedFace: ClockFaceId,
    selectedAccent: Long,
    onPickFace: (ClockFaceId) -> Unit,
    onPickAccent: (Long) -> Unit,
    onClose: () -> Unit
) {
    val swatches = listOf(
        0xFFFF6B35L, 0xFFE63946L, 0xFF3A86FFL,
        0xFF2EC4B6L, 0xFFFFBE0BL, 0xFFB388FFL, 0xFFFFFFFFL
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE000000))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF141414), RoundedCornerShape(22.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Customize Clock Face", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = onClose) { Text("Done", color = Color.White) }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ClockFaceId.entries) { face ->
                    val active = face == selectedFace
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) Color(selectedAccent) else Color(0xFF242424))
                            .clickable { onPickFace(face) }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = face.displayName,
                            color = if (active) Color.Black else Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                swatches.forEach { argb ->
                    val active = argb == selectedAccent
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (active) 3.dp else 1.dp, if (active) Color.White else Color(0xFF444444), CircleShape)
                            .clickable { onPickAccent(argb) }
                    )
                }
            }
        }
    }
}
