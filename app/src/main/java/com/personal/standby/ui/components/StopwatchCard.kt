package com.personal.standby.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun StopwatchCard(
    accentColor: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    var running by remember { mutableStateOf(false) }
    var accumulatedMs by remember { mutableLongStateOf(0L) }
    var startedAtMs by remember { mutableLongStateOf(0L) }
    var displayMs by remember { mutableLongStateOf(0L) }
    val laps = remember { mutableStateListOf<Long>() }

    LaunchedEffect(running, startedAtMs, accumulatedMs) {
        if (!running) {
            displayMs = accumulatedMs
        } else {
            while (running) {
                displayMs = accumulatedMs + (System.currentTimeMillis() - startedAtMs)
                delay(33L)
            }
        }
    }

    Column(
        modifier = modifier
            .background(Color(0xFF0E0E0E), RoundedCornerShape(20.dp))
            .padding(if (compact) 16.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("STOPWATCH", color = accentColor, fontSize = 13.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = formatStopwatch(displayMs),
            color = Color.White,
            fontSize = if (compact) 36.sp else 56.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    if (running) {
                        accumulatedMs += (now - startedAtMs)
                        running = false
                    } else {
                        startedAtMs = now
                        running = true
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor)
            ) {
                Text(if (running) "Pause" else "Start", color = Color.Black, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    if (running) {
                        laps.add(0, displayMs)
                    } else {
                        accumulatedMs = 0L
                        displayMs = 0L
                        laps.clear()
                    }
                }
            ) {
                Text(if (running) "Lap" else "Reset", color = Color.White)
            }
        }

        if (!compact && laps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(laps) { idx, lapMs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Lap ${laps.size - idx}", color = Color(0xFF999999), fontSize = 14.sp)
                        Text(formatStopwatch(lapMs), color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

private fun formatStopwatch(ms: Long): String {
    val mins = (ms / 60_000L)
    val secs = (ms / 1000L) % 60L
    val centis = (ms % 1000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis)
}
