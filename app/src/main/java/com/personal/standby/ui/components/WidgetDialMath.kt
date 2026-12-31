package com.personal.standby.ui.components

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Display metrics selectable on [BatteryGaugeDial].
 */
enum class BatteryDialMetric(val label: String) {
    PERCENT("SOC"),
    WATTS("POWER"),
    TEMP("TEMP");

    /** Cycles PERCENT -> WATTS -> TEMP -> PERCENT. */
    fun nextMetric(): BatteryDialMetric = when (this) {
        PERCENT -> WATTS
        WATTS -> TEMP
        TEMP -> PERCENT
    }
}

/**
 * Display metrics selectable on [WeatherArcDial].
 */
enum class WeatherDialMetric(val label: String) {
    TEMP("TEMP"),
    RAIN("RAIN"),
    UV("UV");

    /** Cycles TEMP -> RAIN -> UV -> TEMP. */
    fun nextMetric(): WeatherDialMetric = when (this) {
        TEMP -> RAIN
        RAIN -> UV
        UV -> TEMP
    }
}

/**
 * Guided breathing cadences supported by [BreathingPaceDial].
 */
enum class BreathPattern(
    val label: String,
    val inhaleSec: Int,
    val holdInSec: Int,
    val exhaleSec: Int,
    val holdOutSec: Int
) {
    BOX("Box 4-4-4-4", 4, 4, 4, 4),
    SLEEP_478("4-7-8 Sleep", 4, 7, 8, 0),
    COHERENT("5-5 Calm", 5, 0, 5, 0);

    val cycleSec: Int
        get() = inhaleSec + holdInSec + exhaleSec + holdOutSec
}

/**
 * Instantaneous breathing guide animation state for a given elapsed duration.
 */
data class BreathPhaseState(
    val phaseLabel: String,
    val expansion: Float,
    val secondsLeftInPhase: Int,
    val progressInPhase: Float
)

/**
 * Lunar illumination and phase metadata computed from a synodic month epoch.
 */
data class MoonPhaseInfo(
    val phaseFraction: Double,
    val illuminationPct: Int,
    val name: String
)

/**
 * Pure-JVM geometric, telemetry normalization, astronomical, and breathing math
 * shared by Lume's horological bedside dials and unit tests.
 */
object WidgetDialMath {

    const val KNOWN_NEW_MOON_MS: Long = 947_182_440_000L // 2000-01-06T18:14:00Z
    const val SYNODIC_MONTH_MS: Double = 29.53058867 * 86_400_000.0

    const val BREATH_MIN_EXPANSION: Float = 0.25f
    const val BREATH_MAX_EXPANSION: Float = 1.0f

    private const val MIN_BATTERY_TEMP_C = 15f
    private const val BATTERY_TEMP_SPAN_C = 35f
    private const val MAX_BATTERY_WATTS = 65f

    private const val MIN_WEATHER_TEMP_C = -5.0
    private const val WEATHER_TEMP_SPAN_C = 50.0
    private const val MAX_UV_INDEX = 11.0

    /**
     * Maps a pointer vector `(dx, dy)` relative to dial center onto `[0f, 1f)`,
     * where 12 o'clock `(0, -1)` is `0f` advancing clockwise.
     */
    fun angleToFraction(dx: Float, dy: Float): Float {
        if (!dx.isFinite() || !dy.isFinite()) return 0f
        if (dx == 0f && dy == 0f) return 0f
        val raw = (atan2(dy.toDouble(), dx.toDouble()) + PI / 2.0) / (2.0 * PI)
        val wrapped = ((raw % 1.0) + 1.0) % 1.0
        val result = wrapped.toFloat()
        return if (result >= 1f || !result.isFinite()) 0f else result
    }

