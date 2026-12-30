package com.personal.standby.alarm

import kotlin.math.roundToInt

data class SunriseRampState(
    val active: Boolean,
    val progress: Float,
    val targetBrightness: Float,
    val argbColor: Long,
    val minutesUntilAlarm: Int
)

/**
 * Pure JVM policy computing the pre-alarm sunrise wake-up ramp state.
 * Smoothly eases brightness and color temperature from deep crimson -> warm ember
 * -> sunrise amber -> soft warm gold over the configured window before an alarm.
 */
object SunriseRampPolicy {

    const val DEFAULT_RAMP_DURATION_MINUTES: Int = 8
    const val DEFAULT_MAX_BRIGHTNESS: Float = 0.75f

    const val COLOR_DEEP_CRIMSON: Long = 0xFF2B0806L
    const val COLOR_WARM_EMBER: Long = 0xFF9C2E0EL
    const val COLOR_SUNRISE_AMBER: Long = 0xFFFF9F0AL
    const val COLOR_WARM_GOLD: Long = 0xFFFFD07BL

    private val COLOR_STOPS: LongArray = longArrayOf(
        COLOR_DEEP_CRIMSON,
        COLOR_WARM_EMBER,
        COLOR_SUNRISE_AMBER,
        COLOR_WARM_GOLD
    )

    val INACTIVE = SunriseRampState(
        active = false,
        progress = 0f,
        targetBrightness = 0f,
        argbColor = COLOR_DEEP_CRIMSON,
        minutesUntilAlarm = 0
    )

    fun evaluate(
        nowMillis: Long,
        nextAlarmEpochMs: Long?,
        enabled: Boolean,
        rampDurationMinutes: Int = DEFAULT_RAMP_DURATION_MINUTES,
        maxBrightness: Float = DEFAULT_MAX_BRIGHTNESS
    ): SunriseRampState {
        if (!enabled || nextAlarmEpochMs == null || rampDurationMinutes <= 0) {
            return INACTIVE
        }

        val windowMs = rampDurationMinutes.toLong() * 60_000L
        val remainingMs = nextAlarmEpochMs - nowMillis
        if (remainingMs < 0L || remainingMs > windowMs) {
            return INACTIVE
        }

        val clampedMaxBrightness = if (maxBrightness.isFinite()) {
            maxBrightness.coerceIn(0f, 1f)
        } else {
            0f
        }

        val linearFraction = (1.0 - (remainingMs.toDouble() / windowMs.toDouble()))
            .toFloat()
            .coerceIn(0f, 1f)
        // Smooth quadratic ease-in: stays gentle early in the window and lifts warmly near wake time.
        val progress = (linearFraction * linearFraction).coerceIn(0f, 1f)
        val targetBrightness = (progress * clampedMaxBrightness).coerceIn(0f, 1f)
        val argbColor = interpolateColor(progress)
        val minutesUntilAlarm = if (remainingMs == 0L) {
            0
        } else {
            ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
        }

        return SunriseRampState(
            active = true,
            progress = progress,
            targetBrightness = targetBrightness,
            argbColor = argbColor,
            minutesUntilAlarm = minutesUntilAlarm
        )
    }

    /**
     * Interpolates across deep crimson -> warm ember -> sunrise amber -> soft warm gold.
     */
    fun interpolateColor(progress: Float): Long {
        val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        val segmentCount = COLOR_STOPS.size - 1
        val scaled = t * segmentCount
        val idx = scaled.toInt().coerceIn(0, segmentCount - 1)
        val localT = (scaled - idx).coerceIn(0f, 1f)
        return lerpArgb(COLOR_STOPS[idx], COLOR_STOPS[idx + 1], localT)
    }

    private fun lerpArgb(startArgb: Long, endArgb: Long, t: Float): Long {
        val sr = ((startArgb shr 16) and 0xFFL).toInt()
        val sg = ((startArgb shr 8) and 0xFFL).toInt()
        val sb = (startArgb and 0xFFL).toInt()

        val er = ((endArgb shr 16) and 0xFFL).toInt()
        val eg = ((endArgb shr 8) and 0xFFL).toInt()
        val eb = (endArgb and 0xFFL).toInt()

        val r = (sr + (er - sr) * t).roundToInt().coerceIn(0, 255)
        val g = (sg + (eg - sg) * t).roundToInt().coerceIn(0, 255)
        val b = (sb + (eb - sb) * t).roundToInt().coerceIn(0, 255)

        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }
}
