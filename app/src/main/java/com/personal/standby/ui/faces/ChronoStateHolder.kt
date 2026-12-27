package com.personal.standby.ui.faces

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.personal.standby.prefs.BeatMode
import kotlin.math.roundToInt

data class ChronoLap(
    val number: Int,
    val totalMs: Long,
    val deltaMs: Long
)

/**
 * Persists chronograph stopwatch timing and lap splits across vertical/horizontal pager swipes.
 */
object ChronoStateHolder {
    const val MAX_LAPS = 5

    var running by mutableStateOf(false)
        private set
    var accumulatedMs by mutableLongStateOf(0L)
        private set
    var startedAtMs by mutableLongStateOf(0L)
        private set

    val laps = mutableStateListOf<ChronoLap>()

    fun elapsedAt(nowMs: Long): Long {
        return if (running) {
            accumulatedMs + (nowMs - startedAtMs).coerceAtLeast(0L)
        } else {
            accumulatedMs
        }
    }

    /**
     * 12-hour chronograph totalizer position in [0.0, 12.0).
     */
    fun chronoHoursAt(elapsedMs: Long): Double =
        (elapsedMs.coerceAtLeast(0L) / 3_600_000.0) % 12.0

    /**
     * 30-minute chronograph register position in [0.0, 30.0).
     */
    fun chronoMinutesAt(elapsedMs: Long): Double =
        (elapsedMs.coerceAtLeast(0L) / 60_000.0) % 30.0

    /**
     * Authentic dial cadence engraving matching the user's selected BeatMode.
     */
    fun movementCadenceLabel(beatMode: BeatMode): String = when (beatMode) {
        BeatMode.CONTINUOUS -> "36,000 VPH"
        BeatMode.HIGH_BEAT_8HZ -> "28,800 VPH"
        BeatMode.QUARTZ_1HZ -> "QUARTZ · 1HZ"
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

    fun recordLap(nowMs: Long = System.currentTimeMillis()): ChronoLap? {
        if (!running) return null
        val total = elapsedAt(nowMs)
        val prevTotal = laps.firstOrNull()?.totalMs ?: 0L
        val lap = ChronoLap(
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

    /**
     * Authentic bezel tachymeter calculation: units/hour = 3600 / seconds
     * Valid on standard 60-second tachymeter scales for 7.2s..60.0s (500..60 units/hr).
     */
    fun tachymeterUnitsPerHour(elapsedMs: Long): Int? {
        if (elapsedMs < 7_200L || elapsedMs > 60_000L) return null
        val secs = elapsedMs / 1000.0
        return (3600.0 / secs).roundToInt()
    }
}
