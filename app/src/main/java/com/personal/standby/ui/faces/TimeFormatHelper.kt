package com.personal.standby.ui.faces

import com.personal.standby.prefs.TimeFormatMode
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class FormattedClockTime(
    val hourTwoDigit: String,
    val hourCompact: String,
    val minute: String,
    val second: String,
    val amPm: String?
)

/**
 * Pure JVM-testable 12h / 24h time formatter for all digital dials, world time, and photos overlay.
 */
object TimeFormatHelper {

    fun resolveUse24Hour(mode: TimeFormatMode, systemIs24Hour: Boolean): Boolean = when (mode) {
        TimeFormatMode.SYSTEM -> systemIs24Hour
        TimeFormatMode.HOUR_12 -> false
        TimeFormatMode.HOUR_24 -> true
    }

    fun formatClockComponents(
        hour24: Int,
        minute: Int,
        second: Int,
        use24Hour: Boolean
    ): FormattedClockTime {
        val h24 = ((hour24 % 24) + 24) % 24
        val min = minute.coerceIn(0, 59)
        val sec = second.coerceIn(0, 59)
        val minStr = String.format(Locale.US, "%02d", min)
        val secStr = String.format(Locale.US, "%02d", sec)

        return if (use24Hour) {
            val hStr = String.format(Locale.US, "%02d", h24)
            FormattedClockTime(
                hourTwoDigit = hStr,
                hourCompact = hStr,
                minute = minStr,
                second = secStr,
                amPm = null
            )
        } else {
            val h12 = when (val mod = h24 % 12) {
                0 -> 12
                else -> mod
            }
            FormattedClockTime(
                hourTwoDigit = String.format(Locale.US, "%02d", h12),
                hourCompact = h12.toString(),
                minute = minStr,
                second = secStr,
                amPm = if (h24 < 12) "AM" else "PM"
            )
        }
    }

    fun formatEpoch(
        epochMillis: Long,
        use24Hour: Boolean,
        timeZone: TimeZone = TimeZone.getDefault()
    ): FormattedClockTime {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
        return formatClockComponents(
            hour24 = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            second = cal.get(Calendar.SECOND),
            use24Hour = use24Hour
        )
    }

    fun formatShortTime(
        epochMillis: Long,
        use24Hour: Boolean,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val c = formatEpoch(epochMillis, use24Hour, timeZone)
        return if (c.amPm != null) {
            "${c.hourCompact}:${c.minute} ${c.amPm}"
        } else {
            "${c.hourTwoDigit}:${c.minute}"
        }
    }
}
