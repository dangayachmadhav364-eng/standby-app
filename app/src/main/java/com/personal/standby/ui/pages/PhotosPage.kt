package com.personal.standby.ui.pages

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhotosPage(
    context: Context,
    folderTreeUri: String,
    accentColor: Color,
    minuteEpoch: Long,
    isOverheating: Boolean,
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
                Text("Photo slideshow paused to protect AMOLED & battery", color = Color(0xFF999999), fontSize = 14.sp)
            }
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

    val timeLabel = remember(minuteEpoch) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(minuteEpoch * 60_000L))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap!!.asImageBitmap(),
                contentDescription = "Slideshow photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                text = timeLabel,
                color = Color.White,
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
                    text = if (folderTreeUri.isBlank()) "Choose a photo folder in StandBy Settings" else "No images found in selected folder",
                    color = Color(0xFF999999),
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
        var inSample = 1
        while (bounds.outWidth / inSample > reqW * 2 || bounds.outHeight / inSample > reqH * 2) {
            inSample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull()
