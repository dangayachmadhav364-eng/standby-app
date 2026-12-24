package com.personal.standby.ui.faces

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

@Composable
fun FlipClockFace(
    accentColor: Color,
    secondEpoch: Long,
    use24Hour: Boolean = true,
    modifier: Modifier = Modifier
) {
    val formatted = remember(secondEpoch, use24Hour) {
        TimeFormatHelper.formatEpoch(secondEpoch * 1000L, use24Hour)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        if (isLandscape) {
            val gap = (maxWidth.value * 0.024f).coerceIn(10f, 20f).dp
            val mainW = min(maxWidth.value * 0.30f, maxHeight.value * 0.62f).coerceIn(96f, 220f).dp
            val mainH = min(maxHeight.value * 0.68f, mainW.value * 1.08f).coerceIn(104f, 232f).dp
            val secW = (mainW.value * 0.62f).coerceIn(66f, 136f).dp
            val secH = (mainH.value * 0.68f).coerceIn(74f, 152f).dp
            val mainFont = min(mainW.value * 0.54f, mainH.value * 0.56f).coerceIn(44f, 118f).sp
            val secFont = min(secW.value * 0.48f, secH.value * 0.44f).coerceIn(26f, 62f).sp

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                FlipTile(
                    value = formatted.hourTwoDigit,
                    width = mainW,
                    height = mainH,
                    fontSize = mainFont,
                    textColor = Color.White,
                    cornerBadge = formatted.amPm,
                    badgeColor = accentColor
                )
                FlipTile(
                    value = formatted.minute,
                    width = mainW,
                    height = mainH,
                    fontSize = mainFont,
                    textColor = Color.White
                )
                FlipTile(
                    value = formatted.second,
                    width = secW,
                    height = secH,
                    fontSize = secFont,
                    textColor = accentColor
                )
            }
        } else {
            val mainW = min(maxWidth.value * 0.58f, maxHeight.value * 0.28f).coerceIn(100f, 190f).dp
            val mainH = min(maxHeight.value * 0.27f, mainW.value * 1.06f).coerceIn(100f, 195f).dp
            val secW = (mainW.value * 0.72f).coerceIn(80f, 140f).dp
            val secH = (mainH.value * 0.52f).coerceIn(64f, 100f).dp
            val mainFont = min(mainW.value * 0.52f, mainH.value * 0.54f).coerceIn(42f, 96f).sp
            val secFont = min(secW.value * 0.38f, secH.value * 0.52f).coerceIn(26f, 48f).sp

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FlipTile(
                    value = formatted.hourTwoDigit,
                    width = mainW,
                    height = mainH,
                    fontSize = mainFont,
                    textColor = Color.White,
                    cornerBadge = formatted.amPm,
                    badgeColor = accentColor
                )
                FlipTile(
                    value = formatted.minute,
                    width = mainW,
                    height = mainH,
                    fontSize = mainFont,
                    textColor = Color.White
                )
                FlipTile(
                    value = formatted.second,
                    width = secW,
                    height = secH,
                    fontSize = secFont,
                    textColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun FlipTile(
    value: String,
    width: Dp,
    height: Dp,
    fontSize: TextUnit,
    textColor: Color,
    cornerBadge: String? = null,
    badgeColor: Color = Color.White
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF141418))
            .border(1.dp, Color(0xFF24242E), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically { -it / 2 } + fadeIn()) togetherWith
                    (slideOutVertically { it / 2 } + fadeOut())
            },
            label = "flipTile"
        ) { digit ->
            Text(
                text = digit,
                color = textColor,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
        // Classic split-flap center hinge line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(Color.Black)
                .align(Alignment.Center)
        )
        if (cornerBadge != null) {
            Text(
                text = cornerBadge,
                color = badgeColor,
                fontSize = (fontSize.value * 0.16f).coerceIn(11f, 16f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 8.dp)
            )
        }
    }
}
