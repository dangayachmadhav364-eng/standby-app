package com.personal.standby.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.personal.standby.prefs.StandByPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    companion object {
        internal val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )

        internal fun isAllowedBootAction(action: String?): Boolean =
            action != null && action in ALLOWED_ACTIONS

        internal fun shouldProcessBootBroadcast(action: String?, isUserUnlocked: Boolean): Boolean =
            isUserUnlocked && isAllowedBootAction(action)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val userUnlocked = runCatching {
            context.getSystemService(UserManager::class.java)?.isUserUnlocked ?: true
        }.getOrDefault(false)

        if (!shouldProcessBootBroadcast(intent.action, userUnlocked)) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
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
                } catch (_: Exception) {}
            } finally {
                pending.finish()
            }
        }
    }
}
