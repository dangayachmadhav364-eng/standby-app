package com.personal.standby.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class CalendarEventItem(
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val timeLabel: String = ""
)

/**
 * Pure deduplication helper (JVM unit-testable): collapses duplicate titles on the same calendar day.
 */
internal fun deduplicateCalendarEvents(
    raw: List<CalendarEventItem>,
    nowMillis: Long,
    limit: Int = 5
): List<CalendarEventItem> {
    val result = mutableListOf<CalendarEventItem>()
    val seenKeys = HashSet<String>()
    val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())

    val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val todayDay = todayCal.get(Calendar.DAY_OF_YEAR)
    val todayYear = todayCal.get(Calendar.YEAR)

    for (item in raw) {
        if (result.size >= limit) break
        val title = item.title.trim()
        if (title.isBlank()) continue
        if (item.endMillis < nowMillis) continue

        val evCal = Calendar.getInstance().apply { timeInMillis = item.startMillis }
        val evDay = evCal.get(Calendar.DAY_OF_YEAR)
        val evYear = evCal.get(Calendar.YEAR)

        val dedupKey = "${title.lowercase(Locale.ROOT)}|$evYear|$evDay|${item.allDay}"
        if (!seenKeys.add(dedupKey)) continue

        val isToday = evYear == todayYear && evDay == todayDay
        val isTomorrow = evYear == todayYear && evDay == todayDay + 1
        val dayPrefix = when {
            isToday -> "Today"
            isTomorrow -> "Tomorrow"
            else -> dayFmt.format(Date(item.startMillis))
        }
        val label = when {
            item.allDay -> "$dayPrefix · All day"
            item.startMillis <= nowMillis -> "Now · until ${timeFmt.format(Date(item.endMillis))}"
            else -> "$dayPrefix · ${timeFmt.format(Date(item.startMillis))}"
        }
        result.add(item.copy(title = title, timeLabel = label))
    }
    return result
}

class CalendarRepository(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun getUpcomingEvents(limit: Int = 5): List<CalendarEventItem> = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext emptyList()

        val now = System.currentTimeMillis()
        val endWindow = now + 72L * 60L * 60L * 1000L
        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, now)
        ContentUris.appendId(uriBuilder, endWindow)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )

        val raw = mutableListOf<CalendarEventItem>()
        try {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val title = cursor.getString(0)?.trim().orEmpty()
                    if (title.isBlank()) continue
                    raw.add(
                        CalendarEventItem(
                            title = title,
                            startMillis = cursor.getLong(1),
                            endMillis = cursor.getLong(2),
                            allDay = cursor.getInt(3) == 1
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        deduplicateCalendarEvents(raw, now, limit)
    }
}
