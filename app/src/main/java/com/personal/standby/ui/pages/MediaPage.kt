package com.personal.standby.ui.pages

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NowPlayingState
import com.personal.standby.media.SleepTimerManager
import com.personal.standby.ui.components.MusicPlaceholderIcon
import com.personal.standby.ui.components.PauseIcon
import com.personal.standby.ui.components.PlayIcon
import com.personal.standby.ui.components.SkipNextIcon
import com.personal.standby.ui.components.SkipPreviousIcon
import com.personal.standby.ui.theme.LumeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun MediaPage(
    nowPlaying: NowPlayingState,
    mediaBridge: MediaControllerBridge,
    accentColor: Color,
    nightModeActive: Boolean = false,
    ambientGlowEnabled: Boolean = true,
    isOverheating: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val onAccent = LumeColors.onAccentColor(accentColor)
    var livePosMs by remember { mutableLongStateOf(nowPlaying.positionMs) }
    var sleepRemainingMs by remember { mutableLongStateOf(SleepTimerManager.remainingMillis()) }
    LaunchedEffect(SleepTimerManager.endEpochMs) {
        sleepRemainingMs = SleepTimerManager.remainingMillis()
        while (SleepTimerManager.endEpochMs > 0L) {
            val rem = SleepTimerManager.remainingMillis()
            sleepRemainingMs = rem
            if (rem <= 0L) break
            delay(1_000L)
        }
    }
    var extractedGlow by remember { mutableLongStateOf(0xFF000000L) }
    LaunchedEffect(nowPlaying.albumArt, ambientGlowEnabled, nightModeActive, isOverheating) {
        extractedGlow = if (!ambientGlowEnabled || nightModeActive || isOverheating || nowPlaying.albumArt == null) {
            0xFF000000L
        } else {
            withContext(Dispatchers.Default) {
                AlbumGlowExtractor.extractFromBitmap(nowPlaying.albumArt)
            }
        }
    }
    val glowColor by animateColorAsState(
        targetValue = Color(extractedGlow),
        animationSpec = tween(durationMillis = 600),
        label = "albumGlow"
    )

    LaunchedEffect(nowPlaying) {
        if (!nowPlaying.isPlaying) {
            livePosMs = nowPlaying.positionMs
        } else {
            while (true) {
                val delta = (SystemClock.elapsedRealtime() - nowPlaying.lastPositionUpdateElapsedMs)
                    .coerceAtLeast(0L)
                livePosMs = (nowPlaying.positionMs + (delta * nowPlaying.playbackSpeed).toLong())
                    .coerceIn(0L, nowPlaying.durationMs.coerceAtLeast(1L))
                delay(500L)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(glowColor, Color.Black)
                )
            )
            .padding(start = 28.dp, top = 20.dp, end = 28.dp, bottom = 56.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!nowPlaying.hasPermission) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Notification Access Required", color = accentColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Open Lume Settings and grant Notification Access so album art and media controls work here.",
                    color = LumeColors.TextSecondary,
                    fontSize = 15.sp
                )
            }
            return@BoxWithConstraints
        }

        if (!nowPlaying.hasActiveSession) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MusicPlaceholderIcon(color = accentColor, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(10.dp))
                Text("Nothing Playing", color = LumeColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text("Start Spotify, Apple Music, or any player", color = LumeColors.TextMuted, fontSize = 15.sp)
            }
            return@BoxWithConstraints
        }

        val isLandscape = maxWidth > maxHeight
        val artSize = if (isLandscape) (maxHeight.value * 0.62f).coerceIn(132f, 204f).dp else 172.dp

        val artBlock: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(artSize)
                    .clip(RoundedCornerShape(22.dp))
                    .background(LumeColors.CardSurface)
                    .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (nowPlaying.albumArt != null) {
                    Image(
                        bitmap = nowPlaying.albumArt.asImageBitmap(),
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (nightModeActive) 0.45f else 1f)
                    )
                } else {
                    MusicPlaceholderIcon(color = accentColor, modifier = Modifier.size(64.dp))
                }
            }
        }

        val controlsBlock: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NOW PLAYING",
                        color = LumeColors.TextSecondary,
                        fontSize = 11.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val sleepActive = sleepRemainingMs > 0L
                    Text(
                        text = if (sleepActive) "SLEEP · ${SleepTimerManager.formatCountdown(sleepRemainingMs)}" else "SLEEP · OFF",
                        color = if (sleepActive) onAccent else LumeColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (sleepActive) accentColor else LumeColors.ElevatedSurface)
                            .border(
                                1.dp,
                                if (sleepActive) accentColor else LumeColors.CardBorder,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                SleepTimerManager.cycle()
                                sleepRemainingMs = SleepTimerManager.remainingMillis()
                            }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
                Text(
                    text = nowPlaying.title,
                    color = LumeColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (nowPlaying.artist.isNotBlank()) {
                    Text(
                        text = nowPlaying.artist,
                        color = accentColor,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val dur = nowPlaying.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (livePosMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        val target = (frac * dur).toLong()
                        livePosMs = target
                        mediaBridge.seekTo(target)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = Color(0xFF282834)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(livePosMs), color = LumeColors.TextMuted, fontSize = 12.sp)
                    Text(formatDuration(nowPlaying.durationMs), color = LumeColors.TextMuted, fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(LumeColors.ElevatedSurface)
                            .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mediaBridge.previous()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        SkipPreviousIcon(color = LumeColors.TextPrimary, modifier = Modifier.size(24.dp))
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mediaBridge.playPause()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (nowPlaying.isPlaying) {
                            PauseIcon(color = onAccent, modifier = Modifier.size(26.dp))
                        } else {
                            PlayIcon(color = onAccent, modifier = Modifier.size(26.dp))
                        }
                    }

                    Spacer(modifier = Modifier.width(24.dp))

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(LumeColors.ElevatedSurface)
                            .border(1.dp, LumeColors.ElevatedBorder, CircleShape)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mediaBridge.next()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        SkipNextIcon(color = LumeColors.TextPrimary, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }

        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                artBlock()
                Spacer(modifier = Modifier.width(32.dp))
                Box(modifier = Modifier.weight(1f)) { controlsBlock() }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                artBlock()
                Spacer(modifier = Modifier.height(20.dp))
                controlsBlock()
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
}
