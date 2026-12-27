package com.personal.standby.ui.pages

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.personal.standby.ui.components.LumeEmptyStateCard
import com.personal.standby.ui.components.LumeGlassSurface
import com.personal.standby.ui.components.LumeStatusBadge
import com.personal.standby.ui.faces.TimeFormatHelper
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeRadius
import com.personal.standby.ui.theme.LumeSpace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date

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
                .background(LumeColors.Background)
                .padding(LumeSpace.Xxl),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                LumeStatusBadge(
                    text = "THERMAL PAUSE",
                    fgColor = LumeColors.DangerRed,
                    bgColor = LumeColors.DangerRedBg
                )
                LumeEmptyStateCard(
                    title = "OVERHEAT GUARD (>40°C)",
                    subtitle = "Photo slideshow paused to protect AMOLED & battery.",
                    accentColor = LumeColors.DangerRed
                )
            }
        }
        return
    }

    val locale = LocalLocale.current.platformLocale
    val dateFormat = remember(locale) { SimpleDateFormat("EEE, d MMM", locale) }
    val timeLabel = remember(minuteEpoch, use24Hour) {
        TimeFormatHelper.formatShortTime(minuteEpoch * 60_000L, use24Hour)
    }
    val dateLabel = remember(minuteEpoch, dateFormat, locale) {
        dateFormat.format(Date(minuteEpoch * 60_000L)).uppercase(locale)
    }
    val reducedGlass = nightModeActive || isOverheating

    if (privacyRedacted) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(LumeColors.Background)
                .padding(LumeSpace.Xxl),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                LumeStatusBadge(
                    text = "PRIVATE",
                    fgColor = LumeColors.SetupAmber,
                    bgColor = LumeColors.SetupAmberBg
                )
                LumeEmptyStateCard(
                    title = "LOCK-SCREEN PRIVACY",
                    subtitle = "Photos hidden — unlock device to view your slideshow.",
                    accentColor = accentColor
                )
            }
            LumeGlassSurface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(LumeSpace.Md),
                shape = RoundedCornerShape(LumeRadius.Pill),
                accentColor = accentColor,
                reducedTransparency = reducedGlass
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = LumeSpace.Lg, vertical = LumeSpace.Sm),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = timeLabel,
                        color = if (nightModeActive) LumeColors.NightCrimson else LumeColors.TextSecondary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = dateLabel,
                        color = if (nightModeActive) LumeColors.NightMuted else LumeColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        }
        return
    }

    var imageUris by remember(folderTreeUri) { mutableStateOf<List<Uri>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var currentBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val kenBurnsScale = remember { Animatable(1.0f) }
    val kenBurnsDrift = remember { Animatable(0f) }

    LaunchedEffect(folderTreeUri) {
        if (folderTreeUri.isBlank()) {
            imageUris = emptyList()
            return@LaunchedEffect
        }
        imageUris = withContext(Dispatchers.IO) {
            try {
                val tree = DocumentFile.fromTreeUri(context, Uri.parse(folderTreeUri))
                tree?.listFiles()
                    ?.filter { it.isFile && (it.type?.startsWith("image/") == true) }
                    ?.map { it.uri }
                    .orEmpty()
            } catch (_: Exception) {
                emptyList()
            }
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

    LaunchedEffect(currentIndex, currentBitmap, nightModeActive) {
        if (currentBitmap == null || nightModeActive) {
            kenBurnsScale.snapTo(1.0f)
            kenBurnsDrift.snapTo(0f)
            return@LaunchedEffect
        }
        kenBurnsScale.snapTo(1.0f)
        kenBurnsDrift.snapTo(if (currentIndex % 2 == 0) -12f else 12f)
        kenBurnsScale.animateTo(
            targetValue = 1.06f,
            animationSpec = tween(durationMillis = 12_000, easing = LinearEasing)
        )
    }

    LaunchedEffect(currentIndex, currentBitmap, nightModeActive) {
        if (currentBitmap == null || nightModeActive) return@LaunchedEffect
        val targetDrift = if (currentIndex % 2 == 0) 12f else -12f
        kenBurnsDrift.animateTo(
            targetValue = targetDrift,
            animationSpec = tween(durationMillis = 12_000, easing = LinearEasing)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LumeColors.Background),
        contentAlignment = Alignment.Center
    ) {
        if (currentBitmap != null && currentBitmap?.isRecycled == false) {
            Crossfade(
                targetState = currentBitmap,
                animationSpec = tween(durationMillis = 1_000),
                label = "photoCrossfade"
            ) { bmp ->
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Slideshow photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (!nightModeActive) {
                                    scaleX = kenBurnsScale.value
                                    scaleY = kenBurnsScale.value
                                    translationX = kenBurnsDrift.value
                                }
                            }
                            .alpha(if (nightModeActive) 0.38f else 1f)
                    )
                }
            }
            // OLED-safe top/bottom contrast scrim so clock and bottom nav sit cleanly on #000000
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color(0x99000000),
                            0.28f to Color.Transparent,
                            0.74f to Color.Transparent,
                            1.0f to Color(0xB3000000)
                        )
                    )
            )
            // Subtle radial edge vignette to blend photos into true-black OLED bezels
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Transparent, Color(0x70000000))
                        )
                    )
            )
            LumeGlassSurface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(LumeSpace.Xxl),
                shape = RoundedCornerShape(LumeRadius.Pill),
                accentColor = accentColor,
                reducedTransparency = reducedGlass
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = LumeSpace.Xl, vertical = LumeSpace.Sm),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = timeLabel,
                        color = if (nightModeActive) LumeColors.NightCrimson else LumeColors.TextPrimary,
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = dateLabel,
                        color = if (nightModeActive) LumeColors.NightMuted else LumeColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .padding(LumeSpace.Xxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LumeSpace.Md)
            ) {
                LumeStatusBadge(
                    text = if (folderTreeUri.isBlank()) "NO FOLDER" else "EMPTY FOLDER",
                    fgColor = LumeColors.TextSecondary,
                    bgColor = LumeColors.ElevatedSurface
                )
                LumeEmptyStateCard(
                    title = "PHOTOS SLIDESHOW",
                    subtitle = if (folderTreeUri.isBlank()) {
                        "Choose a photo folder in Lume Settings to start your bedside slideshow."
                    } else {
                        "No images found in the selected folder."
                    },
                    accentColor = accentColor
                )
            }
        }
    }
}

private fun decodeSampledBitmap(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? =
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth > 16384 || bounds.outHeight > 16384) {
            null
        } else {
            var inSample = 1
            while (bounds.outWidth / inSample > reqW * 2 || bounds.outHeight / inSample > reqH * 2) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
