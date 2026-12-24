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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

@Composable
fun LargeDigitalFace(
    accentColor: Color,
    secondEpoch: Long,
    use24Hour: Boolean = true,
    nextAlarmLabel: String?,
    modifier: Modifier = Modifier
) {
    val formatted = remember(secondEpoch, use24Hour) {
        TimeFormatHelper.formatEpoch(secondEpoch * 1000L, use24Hour)
    }
    val dateStr = remember(secondEpoch / 60L) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault())
            .format(Date(secondEpoch * 1000L))
            .uppercase(Locale.getDefault())
    }
    val colonVisible = (secondEpoch % 2L) == 0L

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val widthFactor = if (formatted.amPm != null) 0.21f else 0.24f
        val digitSp = min(maxWidth.value * widthFactor, maxHeight.value * 0.44f).coerceIn(52f, 168f)
        val dateSp = (digitSp * 0.14f).coerceIn(14f, 22f)
        val amPmSp = (digitSp * 0.20f).coerceIn(18f, 34f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dateStr,
                color = accentColor,
                fontSize = dateSp.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatted.hourCompact,
                    color = Color.White,
                    fontSize = digitSp.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = ":",
                    color = if (colonVisible) accentColor else Color(0xFF333333),
                    fontSize = digitSp.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = formatted.minute,
                    color = Color.White,
                    fontSize = digitSp.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
                if (formatted.amPm != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatted.amPm,
                        color = accentColor,
                        fontSize = amPmSp.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = (digitSp * 0.14f).dp)
                    )
                }
            }
            if (!nextAlarmLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Next Alarm · $nextAlarmLabel",
                    color = Color(0xFFAAAAAA),
                    fontSize = (digitSp * 0.11f).coerceIn(13f, 17f).sp,
                    maxLines = 1
                )
            }
        }
    }
}
