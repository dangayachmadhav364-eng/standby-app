package com.personal.standby.ui.pages

import com.personal.standby.prefs.WidgetType

/**
 * Pure JVM snapshot of bedside signals used by [SmartStackPolicy] to decide
 * whether Smart Rotate should promote a contextual widget on the right stack.
 */
data class SmartStackInputs(
    val isOverheating: Boolean = false,
    val isMediaPlaying: Boolean = false,
    val hasImminentEventWithin30Min: Boolean = false,
    val precipProbabilityPct: Int = 0,
    val isFastCharging: Boolean = false
)

/**
 * Pure JVM Smart Stack recommendation policy (zero Android/Compose imports).
 *
 * Priority order for the right stack:
 * 1. [WidgetType.BATTERY] when overheating
 * 2. [WidgetType.MEDIA] when media is actively playing
 * 3. [WidgetType.CALENDAR] when a non-all-day event is imminent within 30 min (or ongoing)
 * 4. [WidgetType.WEATHER] when precipitation probability is >= 50%
 * 5. [WidgetType.BATTERY] when fast charging
 * 6. `null` to keep the user's current widget
 */
object SmartStackPolicy {

    const val DEFAULT_MANUAL_OVERRIDE_COOLDOWN_MS: Long = 10 * 60_000L
    const val IMMINENT_EVENT_WINDOW_MS: Long = 30 * 60_000L
    const val HIGH_PRECIP_THRESHOLD_PCT: Int = 50
    const val FAST_CHARGING_WATTS_THRESHOLD: Float = 15.0f

    fun recommendWidget(inputs: SmartStackInputs): WidgetType? = when {
        inputs.isOverheating -> WidgetType.BATTERY
        inputs.isMediaPlaying -> WidgetType.MEDIA
        inputs.hasImminentEventWithin30Min -> WidgetType.CALENDAR
        inputs.precipProbabilityPct >= HIGH_PRECIP_THRESHOLD_PCT -> WidgetType.WEATHER
        inputs.isFastCharging -> WidgetType.BATTERY
        else -> null
    }

    /**
     * Optional fallback for the left stack so both stacks do not duplicate the same widget
     * if Smart Rotate promotes a widget matching [currentLeft].
     * Returns `null` when [currentLeft] can remain unchanged.
     */
    fun recommendLeftFallback(
        currentLeft: WidgetType,
        recommendedRight: WidgetType?
    ): WidgetType? {
        if (recommendedRight == null || currentLeft != recommendedRight) return null
        return if (recommendedRight == WidgetType.CLOCK) WidgetType.CALENDAR else WidgetType.CLOCK
    }

    /**
     * Returns `true` when Smart Rotate is allowed to auto-switch without fighting a recent
     * manual swipe or cycle tap.
     */
    fun shouldAutoSwitch(
        nowMs: Long,
        lastManualSwipeMs: Long,
        cooldownMs: Long = DEFAULT_MANUAL_OVERRIDE_COOLDOWN_MS
    ): Boolean {
        if (cooldownMs <= 0L) return true
        if (lastManualSwipeMs <= 0L) return true
        if (nowMs < lastManualSwipeMs) return false
        return (nowMs - lastManualSwipeMs) >= cooldownMs
    }

    /**
     * Returns `true` if a non-all-day event has not ended yet and starts within [windowMs]
     * of [nowMillis] (or is already in progress).
     */
    fun isEventImminent(
        startMillis: Long,
        endMillis: Long,
        allDay: Boolean,
        nowMillis: Long,
        windowMs: Long = IMMINENT_EVENT_WINDOW_MS
    ): Boolean {
        if (allDay) return false
        if (endMillis <= nowMillis) return false
        return startMillis <= nowMillis + windowMs
    }

    /**
     * Returns `true` when measured charging power meets or exceeds the fast-charging threshold.
     */
    fun isFastChargingWatts(watts: Float): Boolean =
        watts.isFinite() && watts >= FAST_CHARGING_WATTS_THRESHOLD
}
