package com.personal.standby

import android.content.Intent
import com.personal.standby.alarm.AlarmJsonCodec
import com.personal.standby.alarm.AlarmScheduler
import com.personal.standby.alarm.BootReceiver
import com.personal.standby.alarm.StandByAlarm
import com.personal.standby.alarm.StandByTimer
import com.personal.standby.data.WeatherRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LumePhase3DUnitTest {

    @Test
    fun alarmAndTimerJsonCodecRoundTripsAndHandlesMalformedInput() {
        val alarms = listOf(
            StandByAlarm(
                id = 7,
                hour = 6,
                minute = 45,
                label = "Morning Run",
                enabled = true,
                repeatDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY),
                snoozeMinutes = 10
            )
        )
        val encodedAlarms = AlarmJsonCodec.encodeAlarms(alarms)
        val decodedAlarms = AlarmJsonCodec.decodeAlarms(encodedAlarms)
        assertEquals(alarms, decodedAlarms)
        assertTrue(AlarmJsonCodec.decodeAlarms("not-valid-json").isEmpty())

        val timers = listOf(
            StandByTimer(
                id = 2,
                label = "Coffee Brew",
                totalMillis = 240_000L,
                remainingMillis = 120_000L,
                isRunning = true,
                endEpochMillis = 1_900_000_000_000L
            )
        )
        val encodedTimers = AlarmJsonCodec.encodeTimers(timers)
        val decodedTimers = AlarmJsonCodec.decodeTimers(encodedTimers)
        assertEquals(timers, decodedTimers)
        assertTrue(AlarmJsonCodec.decodeTimers("{}").isEmpty())
    }

    @Test
    fun alarmSchedulerAlwaysComputesFutureTriggerMillis() {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val oneShotTrigger = AlarmScheduler.computeNextTriggerMillis(
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            repeatDays = emptySet()
        )
        assertTrue("One-shot alarm must schedule strictly in the future", oneShotTrigger > now)

        val repeatTrigger = AlarmScheduler.computeNextTriggerMillis(
            hour = 7,
            minute = 30,
            repeatDays = setOf(Calendar.MONDAY, Calendar.THURSDAY)
        )
        assertTrue("Repeating alarm must schedule strictly in the future", repeatTrigger > now)
        val triggerDow = Calendar.getInstance().apply { timeInMillis = repeatTrigger }
            .get(Calendar.DAY_OF_WEEK)
        assertTrue(triggerDow in setOf(Calendar.MONDAY, Calendar.THURSDAY))
    }

    @Test
    fun weatherWmoDescriptionsCoverCoreCodesAndFallback() {
        assertEquals("Clear", WeatherRepository.wmoDescription(0))
        assertEquals("Partly Cloudy", WeatherRepository.wmoDescription(2))
        assertEquals("Fog", WeatherRepository.wmoDescription(45))
        assertEquals("Rain", WeatherRepository.wmoDescription(63))
        assertEquals("Snow", WeatherRepository.wmoDescription(75))
        assertEquals("Thunderstorm", WeatherRepository.wmoDescription(95))
        assertEquals("Conditions", WeatherRepository.wmoDescription(999))
    }

    @Test
    fun bootReceiverRequiresUnlockedUserAndAllowedAction() {
        assertTrue(BootReceiver.shouldProcessBootBroadcast(Intent.ACTION_BOOT_COMPLETED, isUserUnlocked = true))
        assertTrue(BootReceiver.shouldProcessBootBroadcast(Intent.ACTION_TIME_CHANGED, isUserUnlocked = true))
        assertTrue(BootReceiver.shouldProcessBootBroadcast(Intent.ACTION_TIMEZONE_CHANGED, isUserUnlocked = true))

        assertFalse(BootReceiver.shouldProcessBootBroadcast(Intent.ACTION_BOOT_COMPLETED, isUserUnlocked = false))
        assertFalse(BootReceiver.shouldProcessBootBroadcast(Intent.ACTION_LOCKED_BOOT_COMPLETED, isUserUnlocked = true))
        assertFalse(BootReceiver.shouldProcessBootBroadcast("com.evil.ACTION", isUserUnlocked = true))
    }
}
