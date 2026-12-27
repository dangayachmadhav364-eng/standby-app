package com.personal.standby.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun StopwatchCard(
    accentColor: Color,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val running = StopwatchStateHolder.running
    val laps = StopwatchStateHolder.laps
    var displayMs by remember { mutableLongStateOf(StopwatchStateHolder.elapsedAt(System.currentTimeMillis())) }

    LaunchedEffect(running, StopwatchStateHolder.accumulatedMs) {
        displayMs = StopwatchStateHolder.elapsedAt(System.currentTimeMillis())
        while (StopwatchStateHolder.running) {
            delay(33L)
            displayMs = StopwatchStateHolder.elapsedAt(System.currentTimeMillis())
        }
    }

    val containerModifier = if (compact) {
        modifier.padding(LumeSpace.Xs)
    } else {
        modifier
            .clip(RoundedCornerShape(LumeRadius.Overlay))
            .background(LumeColors.CardSurface)
            .border(1.dp, LumeColors.ElevatedBorder, RoundedCornerShape(LumeRadius.Overlay))
            .padding(LumeSpace.Xxl)
    }

    Column(
        modifier = containerModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "STOPWATCH",
            color = accentColor,
            fontSize = 12.sp,
            letterSpacing = 1.6.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(if (compact) LumeSpace.Sm else LumeSpace.Md))
        Text(
            text = formatStopwatch(displayMs),
            color = if (running) accentColor else LumeColors.TextPrimary,
            fontSize = if (compact) 34.sp else 54.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(LumeSpace.Lg))
        Row(horizontalArrangement = Arrangement.spacedBy(LumeSpace.Md)) {
            LumePrimaryPillButton(
                text = if (running) "Pause" else "Start",
                accentColor = accentColor,
                height = if (compact) LumeTouch.CompactTarget else LumeTouch.PillHeight,
                onClick = {
                    StopwatchStateHolder.toggle()
                    displayMs = StopwatchStateHolder.elapsedAt(System.currentTimeMillis())
                }
            )
            LumeSecondaryPillButton(
                text = if (running) "Lap" else "Reset",
                textColor = if (running) accentColor else LumeColors.TextSecondary,
                borderColor = if (running) accentColor.copy(alpha = 0.6f) else LumeColors.ElevatedBorder,
                height = if (compact) LumeTouch.CompactTarget else LumeTouch.PillHeight,
                onClick = {
                    if (running) {
                        StopwatchStateHolder.recordLap()
                    } else {
                        StopwatchStateHolder.reset()
                        displayMs = 0L
                    }
                }
            )
        }

        if (!compact && laps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(LumeSpace.Lg))
            HorizontalDivider(color = LumeColors.Divider)
            Spacer(modifier = Modifier.height(LumeSpace.Sm))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(laps, key = { it.number }) { lap ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lap ${lap.number}",
                            color = LumeColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "+${formatStopwatch(lap.deltaMs)}",
                            color = accentColor,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatStopwatch(lap.totalMs),
                            color = LumeColors.TextPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.5.sp
                        )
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
