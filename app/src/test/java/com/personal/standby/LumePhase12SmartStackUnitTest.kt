package com.personal.standby

import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.pages.SmartStackInputs
import com.personal.standby.ui.pages.SmartStackPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase12SmartStackUnitTest {

    @Test
    fun recommendWidgetReturnsNullWhenNoContextualSignalIsActive() {
        val inputs = SmartStackInputs(
            isOverheating = false,
            isMediaPlaying = false,
            hasImminentEventWithin30Min = false,
            precipProbabilityPct = 49,
            isFastCharging = false
        )
        assertNull(SmartStackPolicy.recommendWidget(inputs))
    }

    @Test
    fun overheatingBeatsEveryOtherSignal() {
        val inputs = SmartStackInputs(
            isOverheating = true,
            isMediaPlaying = true,
            hasImminentEventWithin30Min = true,
            precipProbabilityPct = 95,
            isFastCharging = true
        )
        assertEquals(WidgetType.BATTERY, SmartStackPolicy.recommendWidget(inputs))
    }

    @Test
    fun mediaPlayingBeatsCalendarWeatherAndFastCharging() {
        val inputs = SmartStackInputs(
            isOverheating = false,
            isMediaPlaying = true,
            hasImminentEventWithin30Min = true,
            precipProbabilityPct = 90,
            isFastCharging = true
        )
        assertEquals(WidgetType.MEDIA, SmartStackPolicy.recommendWidget(inputs))
    }

    @Test
    fun imminentEventBeatsRainAndFastCharging() {
        val inputs = SmartStackInputs(
            isOverheating = false,
            isMediaPlaying = false,
            hasImminentEventWithin30Min = true,
            precipProbabilityPct = 80,
            isFastCharging = true
        )
        assertEquals(WidgetType.CALENDAR, SmartStackPolicy.recommendWidget(inputs))
    }

    @Test
    fun highPrecipitationBeatsFastChargingAndUsesInclusive50Threshold() {
        val atThreshold = SmartStackInputs(
            precipProbabilityPct = 50,
            isFastCharging = true
        )
        val belowThreshold = SmartStackInputs(
            precipProbabilityPct = 49,
            isFastCharging = true
        )
        assertEquals(WidgetType.WEATHER, SmartStackPolicy.recommendWidget(atThreshold))
        assertEquals(WidgetType.BATTERY, SmartStackPolicy.recommendWidget(belowThreshold))
    }

    @Test
    fun fastChargingPromotesBatteryWhenHigherSignalsAreInactive() {
        val inputs = SmartStackInputs(isFastCharging = true)
        assertEquals(WidgetType.BATTERY, SmartStackPolicy.recommendWidget(inputs))
        assertTrue(SmartStackPolicy.isFastChargingWatts(15.0f))
        assertTrue(SmartStackPolicy.isFastChargingWatts(27.5f))
        assertFalse(SmartStackPolicy.isFastChargingWatts(14.9f))
        assertFalse(SmartStackPolicy.isFastChargingWatts(Float.NaN))
    }

    @Test
    fun manualSwipeOverrideRespectsTenMinuteCooldown() {
        val cooldown = 10 * 60_000L
        val lastSwipe = 1_000_000L

        assertTrue(SmartStackPolicy.shouldAutoSwitch(nowMs = 500_000L, lastManualSwipeMs = 0L))
        assertFalse(SmartStackPolicy.shouldAutoSwitch(nowMs = lastSwipe, lastManualSwipeMs = lastSwipe))
        assertFalse(
            SmartStackPolicy.shouldAutoSwitch(
                nowMs = lastSwipe + cooldown - 1L,
                lastManualSwipeMs = lastSwipe
            )
        )
        assertTrue(
            SmartStackPolicy.shouldAutoSwitch(
                nowMs = lastSwipe + cooldown,
                lastManualSwipeMs = lastSwipe
            )
        )
        assertTrue(
            SmartStackPolicy.shouldAutoSwitch(
                nowMs = lastSwipe + cooldown + 60_000L,
                lastManualSwipeMs = lastSwipe
            )
        )
        // Clock skew backwards keeps cooldown active rather than fighting user
        assertFalse(
            SmartStackPolicy.shouldAutoSwitch(
                nowMs = lastSwipe - 5_000L,
                lastManualSwipeMs = lastSwipe
            )
        )
        // Zero cooldown disables manual override delay
        assertTrue(
            SmartStackPolicy.shouldAutoSwitch(
                nowMs = lastSwipe,
                lastManualSwipeMs = lastSwipe,
                cooldownMs = 0L
            )
        )
    }

    @Test
    fun isEventImminentChecksWindowAllDayAndCompletion() {
        val now = 10_000_000L
        val thirtyMin = 30 * 60_000L

        // Starts in exactly 30 min
        assertTrue(SmartStackPolicy.isEventImminent(now + thirtyMin, now + 2 * thirtyMin, false, now))
        // Starts in 30 min + 1 ms
        assertFalse(SmartStackPolicy.isEventImminent(now + thirtyMin + 1L, now + 2 * thirtyMin, false, now))
        // Ongoing event
        assertTrue(SmartStackPolicy.isEventImminent(now - 5 * 60_000L, now + 25 * 60_000L, false, now))
        // Already ended event
        assertFalse(SmartStackPolicy.isEventImminent(now - 60 * 60_000L, now, false, now))
        // All-day event ignored
        assertFalse(SmartStackPolicy.isEventImminent(now, now + 86_400_000L, true, now))
    }

    @Test
    fun leftFallbackAvoidsDuplicateOnlyWhenStacksCollide() {
        assertNull(SmartStackPolicy.recommendLeftFallback(WidgetType.CLOCK, null))
        assertNull(SmartStackPolicy.recommendLeftFallback(WidgetType.CLOCK, WidgetType.MEDIA))
        assertEquals(
            WidgetType.CLOCK,
            SmartStackPolicy.recommendLeftFallback(WidgetType.MEDIA, WidgetType.MEDIA)
        )
        assertEquals(
            WidgetType.CALENDAR,
            SmartStackPolicy.recommendLeftFallback(WidgetType.CLOCK, WidgetType.CLOCK)
        )
    }
}