    /**
     * Snaps a normalized dial fraction `[0f, 1f]` onto an integer range stepped by [step].
     */
    fun snapRotaryValue(
        fraction: Float,
        minValue: Int,
        maxValue: Int,
        step: Int = 1
    ): Int {
        if (maxValue <= minValue) return minValue
        val safeStep = step.coerceAtLeast(1)
        val clamped = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        val raw = minValue + clamped * (maxValue - minValue)
        val snappedOffset = ((raw - minValue) / safeStep).roundToInt() * safeStep
        return (minValue + snappedOffset).coerceIn(minValue, maxValue)
    }

    /**
     * Normalizes battery telemetry for [metric] onto `[0f, 1f]`.
     */
    fun batteryFraction(
        metric: BatteryDialMetric,
        percent: Int,
        watts: Float,
        tempC: Float
    ): Float = when (metric) {
        BatteryDialMetric.PERCENT -> (percent / 100f).coerceIn(0f, 1f)
        BatteryDialMetric.WATTS ->
            if (!watts.isFinite()) 0f else (watts / MAX_BATTERY_WATTS).coerceIn(0f, 1f)
        BatteryDialMetric.TEMP ->
            if (!tempC.isFinite()) 0f else ((tempC - MIN_BATTERY_TEMP_C) / BATTERY_TEMP_SPAN_C).coerceIn(0f, 1f)
    }

    /**
     * Normalizes weather telemetry for [metric] onto `[0f, 1f]`.
     */
    fun weatherFraction(
        metric: WeatherDialMetric,
        tempC: Double,
        precipPct: Int?,
        uvIndex: Double?
    ): Float = when (metric) {
        WeatherDialMetric.TEMP ->
            if (!tempC.isFinite()) 0f
            else ((tempC - MIN_WEATHER_TEMP_C) / WEATHER_TEMP_SPAN_C).toFloat().coerceIn(0f, 1f)
        WeatherDialMetric.RAIN -> ((precipPct ?: 0) / 100f).coerceIn(0f, 1f)
        WeatherDialMetric.UV -> {
            val uv = uvIndex ?: 0.0
            if (!uv.isFinite()) 0f else (uv / MAX_UV_INDEX).toFloat().coerceIn(0f, 1f)
        }
    }

    /**
     * Computes lunar phase fraction `[0.0, 1.0)`, illumination percentage `[0, 100]`,
     * and standard 8-bucket phase name using the mean synodic month from 2000-01-06T18:14:00Z.
     */
    fun computeMoonPhase(epochMillis: Long): MoonPhaseInfo {
        val deltaMs = (epochMillis - KNOWN_NEW_MOON_MS).toDouble()
        val raw = (deltaMs % SYNODIC_MONTH_MS) / SYNODIC_MONTH_MS
        val phase = ((raw % 1.0) + 1.0) % 1.0
        val normalizedPhase = if (phase >= 1.0 || !phase.isFinite()) 0.0 else phase
        val illumination = 0.5 * (1.0 - cos(2.0 * PI * normalizedPhase))
        val illuminationPct = (illumination * 100.0).roundToInt().coerceIn(0, 100)
        val name = when {
            normalizedPhase < 0.0625 || normalizedPhase >= 0.9375 -> "New Moon"
            normalizedPhase < 0.1875 -> "Waxing Crescent"
            normalizedPhase < 0.3125 -> "First Quarter"
            normalizedPhase < 0.4375 -> "Waxing Gibbous"
            normalizedPhase < 0.5625 -> "Full Moon"
            normalizedPhase < 0.6875 -> "Waning Gibbous"
            normalizedPhase < 0.8125 -> "Last Quarter"
            else -> "Waning Crescent"
        }
        return MoonPhaseInfo(
            phaseFraction = normalizedPhase,
            illuminationPct = illuminationPct,
            name = name
        )
    }

