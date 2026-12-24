package com.personal.standby

import com.personal.standby.overlay.LaunchTarget
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.TimeFormatMode
import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.faces.ClockTickPolicy
import com.personal.standby.ui.faces.TickRateMode
import com.personal.standby.ui.faces.TimeFormatHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase3BUnitTest {

    @Test
    fun tickPolicyThrottlesOnDigitalNonClockAndOverheat() {
        // Analog sweep on clocks page -> VSYNC
        assertEquals(
            TickRateMode.VSYNC,
            ClockTickPolicy.resolveTickMode(
                currentPage = 0,
                selectedFace = ClockFaceId.CLASSIC,
                beatMode = BeatMode.CONTINUOUS,
                leftWidget = WidgetType.WEATHER,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = false,
                isOverheating = false
            )
        )

        // Analog 8Hz -> 125ms
        assertEquals(
            TickRateMode.INTERVAL_125MS,
            ClockTickPolicy.resolveTickMode(
                currentPage = 0,
                selectedFace = ClockFaceId.RAILWAY,
                beatMode = BeatMode.HIGH_BEAT_8HZ,
                leftWidget = WidgetType.WEATHER,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = false,
                isOverheating = false
            )
        )

        // Analog 1Hz -> SECOND_ALIGNED
        assertEquals(
            TickRateMode.SECOND_ALIGNED,
            ClockTickPolicy.resolveTickMode(
                currentPage = 0,
                selectedFace = ClockFaceId.ROMAN,
                beatMode = BeatMode.QUARTZ_1HZ,
                leftWidget = WidgetType.WEATHER,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = false,
                isOverheating = false
            )
        )

        // Running chronograph overrides 1Hz to VSYNC when visible
        assertEquals(
            TickRateMode.VSYNC,
            ClockTickPolicy.resolveTickMode(
                currentPage = 0,
                selectedFace = ClockFaceId.CHRONOGRAPH,
                beatMode = BeatMode.QUARTZ_1HZ,
                leftWidget = WidgetType.WEATHER,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = true,
                isOverheating = false
            )
        )

        // Digital face -> SECOND_ALIGNED even if beatMode is CONTINUOUS
        assertEquals(
            TickRateMode.SECOND_ALIGNED,
            ClockTickPolicy.resolveTickMode(
                currentPage = 0,
                selectedFace = ClockFaceId.FLIP_CLOCK,
                beatMode = BeatMode.CONTINUOUS,
                leftWidget = WidgetType.CLOCK,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = false,
                isOverheating = false
            )
        )

        // Widgets page with Clock widget honors beatMode; without Clock drops to SECOND_ALIGNED
        assertEquals(
            TickRateMode.INTERVAL_125MS,
            ClockTickPolicy.resolveTickMode(
                currentPage = 1,
                selectedFace = ClockFaceId.FLIP_CLOCK,
                beatMode = BeatMode.HIGH_BEAT_8HZ,
                leftWidget = WidgetType.CLOCK,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = false,
                isOverheating = false
            )
        )
        assertEquals(
            TickRateMode.SECOND_ALIGNED,
            ClockTickPolicy.resolveTickMode(
                currentPage = 1,
                selectedFace = ClockFaceId.CHRONOGRAPH,
                beatMode = BeatMode.CONTINUOUS,
                leftWidget = WidgetType.WEATHER,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = true,
                isOverheating = false
            )
        )

        // Media & Photos pages always drop to SECOND_ALIGNED
        assertEquals(
            TickRateMode.SECOND_ALIGNED,
            ClockTickPolicy.resolveTickMode(
                currentPage = 2,
                selectedFace = ClockFaceId.CLASSIC,
                beatMode = BeatMode.CONTINUOUS,
                leftWidget = WidgetType.CLOCK,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = true,
                isOverheating = false
            )
        )

        // Overheat guard forces SECOND_ALIGNED regardless of face or chrono
        assertEquals(
            TickRateMode.SECOND_ALIGNED,
            ClockTickPolicy.resolveTickMode(
                currentPage = 0,
                selectedFace = ClockFaceId.CHRONOGRAPH,
                beatMode = BeatMode.CONTINUOUS,
                leftWidget = WidgetType.CLOCK,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = true,
                isOverheating = true
            )
        )
    }

    @Test
    fun millisUntilNextSecondAlignsCleanly() {
        assertEquals(1000L, ClockTickPolicy.millisUntilNextSecond(5_000L))
        assertEquals(750L, ClockTickPolicy.millisUntilNextSecond(5_250L))
        assertEquals(16L, ClockTickPolicy.millisUntilNextSecond(5_999L))
    }

    @Test
    fun timeFormatHelperHandlesMidnightNoonAndAmPmBoundaries() {
        assertTrue(TimeFormatHelper.resolveUse24Hour(TimeFormatMode.HOUR_24, systemIs24Hour = false))
        assertFalse(TimeFormatHelper.resolveUse24Hour(TimeFormatMode.HOUR_12, systemIs24Hour = true))
        assertTrue(TimeFormatHelper.resolveUse24Hour(TimeFormatMode.SYSTEM, systemIs24Hour = true))
        assertFalse(TimeFormatHelper.resolveUse24Hour(TimeFormatMode.SYSTEM, systemIs24Hour = false))

        // Midnight 00:05:09 in 12h -> 12:05:09 AM
        val midnight12 = TimeFormatHelper.formatClockComponents(0, 5, 9, use24Hour = false)
        assertEquals("12", midnight12.hourTwoDigit)
        assertEquals("12", midnight12.hourCompact)
        assertEquals("05", midnight12.minute)
        assertEquals("09", midnight12.second)
        assertEquals("AM", midnight12.amPm)

        // Noon 12:30:00 in 12h -> 12:30:00 PM
        val noon12 = TimeFormatHelper.formatClockComponents(12, 30, 0, use24Hour = false)
        assertEquals("12", noon12.hourTwoDigit)
        assertEquals("PM", noon12.amPm)

        // 13:07:45 in 12h -> twoDigit="01", compact="1", PM
        val afternoon12 = TimeFormatHelper.formatClockComponents(13, 7, 45, use24Hour = false)
        assertEquals("01", afternoon12.hourTwoDigit)
        assertEquals("1", afternoon12.hourCompact)
        assertEquals("07", afternoon12.minute)
        assertEquals("PM", afternoon12.amPm)

        // 00:05:09 in 24h -> 00:05:09, null amPm
        val midnight24 = TimeFormatHelper.formatClockComponents(0, 5, 9, use24Hour = true)
        assertEquals("00", midnight24.hourTwoDigit)
        assertEquals("00", midnight24.hourCompact)
        assertNull(midnight24.amPm)
    }

    @Test
    fun launchRouterSelectsOverlayOnlyWhenEnabledPermittedAndUnlocked() {
        assertEquals(
            LaunchTarget.OVERLAY_SERVICE,
            LumeLaunchRouter.resolveLaunchTarget(
                overlayEnabled = true,
                canDrawOverlays = true,
                isDeviceLocked = false
            )
        )
        // Locked device falls back to showWhenLocked LumeActivity
        assertEquals(
            LaunchTarget.LUME_ACTIVITY,
            LumeLaunchRouter.resolveLaunchTarget(
                overlayEnabled = true,
                canDrawOverlays = true,
                isDeviceLocked = true
            )
        )
        // Missing permission or toggle off falls back to LumeActivity
        assertEquals(
            LaunchTarget.LUME_ACTIVITY,
            LumeLaunchRouter.resolveLaunchTarget(
                overlayEnabled = true,
                canDrawOverlays = false,
                isDeviceLocked = false
            )
        )
        assertEquals(
            LaunchTarget.LUME_ACTIVITY,
            LumeLaunchRouter.resolveLaunchTarget(
                overlayEnabled = false,
                canDrawOverlays = true,
                isDeviceLocked = false
            )
        )
    }
}
