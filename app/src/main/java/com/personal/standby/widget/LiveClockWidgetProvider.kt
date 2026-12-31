package com.personal.standby.widget

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.personal.standby.R
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.ui.faces.TimeFormatHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * True-OLED (#000000) home screen clock widget with tabular numerals, active accent tinting,
 * and next alarm display. Reads strictly from a lightweight SharedPreferences cache and
 * AlarmManager so onUpdate never blocks the main thread on DataStore.
 */
class LiveClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = readWidgetPrefs(context)
        val use24Hour = try {
            DateFormat.is24HourFormat(context)
        } catch (_: Exception) {
            false
        }
        val locale = resolveLocale(context)
        val alarmLabel = resolveNextAlarmLabel(
            context = context,
            cachedLabel = prefs.nextAlarmLabel,
            use24Hour = use24Hour,
            locale = locale
        )
        val pending = try {
            LumeLaunchRouter.buildLaunchPendingIntent(
                context = context,
                requestCode = 30,
                overlayEnabled = prefs.overlayLaunchEnabled,
                fromChargingPrompt = false,
                trigger = com.personal.standby.diagnostics.SessionTrigger.WIDGET
            )
        } catch (_: Exception) {
            null
        }

        val accentInt = (readEffectiveAccentArgb(context, prefs.accentColorArgb) or 0xFF000000L).toInt()
        val bgRes = resolveBgDrawableRes(readBgName(context))

        for (id in appWidgetIds) {
            try {
                val options = try {
                    appWidgetManager.getAppWidgetOptions(id)
                } catch (_: Exception) {
                    null
                }
                val views = buildRemoteViews(
                    context = context,
                    options = options,
                    accentInt = accentInt,
                    bgRes = bgRes,
                    use24Hour = use24Hour,
                    alarmLabel = alarmLabel
                )
                if (pending != null) {
                    views.setOnClickPendingIntent(R.id.widget_root, pending)
                }
                appWidgetManager.updateAppWidget(id, views)
            } catch (_: Exception) {}
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    private fun buildRemoteViews(
        context: Context,
        options: Bundle?,
        accentInt: Int,
        bgRes: Int,
        use24Hour: Boolean,
        alarmLabel: String?
    ): RemoteViews {
        val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
        val minHeightDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
        val isCompact = (minWidthDp in 1..109) || (minHeightDp in 1..69)
        val isWide = minWidthDp >= 240 && minHeightDp >= 110

        val views = RemoteViews(context.packageName, R.layout.widget_live_clock)
        views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
        views.setInt(R.id.widget_accent_dot, "setColorFilter", accentInt)
        views.setInt(R.id.widget_alarm_icon, "setColorFilter", accentInt)

        val timeSizeSp = when {
            isCompact -> 18f
            isWide -> 44f
            else -> 36f
        }
        views.setTextViewTextSize(R.id.widget_time_clock, TypedValue.COMPLEX_UNIT_SP, timeSizeSp)
        views.setViewVisibility(
            R.id.widget_ampm_clock,
            if (use24Hour || isCompact) View.GONE else View.VISIBLE
        )
        views.setViewVisibility(
            R.id.widget_header_row,
            if (isCompact) View.GONE else View.VISIBLE
        )

        if (!isCompact && !alarmLabel.isNullOrBlank()) {
            views.setViewVisibility(R.id.widget_alarm_row, View.VISIBLE)
            views.setTextViewText(R.id.widget_alarm_text, alarmLabel)
        } else {
            views.setViewVisibility(R.id.widget_alarm_row, View.GONE)
        }

        return views
    }

    private data class WidgetPrefs(
        val accentColorArgb: Long,
        val overlayLaunchEnabled: Boolean,
        val nextAlarmLabel: String?
    )

    private fun readWidgetPrefs(context: Context): WidgetPrefs {
        return try {
            val sp = context.applicationContext
                .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
            val accent = sp.getLong(KEY_ACCENT_COLOR_ARGB, DEFAULT_ACCENT_COLOR_ARGB)
            val overlay = sp.getBoolean(KEY_OVERLAY_LAUNCH_ENABLED, false)
            val nextAlarm = sp.getString(KEY_NEXT_ALARM_LABEL, null)?.takeIf { it.isNotBlank() }
            WidgetPrefs(
                accentColorArgb = accent,
                overlayLaunchEnabled = overlay,
                nextAlarmLabel = nextAlarm
            )
        } catch (_: Exception) {
            WidgetPrefs(
                accentColorArgb = DEFAULT_ACCENT_COLOR_ARGB,
                overlayLaunchEnabled = false,
                nextAlarmLabel = null
            )
        }
    }

    private fun resolveLocale(context: Context): Locale {
        return try {
            val locales = context.resources.configuration.locales
            if (!locales.isEmpty) locales.get(0) else Locale.US
        } catch (_: Exception) {
            Locale.US
        }
    }

    private fun resolveNextAlarmLabel(
        context: Context,
        cachedLabel: String?,
        use24Hour: Boolean,
        locale: Locale
    ): String? {
        if (!cachedLabel.isNullOrBlank()) return cachedLabel
        val triggerTime = try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.nextAlarmClock?.triggerTime
        } catch (_: Exception) {
            null
        } ?: return null

        val nowMs = System.currentTimeMillis()
        if (triggerTime <= nowMs) return null

        return try {
            formatAlarmTrigger(
                triggerEpochMs = triggerTime,
                nowEpochMs = nowMs,
                use24Hour = use24Hour,
                timeZone = TimeZone.getDefault(),
                locale = locale
            )
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val WIDGET_PREFS_NAME: String = "lume_widget_cache_v1"
        const val KEY_ACCENT_COLOR_ARGB: String = "accent_color_argb"
        const val KEY_OVERLAY_LAUNCH_ENABLED: String = "overlay_launch_enabled"
        const val KEY_NEXT_ALARM_LABEL: String = "next_alarm_label"
        const val KEY_HOME_WIDGET_BG: String = "home_widget_bg"
        const val KEY_SHOW_WIDGET_LABELS: String = "show_widget_labels"
        const val KEY_WIDGET_MONO: String = "widget_mono"
        const val DEFAULT_ACCENT_COLOR_ARGB: Long = 0xFFFF5500L

        fun resolveBgDrawableRes(bgName: String?): Int = when (bgName) {
            "SMOKED" -> R.drawable.widget_bg_smoked
            "TRANSPARENT" -> R.drawable.widget_bg_transparent
            else -> R.drawable.widget_oled_bg
        }

        fun readEffectiveAccentArgb(context: Context, fallbackAccent: Long): Long {
            return try {
                val sp = context.applicationContext
                    .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                val mono = sp.getBoolean(KEY_WIDGET_MONO, false)
                if (mono) 0xFFF5F5F7L else fallbackAccent
            } catch (_: Exception) {
                fallbackAccent
            }
        }

        fun readBgName(context: Context): String {
            return try {
                context.applicationContext
                    .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(KEY_HOME_WIDGET_BG, "OLED") ?: "OLED"
            } catch (_: Exception) {
                "OLED"
            }
        }

        fun readShowLabels(context: Context): Boolean {
            return try {
                context.applicationContext
                    .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(KEY_SHOW_WIDGET_LABELS, false)
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Updates the synchronous SharedPreferences mirror read by [onUpdate] and refreshes
         * all active widget instances without blocking callers on DataStore reads.
         */
        fun syncPrefs(
            context: Context,
            accentColorArgb: Long,
            overlayLaunchEnabled: Boolean,
            nextAlarmLabel: String? = null,
            homeWidgetBg: String? = null,
            showWidgetLabels: Boolean? = null,
            widgetMono: Boolean? = null
        ) {
            try {
                val editor = context.applicationContext
                    .getSharedPreferences(WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_ACCENT_COLOR_ARGB, accentColorArgb)
                    .putBoolean(KEY_OVERLAY_LAUNCH_ENABLED, overlayLaunchEnabled)
                if (nextAlarmLabel.isNullOrBlank()) {
                    editor.remove(KEY_NEXT_ALARM_LABEL)
                } else {
                    editor.putString(KEY_NEXT_ALARM_LABEL, nextAlarmLabel.trim())
                }
                if (homeWidgetBg != null) {
                    editor.putString(KEY_HOME_WIDGET_BG, homeWidgetBg)
                }
                if (showWidgetLabels != null) {
                    editor.putBoolean(KEY_SHOW_WIDGET_LABELS, showWidgetLabels)
                }
                if (widgetMono != null) {
                    editor.putBoolean(KEY_WIDGET_MONO, widgetMono)
                }
                editor.apply()
            } catch (_: Exception) {}
            refreshAll(context)
        }

        fun formatAlarmTrigger(
            triggerEpochMs: Long,
            nowEpochMs: Long,
            use24Hour: Boolean,
            timeZone: TimeZone,
            locale: Locale
        ): String {
            val timePart = TimeFormatHelper.formatShortTime(triggerEpochMs, use24Hour, timeZone)
            val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowEpochMs }
            val alarmCal = Calendar.getInstance(timeZone).apply { timeInMillis = triggerEpochMs }
            val sameDay = nowCal.get(Calendar.YEAR) == alarmCal.get(Calendar.YEAR) &&
                nowCal.get(Calendar.DAY_OF_YEAR) == alarmCal.get(Calendar.DAY_OF_YEAR)
            if (sameDay) return timePart
            val dayFormat = SimpleDateFormat("EEE", locale).apply {
                this.timeZone = timeZone
            }
            val dayPart = dayFormat.format(Date(triggerEpochMs))
            return "$dayPart $timePart"
        }

        fun refreshAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, LiveClockWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    LiveClockWidgetProvider().onUpdate(context, manager, ids)
                }
            } catch (_: Exception) {}
        }
    }
}
