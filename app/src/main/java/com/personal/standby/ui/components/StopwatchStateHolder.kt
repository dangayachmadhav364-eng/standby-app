package com.personal.standby.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class StopwatchLap(
    val number: Int,
    val totalMs: Long,
    val deltaMs: Long
)

/**
 * Persists bedside stopwatch timing and lap deltas across overlay open/close and pager swipes.
 */
object StopwatchStateHolder {
    const val MAX_LAPS = 20

    var running by mutableStateOf(false)
        private set
    var accumulatedMs by mutableLongStateOf(0L)
        private set
    var startedAtMs by mutableLongStateOf(0L)
        private set

    val laps = mutableStateListOf<StopwatchLap>()

    fun elapsedAt(nowMs: Long): Long =
        if (running) accumulatedMs + (nowMs - startedAtMs).coerceAtLeast(0L) else accumulatedMs

    fun toggle(nowMs: Long = System.currentTimeMillis()) {
        if (running) {
            accumulatedMs += (nowMs - startedAtMs).coerceAtLeast(0L)
            running = false
        } else {
            startedAtMs = nowMs
            running = true
        }
    }

    fun recordLap(nowMs: Long = System.currentTimeMillis()): StopwatchLap? {
        if (!running) return null
        val total = elapsedAt(nowMs)
        val prevTotal = laps.firstOrNull()?.totalMs ?: 0L
        val lap = StopwatchLap(
            number = (laps.firstOrNull()?.number ?: 0) + 1,
            totalMs = total,
            deltaMs = (total - prevTotal).coerceAtLeast(0L)
        )
        laps.add(0, lap)
        while (laps.size > MAX_LAPS) {
            laps.removeAt(laps.lastIndex)
        }
        return lap
    }

    fun reset() {
        running = false
        accumulatedMs = 0L
        startedAtMs = 0L
        laps.clear()
    }
}
