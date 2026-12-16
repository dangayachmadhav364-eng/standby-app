package com.personal.standby.ui.faces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun SolarDigitalFace(
    accentColor: Color,
    secondEpoch: Long,
    isOverheating: Boolean,
    modifier: Modifier = Modifier
) {
    val date = remember(secondEpoch) { Date(secondEpoch * 1000L) }
    val timeStr = remember(secondEpoch) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(date) }
    val secStr = remember(secondEpoch) { SimpleDateFormat("ss", Locale.getDefault()).format(date) }
    val hourOfDay = remember(secondEpoch / 60L) {
        Calendar.getInstance().apply { time = date }.get(Calendar.HOUR_OF_DAY)
    }

    val (topColor, bottomColor, phaseLabel) = when (hourOfDay) {
        in 5..8 -> Triple(Color(0xFF3B1F0B), Color(0xFF0A0604), "DAWN")
        in 9..16 -> Triple(Color(0xFF0A2438), Color(0xFF030A12), "DAYLIGHT")
        in 17..20 -> Triple(Color(0xFF3D1426), Color(0xFF0A0408), "DUSK")
        else -> Triple(Color(0xFF0E1028), Color(0xFF000000), "NIGHT")
    }

    val bgModifier = if (isOverheating) {
        Modifier.background(Color.Black)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(topColor, bottomColor, Color.Black)))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(bgModifier)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (isOverheating) "SOLAR • THERMAL SAFE" else phaseLabel,
                color = accentColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = timeStr,
                color = Color.White,
                fontSize = if (isLandscape) 144.sp else 104.sp,
                fontWeight = FontWeight.ExtraLight
            )
            Text(
                text = secStr,
                color = accentColor.copy(alpha = 0.85f),
                fontSize = 28.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