    /**
     * Returns clamped daylight arc progress `[0f, 1f]` when [nowMs] lies inside
     * `[sunriseMs, sunsetMs]` and the range is valid; otherwise `null`.
     */
    fun computeSunArcProgress(
        nowMs: Long,
        sunriseMs: Long?,
        sunsetMs: Long?
    ): Float? {
        if (sunriseMs == null || sunsetMs == null) return null
        if (sunsetMs <= sunriseMs) return null
        if (nowMs < sunriseMs || nowMs > sunsetMs) return null
        val span = (sunsetMs - sunriseMs).toDouble()
        return ((nowMs - sunriseMs).toDouble() / span).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Computes smooth cosine-eased breathing guidance state for [elapsedMs] inside [pattern].
     */
    fun computeBreathPhase(elapsedMs: Long, pattern: BreathPattern): BreathPhaseState {
        val cycleSec = pattern.cycleSec.coerceAtLeast(1)
        val cycleMs = cycleSec * 1000L
        val safeElapsed = elapsedMs.coerceAtLeast(0L)
        var cursorMs = safeElapsed % cycleMs

        val inhaleMs = pattern.inhaleSec.coerceAtLeast(0) * 1000L
        if (inhaleMs > 0L) {
            if (cursorMs < inhaleMs) {
                val progress = (cursorMs.toFloat() / inhaleMs.toFloat()).coerceIn(0f, 1f)
                val eased = (0.5 - 0.5 * cos(PI * progress)).toFloat()
                val expansion = BREATH_MIN_EXPANSION +
                    (BREATH_MAX_EXPANSION - BREATH_MIN_EXPANSION) * eased
                val secondsLeft = ceil((inhaleMs - cursorMs) / 1000.0)
                    .toInt()
                    .coerceIn(1, pattern.inhaleSec)
                return BreathPhaseState("Inhale", expansion, secondsLeft, progress)
            }
            cursorMs -= inhaleMs
        }

        val holdInMs = pattern.holdInSec.coerceAtLeast(0) * 1000L
        if (holdInMs > 0L) {
            if (cursorMs < holdInMs) {
                val progress = (cursorMs.toFloat() / holdInMs.toFloat()).coerceIn(0f, 1f)
                val secondsLeft = ceil((holdInMs - cursorMs) / 1000.0)
                    .toInt()
                    .coerceIn(1, pattern.holdInSec)
                return BreathPhaseState("Hold", BREATH_MAX_EXPANSION, secondsLeft, progress)
            }
            cursorMs -= holdInMs
        }

        val exhaleMs = pattern.exhaleSec.coerceAtLeast(0) * 1000L
        if (exhaleMs > 0L) {
            if (cursorMs < exhaleMs) {
                val progress = (cursorMs.toFloat() / exhaleMs.toFloat()).coerceIn(0f, 1f)
                val eased = (0.5 + 0.5 * cos(PI * progress)).toFloat()
                val expansion = BREATH_MIN_EXPANSION +
                    (BREATH_MAX_EXPANSION - BREATH_MIN_EXPANSION) * eased
                val secondsLeft = ceil((exhaleMs - cursorMs) / 1000.0)
                    .toInt()
                    .coerceIn(1, pattern.exhaleSec)
                return BreathPhaseState("Exhale", expansion, secondsLeft, progress)
            }
            cursorMs -= exhaleMs
        }

        val holdOutMs = pattern.holdOutSec.coerceAtLeast(0) * 1000L
        if (holdOutMs > 0L) {
            val clampedCursor = cursorMs.coerceIn(0L, holdOutMs - 1L)
            val progress = (clampedCursor.toFloat() / holdOutMs.toFloat()).coerceIn(0f, 1f)
            val secondsLeft = ceil((holdOutMs - clampedCursor) / 1000.0)
                .toInt()
                .coerceIn(1, pattern.holdOutSec)
            return BreathPhaseState("Hold", BREATH_MIN_EXPANSION, secondsLeft, progress)
        }

        return BreathPhaseState("Inhale", BREATH_MIN_EXPANSION, pattern.inhaleSec.coerceAtLeast(1), 0f)
    }
}
