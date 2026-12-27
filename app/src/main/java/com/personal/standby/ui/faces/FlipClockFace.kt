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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.ui.theme.LumeColors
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
            val mainW = min(maxWidth.value * 0.30f, maxHeight.value * 0.62f).coerceIn(96f, 224f).dp
            val mainH = min(maxHeight.value * 0.68f, mainW.value * 1.08f).coerceIn(104f, 236f).dp
            val secW = (mainW.value * 0.62f).coerceIn(66f, 138f).dp
            val secH = (mainH.value * 0.68f).coerceIn(74f, 154f).dp
            val mainFont = min(mainW.value * 0.54f, mainH.value * 0.56f).coerceIn(44f, 120f).sp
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
                    textColor = LumeColors.TextPrimary,
                    cornerBadge = formatted.amPm,
                    badgeColor = accentColor
                )
                FlipTile(
                    value = formatted.minute,
                    width = mainW,
                    height = mainH,
                    fontSize = mainFont,
                    textColor = LumeColors.TextPrimary
                )
                FlipTile(
                    value = formatted.second,
                    width = secW,
                    height = secH,
                    fontSize = secFont,
                    textColor = accentColor,
                    bottomCaption = "SEC"
                )
            }
        } else {
            val mainW = min(maxWidth.value * 0.58f, maxHeight.value * 0.28f).coerceIn(100f, 194f).dp
            val mainH = min(maxHeight.value * 0.27f, mainW.value * 1.06f).coerceIn(100f, 198f).dp
            val secW = (mainW.value * 0.72f).coerceIn(80f, 142f).dp
            val secH = (mainH.value * 0.52f).coerceIn(64f, 102f).dp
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
                    textColor = LumeColors.TextPrimary,
                    cornerBadge = formatted.amPm,
                    badgeColor = accentColor
                )
                FlipTile(
                    value = formatted.minute,
                    width = mainW,
                    height = mainH,
                    fontSize = mainFont,
                    textColor = LumeColors.TextPrimary
                )
                FlipTile(
                    value = formatted.second,
                    width = secW,
                    height = secH,
                    fontSize = secFont,
                    textColor = accentColor,
                    bottomCaption = "SEC"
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
    badgeColor: Color = LumeColors.TextPrimary,
    bottomCaption: String? = null
) {
    val tileShape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(tileShape)
            .background(Color(0xFF0E0F14))
            .border(1.2.dp, Color(0xFF2B2E3A), tileShape),
        contentAlignment = Alignment.Center
    ) {
        // Upper & lower split-flap card stock tonal separation
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1D1F29), Color(0xFF15171F))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF12131A), Color(0xFF0D0E13))
                        )
                    )
            )
        }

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
                letterSpacing = (-1).sp,
                style = TextStyle(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false
            )
        }

        // Split-flap center hinge shadow, black gap, and subtle bottom lip highlight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.04f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.Black)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.07f))
            )
        }

        // Mechanical side hinge pins
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(5.dp)
                .height(16.dp)
                .background(Color(0xFF2B2E3A), RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
        )
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(5.dp)
                .height(16.dp)
                .background(Color(0xFF2B2E3A), RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
        )

        if (cornerBadge != null) {
            Text(
                text = cornerBadge,
                color = LumeColors.onAccentColor(badgeColor),
                fontSize = (fontSize.value * 0.14f).coerceIn(10f, 14f).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 9.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(badgeColor)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        if (bottomCaption != null) {
            Text(
                text = bottomCaption,
                color = LumeColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            )
        }

        // Subtle inner rim vignette for crisp hardware feel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(Color.White.copy(alpha = 0.08f))
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(1.dp)
                .align(Alignment.CenterStart)
                .background(Color.White.copy(alpha = 0.03f))
        )
    }
}
