package com.personal.standby.ui.faces

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Persists chronograph stopwatch timing across vertical/horizontal pager swipes.
 */
object ChronoStateHolder {
    var running by mutableStateOf(false)
        private set
    var accumulatedMs by mutableLongStateOf(0L)
        private set
    var startedAtMs by mutableLongStateOf(0L)
        private set

    fun elapsedAt(nowMs: Long): Long {
        return if (running) {
            accumulatedMs + (nowMs - startedAtMs).coerceAtLeast(0L)
        } else {
            accumulatedMs
        }
    }

    fun toggle(nowMs: Long = System.currentTimeMillis()) {
        if (running) {
            accumulatedMs += (nowMs - startedAtMs).coerceAtLeast(0L)
            running = false
        } else {
            startedAtMs = nowMs
            running = true
        }
    }

    fun reset() {
        running = false
        accumulatedMs = 0L
        startedAtMs = 0L
    }
}
