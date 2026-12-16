package com.personal.standby.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class NextCalendarEvent(
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean
)

class CalendarRepository(private val context: Context) {

    suspend fun getNextEvent(): NextCalendarEvent? = withContext(Dispatchers.IO) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return@withContext null

        val now = System.currentTimeMillis()
        val endWindow = now + 7L * 24 * 60 * 60 * 1000
        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, now)
        ContentUris.appendId(uriBuilder, endWindow)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )

        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                "${CalendarContract.Instances.BEGIN} >= ?",
                arrayOf(now.toString()),
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    NextCalendarEvent(
                        title = cursor.getString(0)?.takeIf { it.isNotBlank() } ?: "Untitled Event",
                        startMillis = cursor.getLong(1),
                        endMillis = cursor.getLong(2),
                        allDay = cursor.getInt(3) == 1
                    )
                } else null
            }
        }.getOrNull()
    }
}
