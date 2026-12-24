package com.personal.standby.ui.faces

import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.WidgetType

enum class TickRateMode {
    VSYNC,
    INTERVAL_125MS,
    SECOND_ALIGNED
}

/**
 * Pure JVM-testable adaptive frame-pacing policy to minimize overnight CPU wakeups and heat.
 */
object ClockTickPolicy {

    fun resolveTickMode(
        currentPage: Int,
        selectedFace: ClockFaceId,
        beatMode: BeatMode,
        leftWidget: WidgetType,
        rightWidget: WidgetType,
        chronoRunning: Boolean,
        isOverheating: Boolean
    ): TickRateMode {
        if (isOverheating) return TickRateMode.SECOND_ALIGNED

        val analogVisible = when (currentPage) {
            0 -> selectedFace.isAnalog
            1 -> (leftWidget == WidgetType.CLOCK || rightWidget == WidgetType.CLOCK) && selectedFace.isAnalog
            else -> false
        }
        if (!analogVisible) return TickRateMode.SECOND_ALIGNED

        if (selectedFace == ClockFaceId.CHRONOGRAPH && chronoRunning && (currentPage == 0 || leftWidget == WidgetType.CLOCK || rightWidget == WidgetType.CLOCK)) {
            return TickRateMode.VSYNC
        }

        return when (beatMode) {
            BeatMode.CONTINUOUS -> TickRateMode.VSYNC
            BeatMode.HIGH_BEAT_8HZ -> TickRateMode.INTERVAL_125MS
            BeatMode.QUARTZ_1HZ -> TickRateMode.SECOND_ALIGNED
        }
    }

    /**
     * Computes delay until the next exact wall-clock second boundary.
     */
    fun millisUntilNextSecond(nowMillis: Long): Long {
        val rem = ((nowMillis % 1000L) + 1000L) % 1000L
        return (1000L - rem).coerceIn(16L, 1000L)
    }
}
