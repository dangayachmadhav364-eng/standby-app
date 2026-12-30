package com.personal.standby.ui.faces

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.min

@Composable
fun LargeDigitalFace(
    accentColor: Color,
    secondEpoch: Long,
    use24Hour: Boolean = true,
    nextAlarmLabel: String?,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val locale = LocalLocale.current.platformLocale
    val formatted = remember(secondEpoch, use24Hour) {
        TimeFormatHelper.formatEpoch(secondEpoch * 1000L, use24Hour)
    }
    val dateFormat = remember(locale) { SimpleDateFormat("EEE, d MMM", locale) }
    val dateStr = remember(secondEpoch / 60L, locale) {
        dateFormat.format(Date(secondEpoch * 1000L)).uppercase(locale)
    }
    val colonVisible = (secondEpoch % 2L) == 0L
    val colonColor by animateColorAsState(
        targetValue = if (colonVisible) accentColor else accentColor.copy(alpha = 0.22f),
        animationSpec = tween(durationMillis = 280),
        label = "digitalColon"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (compact) Color.Transparent else Color.Black)
            .padding(
                horizontal = if (compact) 4.dp else 24.dp,
                vertical = if (compact) 4.dp else 20.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        val widthFactor = when {
            compact && formatted.amPm != null -> 0.19f
            compact -> 0.22f
            formatted.amPm != null -> 0.21f
            else -> 0.24f
        }
        val digitSp = if (compact) {
            min(maxWidth.value * widthFactor, maxHeight.value * 0.42f).coerceIn(28f, 88f)
        } else {
            min(maxWidth.value * widthFactor, maxHeight.value * 0.44f).coerceIn(52f, 172f)
        }
        val dateSp = if (compact) {
            (digitSp * 0.14f).coerceIn(10f, 14f)
        } else {
            (digitSp * 0.12f).coerceIn(13f, 20f)
        }
        val amPmSp = if (compact) {
            (digitSp * 0.17f).coerceIn(10f, 15f)
        } else {
            (digitSp * 0.16f).coerceIn(14f, 24f)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(if (compact) 12.dp else 18.dp)
                        .height(1.5.dp)
                        .background(accentColor.copy(alpha = 0.6f))
                )
                Text(
                    text = dateStr,
                    color = accentColor,
                    fontSize = dateSp.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (compact) 1.6.sp else 2.6.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Box(
                    modifier = Modifier
                        .width(if (compact) 12.dp else 18.dp)
                        .height(1.5.dp)
                        .background(accentColor.copy(alpha = 0.6f))
                )
            }

            Spacer(modifier = Modifier.height(if (compact) 4.dp else 6.dp))

            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = formatted.hourCompact,
                    color = LumeColors.TextPrimary,
                    fontSize = digitSp.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (compact) (-1).sp else (-2).sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ":",
                    color = colonColor,
                    fontSize = (digitSp * 0.88f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(
                        start = (digitSp * 0.03f).dp,
                        end = (digitSp * 0.03f).dp,
                        bottom = (digitSp * 0.06f).dp
                    )
                )
                Text(
                    text = formatted.minute,
                    color = LumeColors.TextPrimary,
                    fontSize = digitSp.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (compact) (-1).sp else (-2).sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (formatted.amPm != null) {
                    Spacer(modifier = Modifier.width(if (compact) 6.dp else 10.dp))
                    Text(
                        text = formatted.amPm,
                        color = LumeColors.onAccentColor(accentColor),
                        fontSize = amPmSp.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = if (compact) 0.6.sp else 1.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(bottom = (digitSp * 0.16f).dp)
                            .clip(RoundedCornerShape(if (compact) 6.dp else 8.dp))
                            .background(accentColor)
                            .padding(
                                horizontal = if (compact) 6.dp else 8.dp,
                                vertical = if (compact) 2.dp else 3.dp
                            )
                    )
                }
            }

            if (!nextAlarmLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(if (compact) 6.dp else 10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(LumeRadius.Pill))
                        .background(if (compact) Color.Transparent else LumeColors.CardSurface)
                        .border(
                            width = 1.dp,
                            color = if (compact) accentColor.copy(alpha = 0.35f) else LumeColors.CardBorder,
                            shape = RoundedCornerShape(LumeRadius.Pill)
                        )
                        .padding(
                            horizontal = if (compact) 10.dp else 14.dp,
                            vertical = if (compact) 4.dp else 6.dp
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 5.dp else 6.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = "ALARM · $nextAlarmLabel",
                        color = LumeColors.TextSecondary,
                        fontSize = if (compact) {
                            (digitSp * 0.12f).coerceIn(9.5f, 12f).sp
                        } else {
                            (digitSp * 0.095f).coerceIn(11.5f, 14f).sp
                        },
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = if (compact) 0.7.sp else 1.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
