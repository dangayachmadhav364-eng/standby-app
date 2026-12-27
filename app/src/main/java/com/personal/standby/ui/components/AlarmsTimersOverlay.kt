package com.personal.standby.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.alarm.AlarmJsonCodec
import com.personal.standby.alarm.AlarmScheduler
import com.personal.standby.alarm.StandByAlarm
import com.personal.standby.alarm.StandByTimer
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@Composable
fun AlarmsTimersOverlay(
    context: Context,
    prefs: StandByPreferences,
    settings: StandBySettings,
    accentColor: Color,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val scheduler = remember { AlarmScheduler(context) }

    val alarms = remember(settings.alarmsJson) { AlarmJsonCodec.decodeAlarms(settings.alarmsJson) }
    val timers = remember(settings.timersJson) { AlarmJsonCodec.decodeTimers(settings.timersJson) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Alarms, 1 = Timers
    var editingAlarm by remember { mutableStateOf<StandByAlarm?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
    }

    fun saveAlarms(updated: List<StandByAlarm>) {
        scope.launch { prefs.setAlarmsJson(AlarmJsonCodec.encodeAlarms(updated)) }
    }

    fun saveTimers(updated: List<StandByTimer>) {
        scope.launch { prefs.setTimersJson(AlarmJsonCodec.encodeTimers(updated)) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LumeColors.ScrimOverlay)
            .padding(LumeSpace.Xl),
        verticalArrangement = Arrangement.spacedBy(LumeSpace.Lg)
    ) {
        // Unified Header Row: Segmented Tabs + Done Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LumeSegmentedTabs(
                labels = listOf("Alarms (${alarms.size})", "Timers (${timers.size})"),
                selectedIndex = selectedTab,
                accentColor = accentColor,
                onSelect = { idx ->
                    selectedTab = idx
                    editingAlarm = null
                },
                modifier = Modifier.weight(1f)
            )
            LumeSecondaryPillButton(
                text = "Done",
                onClick = onClose,
                height = LumeTouch.CompactTarget
            )
        }

        if (editingAlarm != null) {
            AlarmEditor(
                initial = editingAlarm!!,
                accentColor = accentColor,
                onSave = { saved ->
                    val exists = alarms.any { it.id == saved.id }
                    val updated = if (exists) {
                        alarms.map { if (it.id == saved.id) saved else it }
                    } else {
                        alarms + saved
                    }
                    saveAlarms(updated)
                    scheduler.scheduleAlarm(saved)
                    editingAlarm = null
                },
                onCancel = { editingAlarm = null }
            )
        } else if (selectedTab == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BEDSIDE ALARMS",
                    color = LumeColors.TextSecondary,
                    fontSize = 11.5.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold
                )
                LumePrimaryPillButton(
                    text = "+ New Alarm",
                    accentColor = accentColor,
                    height = LumeTouch.CompactTarget,
                    onClick = {
                        val nextId = (alarms.maxOfOrNull { it.id } ?: 100) + 1
                        editingAlarm = StandByAlarm(id = nextId, hour = 7, minute = 0, label = "Wake Up", enabled = true)
                    }
                )
            }

            if (alarms.isEmpty()) {
                LumeEmptyStateCard(
                    title = "NO ALARMS SCHEDULED",
                    subtitle = "Tap + New Alarm to set a recurring or one-shot wake-up alarm",
                    accentColor = accentColor
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
                ) {
                    items(alarms, key = { it.id }) { alarm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(LumeRadius.Tile))
                                .background(LumeColors.CardSurface)
                                .border(
                                    1.dp,
                                    if (alarm.enabled) accentColor.copy(alpha = 0.35f) else LumeColors.CardBorder,
                                    RoundedCornerShape(LumeRadius.Tile)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    editingAlarm = alarm
                                }
                                .padding(LumeSpace.Lg),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute),
                                    color = if (alarm.enabled) LumeColors.TextPrimary else LumeColors.TextMuted,
                                    fontSize = 32.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${alarm.label} · ${formatRepeatDays(alarm.repeatDays)}",
                                    color = LumeColors.TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Md)
                            ) {
                                LumeDangerPillButton(
                                    text = "Delete",
                                    onClick = {
                                        scheduler.cancelAlarm(alarm.id)
                                        saveAlarms(alarms.filterNot { it.id == alarm.id })
                                    }
                                )
                                Switch(
                                    checked = alarm.enabled,
                                    onCheckedChange = { on ->
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val updatedAlarm = alarm.copy(enabled = on)
                                        saveAlarms(alarms.map { if (it.id == alarm.id) updatedAlarm else it })
                                        scheduler.scheduleAlarm(updatedAlarm)
                                    },
                                    colors = lumeSwitchColors(accentColor)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Multiple Timers Tab
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                listOf(1, 5, 10, 15, 30).forEach { mins ->
                    LumeSecondaryPillButton(
                        text = "+${mins}m",
                        textColor = accentColor,
                        borderColor = accentColor.copy(alpha = 0.45f),
                        height = LumeTouch.CompactTarget,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val nextId = (timers.maxOfOrNull { it.id } ?: 1) + 1
                            val totalMs = mins * 60_000L
                            val t = StandByTimer(
                                id = nextId,
                                label = "${mins}m Timer",
                                totalMillis = totalMs,
                                remainingMillis = totalMs,
                                isRunning = true,
                                endEpochMillis = System.currentTimeMillis() + totalMs
                            )
                            saveTimers(timers + t)
                            scheduler.scheduleTimer(t)
                        }
                    )
                }
            }

            if (timers.isEmpty()) {
                LumeEmptyStateCard(
                    title = "NO ACTIVE TIMERS",
                    subtitle = "Tap any quick preset above to start a countdown timer",
                    accentColor = accentColor
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
                ) {
                    items(timers, key = { it.id }) { timer ->
                        val remMs = if (timer.isRunning) {
                            (timer.endEpochMillis - nowMs).coerceAtLeast(0L)
                        } else {
                            timer.remainingMillis
                        }
                        val progress = if (timer.totalMillis > 0L) {
                            (remMs.toFloat() / timer.totalMillis.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(LumeRadius.Tile))
                                .background(LumeColors.CardSurface)
                                .border(
                                    1.dp,
                                    if (timer.isRunning) accentColor.copy(alpha = 0.4f) else LumeColors.CardBorder,
                                    RoundedCornerShape(LumeRadius.Tile)
                                )
                                .padding(LumeSpace.Lg),
                            verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(timer.label, color = LumeColors.TextSecondary, fontSize = 12.5.sp)
                                    Text(
                                        text = formatTimer(remMs),
                                        color = if (remMs == 0L) accentColor else LumeColors.TextPrimary,
                                        fontSize = 32.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
                                    LumePrimaryPillButton(
                                        text = if (timer.isRunning) "Pause" else "Start",
                                        accentColor = accentColor,
                                        height = LumeTouch.CompactTarget,
                                        onClick = {
                                            val updatedTimer = if (timer.isRunning) {
                                                scheduler.cancelTimer(timer.id)
                                                timer.copy(isRunning = false, remainingMillis = remMs, endEpochMillis = 0L)
                                            } else {
                                                val baseRem = if (remMs <= 0L) timer.totalMillis else remMs
                                                val next = timer.copy(
                                                    isRunning = true,
                                                    remainingMillis = baseRem,
                                                    endEpochMillis = System.currentTimeMillis() + baseRem
                                                )
                                                scheduler.scheduleTimer(next)
                                                next
                                            }
                                            saveTimers(timers.map { if (it.id == timer.id) updatedTimer else it })
                                        }
                                    )
                                    LumeDangerPillButton(
                                        text = "Delete",
                                        onClick = {
                                            scheduler.cancelTimer(timer.id)
                                            saveTimers(timers.filterNot { it.id == timer.id })
                                        }
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = accentColor,
                                trackColor = LumeColors.ElevatedSurface,
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(LumeRadius.Pill))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlarmEditor(
    initial: StandByAlarm,
    accentColor: Color,
    onSave: (StandByAlarm) -> Unit,
    onCancel: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val onAccent = LumeColors.onAccentColor(accentColor)
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var repeatDays by remember { mutableStateOf(initial.repeatDays) }

    val dayChoices = listOf(
        Calendar.SUNDAY to "S",
        Calendar.MONDAY to "M",
        Calendar.TUESDAY to "T",
        Calendar.WEDNESDAY to "W",
        Calendar.THURSDAY to "T",
        Calendar.FRIDAY to "F",
        Calendar.SATURDAY to "S"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LumeRadius.Card))
            .background(LumeColors.CardSurface)
            .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(LumeRadius.Card))
            .padding(LumeSpace.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(LumeSpace.Lg)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(LumeSpace.Xxl),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                LumeSecondaryPillButton(
                    text = "+1 Hr",
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.width(96.dp),
                    onClick = { hour = (hour + 1) % 24 }
                )
                Text(
                    text = String.format(Locale.US, "%02d", hour),
                    color = LumeColors.TextPrimary,
                    fontSize = 46.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                LumeSecondaryPillButton(
                    text = "-1 Hr",
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.width(96.dp),
                    onClick = { hour = (hour + 23) % 24 }
                )
            }
            Text(":", color = accentColor, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Sm)
            ) {
                LumeSecondaryPillButton(
                    text = "+5 Min",
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.width(96.dp),
                    onClick = { minute = (minute + 5) % 60 }
                )
                Text(
                    text = String.format(Locale.US, "%02d", minute),
                    color = LumeColors.TextPrimary,
                    fontSize = 46.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                LumeSecondaryPillButton(
                    text = "-1 Min",
                    height = LumeTouch.CompactTarget,
                    modifier = Modifier.width(96.dp),
                    onClick = { minute = (minute + 59) % 60 }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm)) {
            dayChoices.forEach { (dow, letter) ->
                val active = dow in repeatDays
                Box(
                    modifier = Modifier
                        .size(LumeTouch.CompactTarget)
                        .clip(CircleShape)
                        .background(if (active) accentColor else LumeColors.ElevatedSurface)
                        .border(
                            1.dp,
                            if (active) accentColor else LumeColors.CardBorder,
                            CircleShape
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            repeatDays = if (active) repeatDays - dow else repeatDays + dow
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = letter,
                        color = if (active) onAccent else LumeColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(LumeSpace.Md)) {
            LumeSecondaryPillButton(text = "Cancel", onClick = onCancel)
            LumePrimaryPillButton(
                text = "Save Alarm",
                accentColor = accentColor,
                onClick = {
                    onSave(initial.copy(hour = hour, minute = minute, repeatDays = repeatDays, enabled = true))
                }
            )
        }
    }
}

private fun formatRepeatDays(days: Set<Int>): String {
    if (days.isEmpty()) return "Once"
    if (days.size == 7) return "Every day"
    val map = mapOf(
        Calendar.SUNDAY to "Sun",
        Calendar.MONDAY to "Mon",
        Calendar.TUESDAY to "Tue",
        Calendar.WEDNESDAY to "Wed",
        Calendar.THURSDAY to "Thu",
        Calendar.FRIDAY to "Fri",
        Calendar.SATURDAY to "Sat"
    )
    return days.sorted().mapNotNull { map[it] }.joinToString(", ")
}

private fun formatTimer(ms: Long): String {
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
