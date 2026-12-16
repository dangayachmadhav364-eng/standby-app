package com.personal.standby.ui.pages

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.NowPlayingState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun MediaPage(
    nowPlaying: NowPlayingState,
    mediaBridge: MediaControllerBridge,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var livePosMs by remember { mutableLongStateOf(nowPlaying.positionMs) }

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
            .background(Color.Black)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!nowPlaying.hasPermission) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Notification Access Required", color = accentColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Open StandBy Settings and grant Notification Access so Apple Music and media controls work here.",
                    color = Color(0xFFAAAAAA),
                    fontSize = 15.sp
                )
            }
            return@BoxWithConstraints
        }

        if (!nowPlaying.hasActiveSession) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("♪", color = accentColor, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Text("Nothing Playing", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                Text("Start Apple Music or any player", color = Color(0xFF888888), fontSize = 15.sp)
            }
            return@BoxWithConstraints
        }

        val isLandscape = maxWidth > maxHeight
        val artBlock: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(if (isLandscape) 210.dp else 180.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF161616)),
                contentAlignment = Alignment.Center
            ) {
                if (nowPlaying.albumArt != null) {
                    Image(
                        bitmap = nowPlaying.albumArt.asImageBitmap(),
                        contentDescription = "Album art",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("♪", color = accentColor, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        val controlsBlock: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = nowPlaying.title,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = nowPlaying.artist,
                    color = accentColor,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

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
                        inactiveTrackColor = Color(0xFF333333)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(livePosMs), color = Color(0xFF888888), fontSize = 12.sp)
                    Text(formatDuration(nowPlaying.durationMs), color = Color(0xFF888888), fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { mediaBridge.previous() }, modifier = Modifier.size(64.dp)) {
                        Text("⏮", color = Color.White, fontSize = 32.sp)
                    }
                    IconButton(
                        onClick = { mediaBridge.playPause() },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    ) {
                        Text(if (nowPlaying.isPlaying) "❚❚" else "▶", color = Color.Black, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { mediaBridge.next() }, modifier = Modifier.size(64.dp)) {
                        Text("⏭", color = Color.White, fontSize = 32.sp)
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
                Spacer(modifier = Modifier.width(36.dp))
                Box(modifier = Modifier.weight(1f)) { controlsBlock() }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                artBlock()
                Spacer(modifier = Modifier.height(24.dp))
                controlsBlock()
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
}
