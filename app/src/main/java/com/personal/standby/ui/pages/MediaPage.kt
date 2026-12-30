package com.personal.standby.ui.pages

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NowPlayingState
import com.personal.standby.media.SleepSoundEngine
import com.personal.standby.media.SleepSoundType
import com.personal.standby.media.SleepTimerManager
import com.personal.standby.ui.components.LumeEmptyStateCard
import com.personal.standby.ui.components.LumeGlassSurface
import com.personal.standby.ui.components.LumeStatusBadge
import com.personal.standby.ui.components.MusicPlaceholderIcon
import com.personal.standby.ui.components.PauseIcon
import com.personal.standby.ui.components.PlayIcon
import com.personal.standby.ui.components.SkipNextIcon
import com.personal.standby.ui.components.SkipPreviousIcon
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeMotion
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import com.personal.standby.ui.theme.LumeTouch
import com.personal.standby.ui.theme.lumePressScale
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
    val reducedGlass = nightModeActive || isOverheating
    val activeSleepSound by SleepSoundEngine.activeSound.collectAsState()
    var livePosMs by remember { mutableLongStateOf(nowPlaying.positionMs) }
    var isSeeking by remember { mutableStateOf(false) }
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
        extractedGlow = if (
            !ambientGlowEnabled ||
            nightModeActive ||
            isOverheating ||
            nowPlaying.albumArt == null ||
            nowPlaying.albumArt.isRecycled
        ) {
            0xFF000000L
        } else {
            withContext(Dispatchers.Default) {
                AlbumGlowExtractor.extractFromBitmap(nowPlaying.albumArt)
            }
        }
    }
    val glowColor by animateColorAsState(
        targetValue = Color(extractedGlow),
        animationSpec = tween(durationMillis = 700),
        label = "albumGlow"
    )

    LaunchedEffect(nowPlaying, isSeeking) {
        if (isSeeking) return@LaunchedEffect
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

    // Trigger immediate session refresh when entering MediaPage, and gently poll only while idle
    LaunchedEffect(nowPlaying.hasPermission, nowPlaying.hasActiveSession) {
        if (nowPlaying.hasPermission && !nowPlaying.hasActiveSession) {
            while (true) {
                mediaBridge.refreshSessions()
                delay(3_000L)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        glowColor,
                        glowColor.copy(alpha = 0.28f),
                        LumeColors.Background
                    )
                )
            )
            .padding(
                start = LumeSpace.Xxl + LumeSpace.Xs,
                top = LumeSpace.Md,
                end = LumeSpace.Xxl + LumeSpace.Xs,
                bottom = 56.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!nowPlaying.hasPermission) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                LumeStatusBadge(
                    text = "SETUP REQUIRED",
                    fgColor = LumeColors.SetupAmber,
                    bgColor = LumeColors.SetupAmberBg
                )
                LumeEmptyStateCard(
                    title = "NOTIFICATION ACCESS REQUIRED",
                    subtitle = "Grant Notification Access in Lume Settings. If denied on Android 13–15+, open App info → ⋮ → Allow restricted settings first.",
                    accentColor = LumeColors.SetupAmber
                )
                SleepSoundsRow(
                    activeSound = activeSleepSound,
                    accentColor = accentColor,
                    reducedGlass = reducedGlass,
                    onSelect = { SleepSoundEngine.play(it) }
                )
            }
            return@BoxWithConstraints
        }

        if (!nowPlaying.hasActiveSession) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                Column(
                    modifier = Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        mediaBridge.refreshSessions()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
                ) {
                    LumeGlassSurface(
                        modifier = Modifier.size(68.dp),
                        shape = CircleShape,
                        accentColor = accentColor,
                        reducedTransparency = reducedGlass
                    ) {
                        MusicPlaceholderIcon(color = accentColor, modifier = Modifier.size(34.dp))
                    }
                    LumeEmptyStateCard(
                        title = "NOTHING PLAYING",
                        subtitle = "Start Spotify, Apple Music, or any player · tap here to refresh.",
                        accentColor = accentColor
                    )
                }
                SleepSoundsRow(
                    activeSound = activeSleepSound,
                    accentColor = accentColor,
                    reducedGlass = reducedGlass,
                    onSelect = { SleepSoundEngine.play(it) }
                )
            }
            return@BoxWithConstraints
        }

        val isLandscape = maxWidth > maxHeight
        val isCompactLandscape = isLandscape && maxHeight < 360.dp
        val artSize = if (isLandscape) (maxHeight.value * 0.62f).coerceIn(132f, 204f).dp else 184.dp
        val artworkScale = animateFloatAsState(
            targetValue = if (nowPlaying.isPlaying || isOverheating) 1.0f else 0.92f,
            animationSpec = LumeMotion.artworkSpring(),
            label = "artworkBreathScale"
        )

        val artBlock: @Composable () -> Unit = {
            val artShape = RoundedCornerShape(LumeRadius.Card)
            Box(
                modifier = Modifier
                    .size(artSize)
                    .graphicsLayer {
                        val s = artworkScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(artShape)
                    .background(LumeColors.CardSurface)
                    .border(1.dp, LumeColors.CardBorder, artShape),
                contentAlignment = Alignment.Center
            ) {
                Crossfade(
                    targetState = nowPlaying.albumArt,
                    animationSpec = tween(durationMillis = 450),
                    label = "albumArtCrossfade"
                ) { art ->
                    if (art != null && !art.isRecycled) {
                        Image(
                            bitmap = art.asImageBitmap(),
                            contentDescription = "Album art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (nightModeActive) 0.45f else 1f)
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            MusicPlaceholderIcon(color = accentColor, modifier = Modifier.size(64.dp))
                        }
                    }
                }
            }
        }

        val controlsBlock: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (isCompactLandscape) LumeSpace.Xs else LumeSpace.Sm)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NOW PLAYING",
                        color = LumeColors.TextSecondary,
                        fontSize = 11.5.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val sleepActive = sleepRemainingMs > 0L
                    val sleepLabel = if (sleepActive) {
                        "SLEEP · ${SleepTimerManager.formatCountdown(sleepRemainingMs)}"
                    } else {
                        "SLEEP · OFF"
                    }
                    val sleepShape = RoundedCornerShape(LumeRadius.Pill)
                    val sleepInteraction = remember { MutableInteractionSource() }
                    val onSleepClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        SleepTimerManager.cycle()
                        sleepRemainingMs = SleepTimerManager.remainingMillis()
                    }
                    if (sleepActive) {
                        Box(
                            modifier = Modifier
                                .lumePressScale(sleepInteraction, pressedScale = 0.92f)
                                .heightIn(min = 38.dp)
                                .clip(sleepShape)
                                .background(accentColor)
                                .border(1.dp, accentColor, sleepShape)
                                .clickable(interactionSource = sleepInteraction, indication = null, onClick = onSleepClick)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sleepLabel,
                                color = onAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    } else {
                        LumeGlassSurface(
                            modifier = Modifier
                                .lumePressScale(sleepInteraction, pressedScale = 0.92f)
                                .heightIn(min = 38.dp)
                                .clip(sleepShape)
                                .clickable(interactionSource = sleepInteraction, indication = null, onClick = onSleepClick),
                            shape = sleepShape,
                            accentColor = accentColor,
                            reducedTransparency = reducedGlass
                        ) {
                            Text(
                                text = sleepLabel,
                                color = LumeColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                style = TextStyle(fontFeatureSettings = "tnum"),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                AnimatedContent(
                    targetState = nowPlaying.title to nowPlaying.artist,
                    transitionSpec = {
                        (fadeIn(tween(220, easing = LumeMotion.CrownEase)) +
                            slideInVertically(tween(220, easing = LumeMotion.CrownEase)) { it / 4 }) togetherWith
                            (fadeOut(tween(150, easing = LumeMotion.CrownEase)) +
                                slideOutVertically(tween(150, easing = LumeMotion.CrownEase)) { -it / 5 })
                    },
                    label = "trackMetaSwap"
                ) { (title, artist) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            color = LumeColors.TextPrimary,
                            fontSize = if (isCompactLandscape) 22.sp else 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artist.ifBlank { "\u00A0" },
                            color = accentColor,
                            fontSize = if (isCompactLandscape) 14.sp else 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val dur = nowPlaying.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (livePosMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        isSeeking = true
                        livePosMs = (frac * dur).toLong()
                    },
                    onValueChangeFinished = {
                        mediaBridge.seekTo(livePosMs)
                        isSeeking = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = accentColor,
                        activeTrackColor = accentColor,
                        inactiveTrackColor = LumeColors.SwitchUncheckedTrack
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatDuration(livePosMs),
                        color = LumeColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = formatDuration(nowPlaying.durationMs),
                        color = LumeColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = LumeSpace.Xs),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val prevInteraction = remember { MutableInteractionSource() }
                    LumeGlassSurface(
                        modifier = Modifier
                            .lumePressScale(prevInteraction, pressedScale = 0.89f)
                            .size(LumeTouch.PrimaryCtaHeight)
                            .clip(CircleShape)
                            .clickable(interactionSource = prevInteraction, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mediaBridge.previous()
                            },
                        shape = CircleShape,
                        accentColor = accentColor,
                        reducedTransparency = reducedGlass
                    ) {
                        SkipPreviousIcon(color = LumeColors.TextPrimary, modifier = Modifier.size(24.dp))
                    }

                    Spacer(modifier = Modifier.width(LumeSpace.Xxl))

                    val playRimBrush = remember(accentColor, reducedGlass) {
                        if (reducedGlass) {
                            Brush.linearGradient(listOf(accentColor, accentColor))
                        } else {
                            Brush.linearGradient(
                                0.0f to Color.White.copy(alpha = 0.28f),
                                0.45f to accentColor.copy(alpha = 0.4f),
                                1.0f to accentColor
                            )
                        }
                    }
                    val playInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .lumePressScale(playInteraction, pressedScale = 0.90f)
                            .size(if (isCompactLandscape) 56.dp else 64.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                            .border(1.dp, playRimBrush, CircleShape)
                            .clickable(interactionSource = playInteraction, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mediaBridge.playPause()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = nowPlaying.isPlaying,
                            transitionSpec = {
                                (fadeIn(tween(140)) + scaleIn(initialScale = 0.72f, animationSpec = LumeMotion.microSpring())) togetherWith
                                    (fadeOut(tween(100)) + scaleOut(targetScale = 0.72f, animationSpec = tween(100)))
                            },
                            label = "playPauseMorph"
                        ) { playing ->
                            if (playing) {
                                PauseIcon(color = onAccent, modifier = Modifier.size(26.dp))
                            } else {
                                PlayIcon(color = onAccent, modifier = Modifier.size(26.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(LumeSpace.Xxl))

                    val nextInteraction = remember { MutableInteractionSource() }
                    LumeGlassSurface(
                        modifier = Modifier
                            .lumePressScale(nextInteraction, pressedScale = 0.89f)
                            .size(LumeTouch.PrimaryCtaHeight)
                            .clip(CircleShape)
                            .clickable(interactionSource = nextInteraction, indication = null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                mediaBridge.next()
                            },
                        shape = CircleShape,
                        accentColor = accentColor,
                        reducedTransparency = reducedGlass
                    ) {
                        SkipNextIcon(color = LumeColors.TextPrimary, modifier = Modifier.size(24.dp))
                    }
                }

                SleepSoundsRow(
                    activeSound = activeSleepSound,
                    accentColor = accentColor,
                    reducedGlass = reducedGlass,
                    onSelect = { SleepSoundEngine.play(it) },
                    modifier = Modifier.padding(top = LumeSpace.Xs)
                )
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
                Spacer(modifier = Modifier.height(LumeSpace.Xl))
                controlsBlock()
            }
        }
    }
}

private val SLEEP_SOUND_PILLS = listOf(
    SleepSoundType.OFF to "Off",
    SleepSoundType.BROWN_NOISE to "Brown",
    SleepSoundType.PINK_NOISE to "Pink",
    SleepSoundType.SOFT_RAIN to "Rain"
)

@Composable
private fun SleepSoundsRow(
    activeSound: SleepSoundType,
    accentColor: Color,
    reducedGlass: Boolean,
    onSelect: (SleepSoundType) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val onAccent = LumeColors.onAccentColor(accentColor)
    val pillShape = RoundedCornerShape(LumeRadius.Pill)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(LumeSpace.Sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "SOUND",
            color = LumeColors.TextMuted,
            fontSize = 10.5.sp,
            letterSpacing = 1.2.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
        SLEEP_SOUND_PILLS.forEach { (soundType, label) ->
            val selected = soundType == activeSound
            val interaction = remember(soundType.name) { MutableInteractionSource() }
            val onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSelect(soundType)
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .lumePressScale(interaction, pressedScale = 0.92f)
                        .heightIn(min = LumeTouch.CompactTarget)
                        .clip(pillShape)
                        .background(accentColor)
                        .border(1.dp, accentColor, pillShape)
                        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                        .padding(horizontal = LumeSpace.Sm, vertical = LumeSpace.Xs),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = onAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                LumeGlassSurface(
                    modifier = Modifier
                        .weight(1f)
                        .lumePressScale(interaction, pressedScale = 0.92f)
                        .heightIn(min = LumeTouch.CompactTarget)
                        .clip(pillShape)
                        .clickable(interactionSource = interaction, indication = null, onClick = onClick),
                    shape = pillShape,
                    accentColor = accentColor,
                    reducedTransparency = reducedGlass
                ) {
                    Text(
                        text = label,
                        color = LumeColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = LumeSpace.Sm, vertical = LumeSpace.Xs)
                    )
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
}
