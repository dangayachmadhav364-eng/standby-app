package com.personal.standby.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
            .background(Color(0xF5000000))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { selectedTab = 0; editingAlarm = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 0) accentColor else Color(0xFF1E1E1E)
                    )
                ) {
                    Text("Alarms (${alarms.size})", color = if (selectedTab == 0) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { selectedTab = 1; editingAlarm = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 1) accentColor else Color(0xFF1E1E1E)
                    )
                ) {
                    Text("Timers (${timers.size})", color = if (selectedTab == 1) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                }
            }
            OutlinedButton(onClick = onClose) {
                Text("Done", color = Color.White)
            }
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = {
                        val nextId = (alarms.maxOfOrNull { it.id } ?: 100) + 1
                        editingAlarm = StandByAlarm(id = nextId, hour = 7, minute = 0, label = "Wake Up", enabled = true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                ) {
                    Text("+ New Alarm", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(alarms, key = { it.id }) { alarm ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF141414), RoundedCornerShape(16.dp))
                            .clickable { editingAlarm = alarm }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", alarm.hour, alarm.minute),
                                color = Color.White,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${alarm.label} • ${formatRepeatDays(alarm.repeatDays)}",
                                color = Color(0xFFAAAAAA),
                                fontSize = 13.sp
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(onClick = {
                                scheduler.cancelAlarm(alarm.id)
                                saveAlarms(alarms.filterNot { it.id == alarm.id })
                            }) {
                                Text("Del", color = Color(0xFFFF6666))
                            }
                            Switch(
                                checked = alarm.enabled,
                                onCheckedChange = { on ->
                                    val updatedAlarm = alarm.copy(enabled = on)
                                    saveAlarms(alarms.map { if (it.id == alarm.id) updatedAlarm else it })
                                    scheduler.scheduleAlarm(updatedAlarm)
                                }
                            )
                        }
                    }
                }
            }
        } else {
            // Multiple Timers Tab
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(1, 5, 10, 15, 30).forEach { mins ->
                    Button(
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
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F1F1F))
                    ) {
                        Text("+${mins}m", color = accentColor, fontWeight = FontWeight.Bold)
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(timers, key = { it.id }) { timer ->
                    val remMs = if (timer.isRunning) {
                        (timer.endEpochMillis - nowMs).coerceAtLeast(0L)
                    } else {
                        timer.remainingMillis
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF141414), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(timer.label, color = Color(0xFFAAAAAA), fontSize = 13.sp)
                            Text(
                                text = formatTimer(remMs),
                                color = if (remMs == 0L) accentColor else Color.White,
                                fontSize = 32.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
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
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                            ) {
                                Text(if (timer.isRunning) "Pause" else "Start", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = {
                                scheduler.cancelTimer(timer.id)
                                saveTimers(timers.filterNot { it.id == timer.id })
                            }) {
                                Text("Del", color = Color(0xFFFF6666))
                            }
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
            .background(Color(0xFF141414), RoundedCornerShape(18.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedButton(onClick = { hour = (hour + 1) % 24 }) { Text("+Hr", color = Color.White) }
                Text(String.format(Locale.US, "%02d", hour), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { hour = (hour + 23) % 24 }) { Text("-Hr", color = Color.White) }
            }
            Text(":", color = accentColor, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedButton(onClick = { minute = (minute + 5) % 60 }) { Text("+5m", color = Color.White) }
                Text(String.format(Locale.US, "%02d", minute), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { minute = (minute + 59) % 60 }) { Text("-1m", color = Color.White) }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            dayChoices.forEach { (dow, letter) ->
                val active = dow in repeatDays
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) accentColor else Color(0xFF262626))
                        .clickable {
                            repeatDays = if (active) repeatDays - dow else repeatDays + dow
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(letter, color = if (active) Color.Black else Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedButton(onClick = onCancel) { Text("Cancel", color = Color.White) }
            Button(
                onClick = { onSave(initial.copy(hour = hour, minute = minute, repeatDays = repeatDays, enabled = true)) },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text("Save Alarm", color = Color.Black, fontWeight = FontWeight.Bold)
            }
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
