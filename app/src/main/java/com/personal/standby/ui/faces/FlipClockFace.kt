package com.personal.standby.ui.faces

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FlipClockFace(
    accentColor: Color,
    secondEpoch: Long,
    modifier: Modifier = Modifier
) {
    val date = remember(secondEpoch) { Date(secondEpoch * 1000L) }
    val hh = remember(secondEpoch) { SimpleDateFormat("HH", Locale.getDefault()).format(date) }
    val mm = remember(secondEpoch) { SimpleDateFormat("mm", Locale.getDefault()).format(date) }
    val ss = remember(secondEpoch) { SimpleDateFormat("ss", Locale.getDefault()).format(date) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val cardW = if (isLandscape) 180.dp else 140.dp
        val cardH = if (isLandscape) 190.dp else 155.dp
        val textSize = if (isLandscape) 104.sp else 80.sp

        if (isLandscape) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                FlipTile(hh, cardW, cardH, textSize, Color.White)
                FlipTile(mm, cardW, cardH, textSize, Color.White)
                FlipTile(ss, 110.dp, 130.dp, 54.sp, accentColor)
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FlipTile(hh, cardW, cardH, textSize, Color.White)
                FlipTile(mm, cardW, cardH, textSize, Color.White)
                FlipTile(ss, 110.dp, 84.dp, 42.sp, accentColor)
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
    textColor: Color
) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF141414)),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically { -it / 2 } + fadeIn()) togetherWith
                    (slideOutVertically { it / 2 } + fadeOut())
            },
            label = "flip_tile"
        ) { digit ->
            Text(
                text = digit,
                color = textColor,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold
            )
        }
        // Center split-flap hinge line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.Black)
        )
    }
}
