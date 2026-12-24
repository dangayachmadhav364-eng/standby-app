package com.personal.standby.ui.pages

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.personal.standby.ui.faces.TimeFormatHelper
import com.personal.standby.ui.theme.LumeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun PhotosPage(
    context: Context,
    folderTreeUri: String,
    accentColor: Color,
    minuteEpoch: Long,
    isOverheating: Boolean,
    privacyRedacted: Boolean = false,
    use24Hour: Boolean = true,
    nightModeActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (isOverheating) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("OVERHEAT GUARD (>40°C)", color = Color(0xFFFF4D4D), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Photo slideshow paused to protect AMOLED & battery", color = LumeColors.TextSecondary, fontSize = 14.sp)
            }
        }
        return
    }

    val timeLabel = remember(minuteEpoch, use24Hour) {
        TimeFormatHelper.formatShortTime(minuteEpoch * 60_000L, use24Hour)
    }

    if (privacyRedacted) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(LumeColors.CardSurface)
                    .border(1.dp, LumeColors.CardBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 28.dp, vertical = 22.dp)
            ) {
                Text(
                    text = "LOCK-SCREEN PRIVACY",
                    color = accentColor,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Photos Hidden",
                    color = LumeColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Unlock device to view your slideshow",
                    color = LumeColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
            Text(
                text = timeLabel,
                color = LumeColors.TextSecondary,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }
        return
    }

    var imageUris by remember(folderTreeUri) { mutableStateOf<List<Uri>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(folderTreeUri) {
        if (folderTreeUri.isBlank()) {
            imageUris = emptyList()
            return@LaunchedEffect
        }
        imageUris = withContext(Dispatchers.IO) {
            runCatching {
                val tree = DocumentFile.fromTreeUri(context, Uri.parse(folderTreeUri))
                tree?.listFiles()
                    ?.filter { it.isFile && (it.type?.startsWith("image/") == true) }
                    ?.map { it.uri }
                    .orEmpty()
            }.getOrDefault(emptyList())
        }
        currentIndex = 0
    }

    LaunchedEffect(imageUris) {
        if (imageUris.isEmpty()) {
            currentBitmap = null
            return@LaunchedEffect
        }
        while (true) {
            val uri = imageUris[currentIndex % imageUris.size]
            currentBitmap = withContext(Dispatchers.IO) {
                decodeSampledBitmap(context, uri, 1280, 720)
            }
            delay(12_000L)
            currentIndex = (currentIndex + 1) % imageUris.size
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (currentBitmap != null) {
            Crossfade(
                targetState = currentBitmap,
                animationSpec = tween(durationMillis = 900),
                label = "photoCrossfade"
            ) { bmp ->
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Slideshow photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (nightModeActive) 0.38f else 1f)
                    )
                }
            }
            // Subtle top contrast scrim so clock stays legible over bright photos
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x88000000), Color.Transparent, Color.Transparent)
                        )
                    )
            )
            Text(
                text = timeLabel,
                color = if (nightModeActive) LumeColors.NightCrimson else Color.White,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp)
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Photos Slideshow", color = accentColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (folderTreeUri.isBlank()) "Choose a photo folder in Lume Settings" else "No images found in selected folder",
                    color = LumeColors.TextSecondary,
                    fontSize = 15.sp
                )
            }
        }
    }
}

private fun decodeSampledBitmap(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 16384 || bounds.outHeight > 16384) {
            return null
        }
        var inSample = 1
        while (bounds.outWidth / inSample > reqW * 2 || bounds.outHeight / inSample > reqH * 2) {
            inSample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
