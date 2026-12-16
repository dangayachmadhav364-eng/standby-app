package com.personal.standby.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.personal.standby.prefs.StandByPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TRIGGER = "com.personal.standby.ACTION_ALARM_TRIGGER"
        const val ACTION_STOP = "com.personal.standby.ACTION_ALARM_STOP"
        const val ACTION_SNOOZE = "com.personal.standby.ACTION_ALARM_SNOOZE"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_IS_TIMER = "extra_is_timer"
        const val EXTRA_SNOOZE_MIN = "extra_snooze_min"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "StandBy Alarm"
        val isTimer = intent.getBooleanExtra(EXTRA_IS_TIMER, false)
        val snoozeMin = intent.getIntExtra(EXTRA_SNOOZE_MIN, 9)

        when (intent.action) {
            ACTION_TRIGGER -> {
                val svc = Intent(context, AlarmRingingService::class.java).apply {
                    putExtra(EXTRA_ID, id)
                    putExtra(EXTRA_LABEL, label)
                    putExtra(EXTRA_IS_TIMER, isTimer)
                    putExtra(EXTRA_SNOOZE_MIN, snoozeMin)
                }
                ContextCompat.startForegroundService(context, svc)

                // Re-schedule next occurrence if repeating alarm
                if (!isTimer && id < 50_000) {
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            val prefs = StandByPreferences(context.applicationContext)
                            val alarms = AlarmJsonCodec.decodeAlarms(prefs.settingsFlow.first().alarmsJson)
                            val alarm = alarms.firstOrNull { it.id == id }
                            if (alarm != null && alarm.enabled) {
                                if (alarm.repeatDays.isNotEmpty()) {
                                    AlarmScheduler(context).scheduleAlarm(alarm)
                                } else {
                                    val updated = alarms.map {
                                        if (it.id == id) it.copy(enabled = false) else it
                                    }
                                    prefs.setAlarmsJson(AlarmJsonCodec.encodeAlarms(updated))
                                }
                            }
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }

            ACTION_STOP -> {
                context.stopService(Intent(context, AlarmRingingService::class.java))
                AlarmStateBus.setRinging(null)
            }

            ACTION_SNOOZE -> {
                context.stopService(Intent(context, AlarmRingingService::class.java))
                AlarmStateBus.setRinging(null)
                AlarmScheduler(context).scheduleSnooze(id, label, snoozeMin)
            }
        }
    }
}
