package com.personal.standby.media

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Persists an optional bedtime media sleep timer across pager swipes.
 * Cycles Off -> 15m -> 30m -> 45m -> 60m -> Off and pauses playback when expired.
 */
object SleepTimerManager {

    val PRESET_MINUTES = listOf(0, 15, 30, 45, 60)

    var endEpochMs by mutableLongStateOf(0L)
        private set

    fun isActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        endEpochMs > nowMs

    fun remainingMillis(nowMs: Long = System.currentTimeMillis()): Long =
        (endEpochMs - nowMs).coerceAtLeast(0L)

    fun setMinutes(minutes: Int, nowMs: Long = System.currentTimeMillis()) {
        endEpochMs = if (minutes <= 0) 0L else nowMs + minutes * 60_000L
    }

    fun cancel() {
        endEpochMs = 0L
    }

    fun nextPresetMinutes(remainingMs: Long): Int {
        if (remainingMs <= 0L) return 15
        val remMin = ((remainingMs + 59_999L) / 60_000L).toInt()
        return PRESET_MINUTES.firstOrNull { it > remMin } ?: 0
    }

    fun cycle(nowMs: Long = System.currentTimeMillis()): Int {
        val next = nextPresetMinutes(remainingMillis(nowMs))
        setMinutes(next, nowMs)
        return next
    }

    fun formatCountdown(remainingMs: Long): String {
        val totalSec = (remainingMs / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.US, "%d:%02d", min, sec)
    }
}
