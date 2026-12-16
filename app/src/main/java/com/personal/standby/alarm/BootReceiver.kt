package com.personal.standby.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personal.standby.prefs.StandByPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = StandByPreferences(context.applicationContext)
                val settings = prefs.settingsFlow.first()
                val scheduler = AlarmScheduler(context.applicationContext)
                AlarmJsonCodec.decodeAlarms(settings.alarmsJson)
                    .filter { it.enabled }
                    .forEach { scheduler.scheduleAlarm(it) }
                AlarmJsonCodec.decodeTimers(settings.timersJson)
                    .filter { it.isRunning && it.endEpochMillis > System.currentTimeMillis() }
                    .forEach { scheduler.scheduleTimer(it) }
            } finally {
                pending.finish()
            }
        }
    }
}
