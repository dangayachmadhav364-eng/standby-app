package com.personal.standby.ui.faces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LargeDigitalFace(
    accentColor: Color,
    secondEpoch: Long,
    nextAlarmLabel: String?,
    modifier: Modifier = Modifier
) {
    val date = remember(secondEpoch) { Date(secondEpoch * 1000L) }
    val hourStr = remember(secondEpoch) { SimpleDateFormat("HH", Locale.getDefault()).format(date) }
    val minStr = remember(secondEpoch) { SimpleDateFormat("mm", Locale.getDefault()).format(date) }
    val dateStr = remember(secondEpoch / 60L) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(date).uppercase(Locale.getDefault())
    }
    val colonVisible = (secondEpoch % 2L) == 0L

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val digitSize = if (isLandscape) 156.sp else 112.sp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dateStr,
                color = accentColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(hourStr, color = Color.White, fontSize = digitSize, fontWeight = FontWeight.Bold)
                Text(
                    text = ":",
                    color = if (colonVisible) accentColor else Color(0xFF333333),
                    fontSize = digitSize,
                    fontWeight = FontWeight.Bold
                )
                Text(minStr, color = Color.White, fontSize = digitSize, fontWeight = FontWeight.Bold)
            }
            if (!nextAlarmLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Next Alarm: $nextAlarmLabel",
                    color = Color(0xFFAAAAAA),
                    fontSize = 16.sp
                )
            }
        }
    }
}
