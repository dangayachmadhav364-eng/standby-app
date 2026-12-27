package com.personal.standby.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.personal.standby.ui.SettingsActivity
import java.util.Calendar

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAlarm(alarm: StandByAlarm) {
        if (!alarm.enabled) {
            cancelAlarm(alarm.id)
            return
        }
        val triggerAt = computeNextTriggerMillis(alarm.hour, alarm.minute, alarm.repeatDays)
        scheduleExactClock(
            requestCode = alarm.id,
            triggerAtMillis = triggerAt,
            label = alarm.label,
            isTimer = false,
            snoozeMinutes = alarm.snoozeMinutes
        )
    }

    fun scheduleSnooze(id: Int, label: String, snoozeMinutes: Int) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
        scheduleExactClock(
            requestCode = id + 50_000,
            triggerAtMillis = triggerAt,
            label = "$label (Snoozed)",
            isTimer = false,
            snoozeMinutes = snoozeMinutes
        )
    }

    fun scheduleTimer(timer: StandByTimer) {
        if (!timer.isRunning || timer.endEpochMillis <= System.currentTimeMillis()) {
            cancelTimer(timer.id)
            return
        }
        scheduleExactClock(
            requestCode = 100_000 + timer.id,
            triggerAtMillis = timer.endEpochMillis,
            label = timer.label,
            isTimer = true,
            snoozeMinutes = 5
        )
    }

    fun cancelAlarm(id: Int) {
        alarmManager.cancel(buildReceiverPendingIntent(id, "", false, 9))
        alarmManager.cancel(buildReceiverPendingIntent(id + 50_000, "", false, 9))
    }

    fun cancelTimer(id: Int) {
        alarmManager.cancel(buildReceiverPendingIntent(100_000 + id, "", true, 5))
    }

    fun getNextSystemAlarmMillis(): Long? = alarmManager.nextAlarmClock?.triggerTime

    private fun scheduleExactClock(
        requestCode: Int,
        triggerAtMillis: Long,
        label: String,
        isTimer: Boolean,
        snoozeMinutes: Int
    ) {
        val showIntent = PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, SettingsActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val operation = buildReceiverPendingIntent(requestCode, label, isTimer, snoozeMinutes)
        val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
        try {
            alarmManager.setAlarmClock(info, operation)
        } catch (_: Exception) {}
    }

    private fun buildReceiverPendingIntent(
        requestCode: Int,
        label: String,
        isTimer: Boolean,
        snoozeMinutes: Int
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER
            putExtra(AlarmReceiver.EXTRA_ID, requestCode)
            putExtra(AlarmReceiver.EXTRA_LABEL, label)
            putExtra(AlarmReceiver.EXTRA_IS_TIMER, isTimer)
            putExtra(AlarmReceiver.EXTRA_SNOOZE_MIN, snoozeMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        fun computeNextTriggerMillis(hour: Int, minute: Int, repeatDays: Set<Int>): Long {
            val now = Calendar.getInstance()
            val candidate = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (repeatDays.isEmpty()) {
                if (candidate.timeInMillis <= now.timeInMillis) {
                    candidate.add(Calendar.DAY_OF_YEAR, 1)
                }
                return candidate.timeInMillis
            }
            for (offset in 0..7) {
                val test = (candidate.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, offset)
                }
                val dow = test.get(Calendar.DAY_OF_WEEK)
                if (dow in repeatDays && test.timeInMillis > now.timeInMillis) {
                    return test.timeInMillis
                }
            }
            candidate.add(Calendar.DAY_OF_YEAR, 1)
            return candidate.timeInMillis
        }
    }
}
