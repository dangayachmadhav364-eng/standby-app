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
import androidx.compose.foundation.layout.width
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
import java.util.Calendar
import java.util.Date
import kotlin.math.min

@Composable
fun SolarDigitalFace(
    accentColor: Color,
    secondEpoch: Long,
    use24Hour: Boolean = true,
    isOverheating: Boolean,
    modifier: Modifier = Modifier
) {
    val formatted = remember(secondEpoch, use24Hour) {
        TimeFormatHelper.formatEpoch(secondEpoch * 1000L, use24Hour)
    }
    val hourOfDay = remember(secondEpoch / 60L) {
        Calendar.getInstance().apply { time = Date(secondEpoch * 1000L) }.get(Calendar.HOUR_OF_DAY)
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
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val timeSp = min(maxWidth.value * 0.23f, maxHeight.value * 0.42f).coerceIn(50f, 152f)
        val secSp = (timeSp * 0.20f).coerceIn(18f, 30f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = if (isOverheating) "SOLAR · THERMAL SAFE" else phaseLabel,
                color = accentColor,
                fontSize = (timeSp * 0.11f).coerceIn(12f, 16f).sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 3.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${formatted.hourCompact}:${formatted.minute}",
                color = Color.White,
                fontSize = timeSp.sp,
                fontWeight = FontWeight.ExtraLight,
                maxLines = 1,
                softWrap = false
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatted.second,
                    color = accentColor.copy(alpha = 0.85f),
                    fontSize = secSp.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                if (formatted.amPm != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = formatted.amPm,
                        color = Color(0xFFC8C8D4),
                        fontSize = (secSp * 0.78f).coerceIn(14f, 22f).sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
