package com.personal.standby.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import com.personal.standby.R
import com.personal.standby.diagnostics.SessionTrigger
import com.personal.standby.media.SleepSoundEngine
import com.personal.standby.media.SleepSoundType
import com.personal.standby.overlay.LumeLaunchRouter
import java.util.Locale
import java.util.TimeZone

/**
 * Sleek 4x1 true-OLED (#000000) bedside quick-dock widget with live TextClock, next alarm readout,
 * and three one-tap pill actions: Launch, Sound (cycles offline SleepSoundEngine), and Quiet.
 * Zero foreground service starts and zero DataStore blocking on the main thread.
 */
class QuickDockWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_CYCLE_SOUND -> {
                val current = SleepSoundEngine.activeSound.value
                val next = QuickDockSoundPolicy.nextSound(current)
                SleepSoundEngine.play(next)
                writeCachedSound(context, next)
                refreshAll(context)
            }
            ACTION_STOP_SOUND -> {
                SleepSoundEngine.stop()
                writeCachedSound(context, SleepSoundType.OFF)
                refreshAll(context)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = readWidgetPrefs(context)
        val accentInt = (LiveClockWidgetProvider.readEffectiveAccentArgb(context, prefs.accentColorArgb) or 0xFF000000L).toInt()
        val bgRes = LiveClockWidgetProvider.resolveBgDrawableRes(LiveClockWidgetProvider.readBgName(context))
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
        val activeSound = SleepSoundEngine.activeSound.value
        val soundActive = QuickDockSoundPolicy.isPlaying(activeSound)

        val launchPending = try {
            LumeLaunchRouter.buildLaunchPendingIntent(
                context = context,
                requestCode = REQUEST_CODE_LAUNCH,
                overlayEnabled = prefs.overlayLaunchEnabled,
                fromChargingPrompt = false,
                trigger = SessionTrigger.WIDGET
            )
        } catch (_: Exception) {
            null
        }
        val cycleSoundPending = buildActionPendingIntent(context, ACTION_CYCLE_SOUND, REQUEST_CODE_CYCLE_SOUND)
        val stopSoundPending = buildActionPendingIntent(context, ACTION_STOP_SOUND, REQUEST_CODE_STOP_SOUND)

        for (id in appWidgetIds) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_quick_dock)
                views.setInt(R.id.widget_dock_root, "setBackgroundResource", bgRes)
                views.setInt(R.id.widget_dock_accent_dot, "setColorFilter", accentInt)

                if (!alarmLabel.isNullOrBlank()) {
                    views.setViewVisibility(R.id.widget_dock_alarm_text, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_dock_date_clock, View.GONE)
                    views.setTextViewText(R.id.widget_dock_alarm_text, alarmLabel)
                } else {
                    views.setViewVisibility(R.id.widget_dock_alarm_text, View.GONE)
                    views.setViewVisibility(R.id.widget_dock_date_clock, View.VISIBLE)
                }

                views.setTextColor(R.id.widget_dock_launch_btn, accentInt)
                views.setTextViewText(
                    R.id.widget_dock_sound_btn,
                    QuickDockSoundPolicy.shortLabel(activeSound)
                )
                views.setTextColor(
                    R.id.widget_dock_sound_btn,
                    if (soundActive) accentInt else PRIMARY_TEXT_INT
                )
                views.setTextColor(
                    R.id.widget_dock_quiet_btn,
                    if (soundActive) PRIMARY_TEXT_INT else MUTED_TEXT_INT
                )

                if (launchPending != null) {
                    views.setOnClickPendingIntent(R.id.widget_dock_time_group, launchPending)
                    views.setOnClickPendingIntent(R.id.widget_dock_launch_btn, launchPending)
                }
                views.setOnClickPendingIntent(R.id.widget_dock_sound_btn, cycleSoundPending)
                views.setOnClickPendingIntent(R.id.widget_dock_quiet_btn, stopSoundPending)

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

    private fun buildActionPendingIntent(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, QuickDockWidgetProvider::class.java).apply {
            this.action = action
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private data class WidgetPrefs(
        val accentColorArgb: Long,
        val overlayLaunchEnabled: Boolean,
        val nextAlarmLabel: String?
    )

    private fun readWidgetPrefs(context: Context): WidgetPrefs {
        return try {
            val sp = context.applicationContext
                .getSharedPreferences(LiveClockWidgetProvider.WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
            WidgetPrefs(
                accentColorArgb = sp.getLong(
                    LiveClockWidgetProvider.KEY_ACCENT_COLOR_ARGB,
                    LiveClockWidgetProvider.DEFAULT_ACCENT_COLOR_ARGB
                ),
                overlayLaunchEnabled = sp.getBoolean(
                    LiveClockWidgetProvider.KEY_OVERLAY_LAUNCH_ENABLED,
                    false
                ),
                nextAlarmLabel = sp.getString(LiveClockWidgetProvider.KEY_NEXT_ALARM_LABEL, null)
                    ?.takeIf { it.isNotBlank() }
            )
        } catch (_: Exception) {
            WidgetPrefs(
                accentColorArgb = LiveClockWidgetProvider.DEFAULT_ACCENT_COLOR_ARGB,
                overlayLaunchEnabled = false,
                nextAlarmLabel = null
            )
        }
    }

    private fun writeCachedSound(context: Context, sound: SleepSoundType) {
        try {
            context.applicationContext
                .getSharedPreferences(LiveClockWidgetProvider.WIDGET_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_DOCK_SOUND_TYPE, sound.name)
                .apply()
        } catch (_: Exception) {}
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
            LiveClockWidgetProvider.formatAlarmTrigger(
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
        const val ACTION_CYCLE_SOUND: String = "com.personal.standby.widget.ACTION_CYCLE_SOUND"
        const val ACTION_STOP_SOUND: String = "com.personal.standby.widget.ACTION_STOP_SOUND"
        const val KEY_DOCK_SOUND_TYPE: String = "quick_dock_sound_type"
        private const val REQUEST_CODE_LAUNCH: Int = 60
        private const val REQUEST_CODE_CYCLE_SOUND: Int = 61
        private const val REQUEST_CODE_STOP_SOUND: Int = 62
        private const val PRIMARY_TEXT_INT: Int = 0xFFF5F5F7.toInt()
        private const val MUTED_TEXT_INT: Int = 0xFF8E8E9E.toInt()

        fun refreshAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, QuickDockWidgetProvider::class.java)
                )
                if (ids.isNotEmpty()) {
                    QuickDockWidgetProvider().onUpdate(context, manager, ids)
                }
            } catch (_: Exception) {}
        }
    }
}
