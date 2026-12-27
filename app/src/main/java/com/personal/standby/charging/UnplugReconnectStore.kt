package com.personal.standby.charging

import android.content.Context

/**
 * Records the exact epoch timestamp of an unplug-triggered Lume shutdown so a quick
 * re-plug (< 20 seconds) can immediately resume Lume without re-asking permission.
 * Uses volatile in-memory cache + SharedPreferences persistence to avoid races across components.
 */
object UnplugReconnectStore {

    private const val PREF_NAME = "lume_unplug_killswitch_v1"
    private const val KEY_LAST_UNPLUG_KILL_MS = "last_unplug_kill_ms"

    @Volatile
    private var cachedLastUnplugKillMs: Long = 0L

    fun recordUnplugKill(context: Context, nowMs: Long = System.currentTimeMillis()) {
        cachedLastUnplugKillMs = nowMs
        try {
            context.applicationContext
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_UNPLUG_KILL_MS, nowMs)
                .apply()
        } catch (_: Exception) {}
    }

    fun consumeAutoResumeIfWithinWindow(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val stored = readLastUnplugKillMs(context)
        val shouldResume = UnplugKillswitchPolicy.shouldAutoResume(stored, nowMs)
        if (stored > 0L) {
            clear(context)
        }
        return shouldResume
    }

    fun clear(context: Context) {
        cachedLastUnplugKillMs = 0L
        try {
            context.applicationContext
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_LAST_UNPLUG_KILL_MS)
                .apply()
        } catch (_: Exception) {}
    }

    private fun readLastUnplugKillMs(context: Context): Long {
        val mem = cachedLastUnplugKillMs
        if (mem > 0L) return mem
        return runCatching {
            context.applicationContext
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_UNPLUG_KILL_MS, 0L)
        }.getOrDefault(0L)
    }
}
