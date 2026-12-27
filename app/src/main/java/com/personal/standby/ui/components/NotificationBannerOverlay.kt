package com.personal.standby.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.media.GlanceableNotification
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import kotlinx.coroutines.delay

/**
 * Full-screen glanceable notification takeover matching iPhone StandBy.
 * Supports "Preview on Tap Only" privacy mode so message text stays hidden until explicitly tapped.
 * Auto-dismisses calmly after 5.5 seconds (or 8 seconds once revealed).
 */
@Composable
fun NotificationBannerOverlay(
    alert: GlanceableNotification?,
    accentColor: Color,
    tapToReveal: Boolean,
    nightModeActive: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locale = LocalLocale.current.platformLocale
    var lastAlert by remember { mutableStateOf(alert) }
    var revealed by remember(alert?.key) { mutableStateOf(!tapToReveal) }

    androidx.compose.runtime.SideEffect {
        if (alert != null && lastAlert?.key != alert.key) {
            lastAlert = alert
        }
    }

    LaunchedEffect(alert?.key, revealed) {
        if (alert == null) return@LaunchedEffect
        delay(if (revealed) 8_000L else 5_500L)
        onDismiss()
    }

    val shown = alert ?: lastAlert
    AnimatedVisibility(
        visible = alert != null && shown != null,
        enter = fadeIn(LumeMotion.sheetFadeIn()) +
            scaleIn(initialScale = 0.90f, animationSpec = LumeMotion.sheetSpring()),
        exit = fadeOut(LumeMotion.sheetFadeOut()) +
            scaleOut(targetScale = 0.94f, animationSpec = LumeMotion.sheetFadeOut()),
        modifier = modifier
    ) {
        val current = shown ?: return@AnimatedVisibility
        val haptic = LocalHapticFeedback.current
        val cardInteraction = remember(current.key) { MutableInteractionSource() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (nightModeActive) Color(0xF2000000) else Color(0xE8000000))
                .clickable(interactionSource = cardInteraction, indication = null) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (!revealed) {
                        revealed = true
                    } else {
                        onDismiss()
                    }
                }
                .padding(all = LumeSpace.Xxl),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(LumeColors.ElevatedSurface)
                        .border(1.5.dp, accentColor.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = current.icon
                    if (bmp != null && !bmp.isRecycled) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = current.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = current.appName.take(1).uppercase(locale),
                            color = accentColor,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text(
                    text = current.appName.uppercase(locale),
                    color = accentColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (revealed) {
                    if (current.title.isNotBlank()) {
                        Text(
                            text = current.title,
                            color = LumeColors.TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (current.text.isNotBlank()) {
                        Text(
                            text = current.text,
                            color = LumeColors.TextSecondary,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text(
                        text = "Tap to preview",
                        color = LumeColors.TextSecondary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(LumeRadius.Pill))
                            .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(LumeRadius.Pill))
                            .padding(horizontal = LumeSpace.Xl, vertical = LumeSpace.Sm)
                    )
                }

                Spacer(modifier = Modifier.height(LumeSpace.Sm))
                LumeSecondaryPillButton(
                    text = "Dismiss",
                    height = 42.dp,
                    onClick = onDismiss
                )
            }
        }
    }
}
