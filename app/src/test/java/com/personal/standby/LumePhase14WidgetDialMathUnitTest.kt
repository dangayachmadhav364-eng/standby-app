package com.personal.standby

import com.personal.standby.ui.components.BatteryDialMetric
import com.personal.standby.ui.components.BreathPattern
import com.personal.standby.ui.components.WeatherDialMetric
import com.personal.standby.ui.components.WidgetDialMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase14WidgetDialMathUnitTest {

    @Test
    fun batteryAndWeatherMetricEnumsCycleCorrectly() {
        assertEquals("SOC", BatteryDialMetric.PERCENT.label)
        assertEquals("POWER", BatteryDialMetric.WATTS.label)
        assertEquals("TEMP", BatteryDialMetric.TEMP.label)
        assertEquals(BatteryDialMetric.WATTS, BatteryDialMetric.PERCENT.nextMetric())
        assertEquals(BatteryDialMetric.TEMP, BatteryDialMetric.WATTS.nextMetric())
        assertEquals(BatteryDialMetric.PERCENT, BatteryDialMetric.TEMP.nextMetric())

        assertEquals("TEMP", WeatherDialMetric.TEMP.label)
        assertEquals("RAIN", WeatherDialMetric.RAIN.label)
        assertEquals("UV", WeatherDialMetric.UV.label)
        assertEquals(WeatherDialMetric.RAIN, WeatherDialMetric.TEMP.nextMetric())
        assertEquals(WeatherDialMetric.UV, WeatherDialMetric.RAIN.nextMetric())
        assertEquals(WeatherDialMetric.TEMP, WeatherDialMetric.UV.nextMetric())
    }

    @Test
    fun breathPatternCycleDurationsMatchSpecifications() {
        assertEquals("Box 4-4-4-4", BreathPattern.BOX.label)
        assertEquals(16, BreathPattern.BOX.cycleSec)
        assertEquals("4-7-8 Sleep", BreathPattern.SLEEP_478.label)
        assertEquals(19, BreathPattern.SLEEP_478.cycleSec)
        assertEquals("5-5 Calm", BreathPattern.COHERENT.label)
        assertEquals(10, BreathPattern.COHERENT.cycleSec)
    }

    @Test
    fun angleToFractionMapsClockwiseFromTwelveOClock() {
        assertEquals(0f, WidgetDialMath.angleToFraction(0f, -1f), 1e-4f)
        assertEquals(0.25f, WidgetDialMath.angleToFraction(1f, 0f), 1e-4f)
        assertEquals(0.5f, WidgetDialMath.angleToFraction(0f, 1f), 1e-4f)
        assertEquals(0.75f, WidgetDialMath.angleToFraction(-1f, 0f), 1e-4f)

        val justBeforeTwelve = WidgetDialMath.angleToFraction(-0.01f, -1f)
        assertTrue("Expected value near 1.0, got $justBeforeTwelve", justBeforeTwelve > 0.99f && justBeforeTwelve < 1f)

        assertEquals(0f, WidgetDialMath.angleToFraction(0f, 0f), 1e-6f)
        assertEquals(0f, WidgetDialMath.angleToFraction(Float.NaN, -1f), 1e-6f)
        assertEquals(0f, WidgetDialMath.angleToFraction(1f, Float.POSITIVE_INFINITY), 1e-6f)
    }

    @Test
    fun snapRotaryValueClampsAndRespectsStepSize() {
        assertEquals(1, WidgetDialMath.snapRotaryValue(0f, 1, 60))
        assertEquals(60, WidgetDialMath.snapRotaryValue(1f, 1, 60))
        assertEquals(31, WidgetDialMath.snapRotaryValue(0.5f, 1, 60))
        assertEquals(1, WidgetDialMath.snapRotaryValue(-0.5f, 1, 60))
        assertEquals(60, WidgetDialMath.snapRotaryValue(1.5f, 1, 60))
        assertEquals(1, WidgetDialMath.snapRotaryValue(Float.NaN, 1, 60))

        assertEquals(0, WidgetDialMath.snapRotaryValue(0.02f, 0, 100, step = 5))
        assertEquals(5, WidgetDialMath.snapRotaryValue(0.04f, 0, 100, step = 5))
        assertEquals(45, WidgetDialMath.snapRotaryValue(0.46f, 0, 100, step = 5))
        assertEquals(100, WidgetDialMath.snapRotaryValue(0.99f, 0, 100, step = 5))
        assertEquals(10, WidgetDialMath.snapRotaryValue(0.5f, 10, 10))
        assertEquals(10, WidgetDialMath.snapRotaryValue(0.5f, 10, 5))
    }

    @Test
    fun batteryFractionNormalizesAndClampsAllMetrics() {
        assertEquals(0f, WidgetDialMath.batteryFraction(BatteryDialMetric.PERCENT, -12, 0f, 20f), 1e-4f)
        assertEquals(0.84f, WidgetDialMath.batteryFraction(BatteryDialMetric.PERCENT, 84, 0f, 20f), 1e-4f)
        assertEquals(1f, WidgetDialMath.batteryFraction(BatteryDialMetric.PERCENT, 120, 0f, 20f), 1e-4f)

        assertEquals(0f, WidgetDialMath.batteryFraction(BatteryDialMetric.WATTS, 50, -5f, 20f), 1e-4f)
        assertEquals(0.5f, WidgetDialMath.batteryFraction(BatteryDialMetric.WATTS, 50, 32.5f, 20f), 1e-4f)
        assertEquals(1f, WidgetDialMath.batteryFraction(BatteryDialMetric.WATTS, 50, 120f, 20f), 1e-4f)
        assertEquals(0f, WidgetDialMath.batteryFraction(BatteryDialMetric.WATTS, 50, Float.NaN, 20f), 1e-4f)

        assertEquals(0f, WidgetDialMath.batteryFraction(BatteryDialMetric.TEMP, 50, 0f, 10f), 1e-4f)
        assertEquals(0.5f, WidgetDialMath.batteryFraction(BatteryDialMetric.TEMP, 50, 0f, 32.5f), 1e-4f)
        assertEquals(1f, WidgetDialMath.batteryFraction(BatteryDialMetric.TEMP, 50, 0f, 60f), 1e-4f)
        assertEquals(0f, WidgetDialMath.batteryFraction(BatteryDialMetric.TEMP, 50, 0f, Float.POSITIVE_INFINITY), 1e-4f)
    }

    @Test
    fun weatherFractionNormalizesAndHandlesMissingValues() {
        assertEquals(0f, WidgetDialMath.weatherFraction(WeatherDialMetric.TEMP, -15.0, null, null), 1e-4f)
        assertEquals(0.5f, WidgetDialMath.weatherFraction(WeatherDialMetric.TEMP, 20.0, null, null), 1e-4f)
        assertEquals(1f, WidgetDialMath.weatherFraction(WeatherDialMetric.TEMP, 52.0, null, null), 1e-4f)
        assertEquals(0f, WidgetDialMath.weatherFraction(WeatherDialMetric.TEMP, Double.NaN, null, null), 1e-4f)

        assertEquals(0f, WidgetDialMath.weatherFraction(WeatherDialMetric.RAIN, 20.0, null, null), 1e-4f)
        assertEquals(0f, WidgetDialMath.weatherFraction(WeatherDialMetric.RAIN, 20.0, -5, null), 1e-4f)
        assertEquals(0.65f, WidgetDialMath.weatherFraction(WeatherDialMetric.RAIN, 20.0, 65, null), 1e-4f)
        assertEquals(1f, WidgetDialMath.weatherFraction(WeatherDialMetric.RAIN, 20.0, 140, null), 1e-4f)

        assertEquals(0f, WidgetDialMath.weatherFraction(WeatherDialMetric.UV, 20.0, null, null), 1e-4f)
        assertEquals(0.5f, WidgetDialMath.weatherFraction(WeatherDialMetric.UV, 20.0, null, 5.5), 1e-4f)
        assertEquals(1f, WidgetDialMath.weatherFraction(WeatherDialMetric.UV, 20.0, null, 14.0), 1e-4f)
        assertEquals(0f, WidgetDialMath.weatherFraction(WeatherDialMetric.UV, 20.0, null, Double.NaN), 1e-4f)
    }

    @Test
    fun computeMoonPhaseMatchesKnownSynodicMilestones() {
        val base = WidgetDialMath.KNOWN_NEW_MOON_MS
        val synodic = WidgetDialMath.SYNODIC_MONTH_MS

        val newMoon = WidgetDialMath.computeMoonPhase(base)
        assertEquals(0.0, newMoon.phaseFraction, 1e-4)
        assertEquals(0, newMoon.illuminationPct)
        assertEquals("New Moon", newMoon.name)

        val waxingCrescent = WidgetDialMath.computeMoonPhase(base + (synodic * 0.125).toLong())
        assertEquals("Waxing Crescent", waxingCrescent.name)

        val firstQuarter = WidgetDialMath.computeMoonPhase(base + (synodic * 0.25).toLong())
        assertEquals(0.25, firstQuarter.phaseFraction, 1e-3)
        assertEquals(50, firstQuarter.illuminationPct)
        assertEquals("First Quarter", firstQuarter.name)

        val waxingGibbous = WidgetDialMath.computeMoonPhase(base + (synodic * 0.375).toLong())
        assertEquals("Waxing Gibbous", waxingGibbous.name)

        val fullMoon = WidgetDialMath.computeMoonPhase(base + (synodic * 0.5).toLong())
        assertEquals(0.5, fullMoon.phaseFraction, 1e-3)
        assertEquals(100, fullMoon.illuminationPct)
        assertEquals("Full Moon", fullMoon.name)

        val waningGibbous = WidgetDialMath.computeMoonPhase(base + (synodic * 0.625).toLong())
        assertEquals("Waning Gibbous", waningGibbous.name)

        val lastQuarter = WidgetDialMath.computeMoonPhase(base + (synodic * 0.75).toLong())
        assertEquals(0.75, lastQuarter.phaseFraction, 1e-3)
        assertEquals(50, lastQuarter.illuminationPct)
        assertEquals("Last Quarter", lastQuarter.name)

        val waningCrescent = WidgetDialMath.computeMoonPhase(base + (synodic * 0.875).toLong())
        assertEquals("Waning Crescent", waningCrescent.name)

        val beforeEpoch = WidgetDialMath.computeMoonPhase(base - (synodic * 0.25).toLong())
        assertEquals(0.75, beforeEpoch.phaseFraction, 1e-3)
        assertEquals("Last Quarter", beforeEpoch.name)
    }

    @Test
    fun computeSunArcProgressHandlesDaylightAndInvalidBounds() {
        val sunrise = 1_000_000L
        val sunset = 2_000_000L

        assertNull(WidgetDialMath.computeSunArcProgress(1_500_000L, null, sunset))
        assertNull(WidgetDialMath.computeSunArcProgress(1_500_000L, sunrise, null))
        assertNull(WidgetDialMath.computeSunArcProgress(1_500_000L, sunset, sunrise))
        assertNull(WidgetDialMath.computeSunArcProgress(1_500_000L, sunrise, sunrise))
        assertNull(WidgetDialMath.computeSunArcProgress(sunrise - 1L, sunrise, sunset))
        assertNull(WidgetDialMath.computeSunArcProgress(sunset + 1L, sunrise, sunset))

        assertEquals(0f, WidgetDialMath.computeSunArcProgress(sunrise, sunrise, sunset) ?: -1f, 1e-5f)
        assertEquals(0.5f, WidgetDialMath.computeSunArcProgress(1_500_000L, sunrise, sunset) ?: -1f, 1e-5f)
        assertEquals(1f, WidgetDialMath.computeSunArcProgress(sunset, sunrise, sunset) ?: -1f, 1e-5f)
    }

    @Test
    fun computeBreathPhaseEasesSmoothlyAndWrapsCycles() {
        // BOX 4-4-4-4
        val start = WidgetDialMath.computeBreathPhase(0L, BreathPattern.BOX)
        assertEquals("Inhale", start.phaseLabel)
        assertEquals(WidgetDialMath.BREATH_MIN_EXPANSION, start.expansion, 1e-4f)
        assertEquals(4, start.secondsLeftInPhase)

        val midInhale = WidgetDialMath.computeBreathPhase(2_000L, BreathPattern.BOX)
        assertEquals("Inhale", midInhale.phaseLabel)
        assertEquals(0.625f, midInhale.expansion, 1e-3f)
        assertEquals(2, midInhale.secondsLeftInPhase)

        val holdTop = WidgetDialMath.computeBreathPhase(4_000L, BreathPattern.BOX)
        assertEquals("Hold", holdTop.phaseLabel)
        assertEquals(WidgetDialMath.BREATH_MAX_EXPANSION, holdTop.expansion, 1e-4f)
        assertEquals(4, holdTop.secondsLeftInPhase)

        val midExhale = WidgetDialMath.computeBreathPhase(10_000L, BreathPattern.BOX)
        assertEquals("Exhale", midExhale.phaseLabel)
        assertEquals(0.625f, midExhale.expansion, 1e-3f)
        assertEquals(2, midExhale.secondsLeftInPhase)

        val holdBottom = WidgetDialMath.computeBreathPhase(12_000L, BreathPattern.BOX)
        assertEquals("Hold", holdBottom.phaseLabel)
        assertEquals(WidgetDialMath.BREATH_MIN_EXPANSION, holdBottom.expansion, 1e-4f)
        assertEquals(4, holdBottom.secondsLeftInPhase)

        val wrapped = WidgetDialMath.computeBreathPhase(16_000L, BreathPattern.BOX)
        assertEquals("Inhale", wrapped.phaseLabel)
        assertEquals(WidgetDialMath.BREATH_MIN_EXPANSION, wrapped.expansion, 1e-4f)

        // SLEEP_478 skips holdOutSec
        val sleepExhale = WidgetDialMath.computeBreathPhase(11_000L, BreathPattern.SLEEP_478)
        assertEquals("Exhale", sleepExhale.phaseLabel)
        assertEquals(8, sleepExhale.secondsLeftInPhase)
        val sleepWrap = WidgetDialMath.computeBreathPhase(19_000L, BreathPattern.SLEEP_478)
        assertEquals("Inhale", sleepWrap.phaseLabel)

        // COHERENT skips both holds
        val coherentExhale = WidgetDialMath.computeBreathPhase(5_000L, BreathPattern.COHERENT)
        assertEquals("Exhale", coherentExhale.phaseLabel)
        assertEquals(5, coherentExhale.secondsLeftInPhase)
        val coherentWrap = WidgetDialMath.computeBreathPhase(10_000L, BreathPattern.COHERENT)
        assertEquals("Inhale", coherentWrap.phaseLabel)

        // Negative elapsedMs safely clamps to 0
        val neg = WidgetDialMath.computeBreathPhase(-500L, BreathPattern.BOX)
        assertEquals("Inhale", neg.phaseLabel)
        assertEquals(WidgetDialMath.BREATH_MIN_EXPANSION, neg.expansion, 1e-4f)
    }
}
