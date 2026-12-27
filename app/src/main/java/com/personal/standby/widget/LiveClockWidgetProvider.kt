package com.personal.standby.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.personal.standby.R
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.prefs.StandByPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class LiveClockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val overlayEnabled = runBlocking {
            runCatching {
                StandByPreferences(context.applicationContext).settingsFlow.first().overlayLaunchEnabled
            }.getOrDefault(false)
        }
        val pending = LumeLaunchRouter.buildLaunchPendingIntent(
            context = context,
            requestCode = 30,
            overlayEnabled = overlayEnabled,
            fromChargingPrompt = false
        )

        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_live_icon)
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }

    companion object {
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
