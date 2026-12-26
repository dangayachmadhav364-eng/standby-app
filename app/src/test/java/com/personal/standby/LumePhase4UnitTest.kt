package com.personal.standby

import com.personal.standby.charging.UnplugKillswitchPolicy
import com.personal.standby.data.ReleaseUpdateChecker
import com.personal.standby.data.WeatherRepository
import com.personal.standby.media.SleepTimerManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase4UnitTest {

    @Test
    fun unplugKillswitchPolicyEnforcesImmediateKillAnd20sAutoResumeWindow() {
        // Disconnect while plugged -> kill; never plugged -> do not kill
        assertTrue(UnplugKillswitchPolicy.shouldKillOnBatteryUpdate(wasPlugged = true, currentPluggedType = 0))
        assertFalse(UnplugKillswitchPolicy.shouldKillOnBatteryUpdate(wasPlugged = true, currentPluggedType = 1))
        assertFalse(UnplugKillswitchPolicy.shouldKillOnBatteryUpdate(wasPlugged = false, currentPluggedType = 0))

        // Under 20 seconds (< 20_000 ms) -> silent auto-resume
        val killAt = 1_700_000_000_000L
        assertTrue(UnplugKillswitchPolicy.shouldAutoResume(killAt, killAt))
        assertTrue(UnplugKillswitchPolicy.shouldAutoResume(killAt, killAt + 5_000L))
        assertTrue(UnplugKillswitchPolicy.shouldAutoResume(killAt, killAt + 19_999L))

        // At or beyond 20 seconds, or unrecorded / clock-skewed -> do not auto-resume
        assertFalse(UnplugKillswitchPolicy.shouldAutoResume(killAt, killAt + 20_000L))
        assertFalse(UnplugKillswitchPolicy.shouldAutoResume(killAt, killAt + 25_000L))
        assertFalse(UnplugKillswitchPolicy.shouldAutoResume(0L, killAt))
        assertFalse(UnplugKillswitchPolicy.shouldAutoResume(killAt, killAt - 1L))
    }

    @Test
    fun releaseUpdateCheckerComparesSemverAndValidatesGitHubPayload() {
        assertTrue(ReleaseUpdateChecker.isNewerVersion("v2.6.0", "2.5.0"))
        assertTrue(ReleaseUpdateChecker.isNewerVersion("v2.10.0", "2.5.0"))
        assertTrue(ReleaseUpdateChecker.isNewerVersion("v2.5.1", "2.5.0"))
        assertTrue(ReleaseUpdateChecker.isNewerVersion("v3.0.0", "2.9.9"))

        assertFalse(ReleaseUpdateChecker.isNewerVersion("v2.5.0", "2.5.0"))
        assertFalse(ReleaseUpdateChecker.isNewerVersion("v2.4.0", "2.5.0"))
        assertFalse(ReleaseUpdateChecker.isNewerVersion("invalid", "2.5.0"))

        val validJson = """
            {
              "tag_name": "v2.6.0",
              "name": "Lume v2.6.0",
              "html_url": "https://github.com/dangayachmadhav364-eng/standby-app/releases/tag/v2.6.0",
              "body": "## Highlights\n- Faster night mode\n- New dial",
              "assets": [
                {
                  "name": "Lume-v2.6.0.apk",
                  "browser_download_url": "https://github.com/dangayachmadhav364-eng/standby-app/releases/download/v2.6.0/Lume-v2.6.0.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = ReleaseUpdateChecker.parseLatestReleaseJson(validJson, "2.5.0")
        assertNotNull(parsed)
        assertEquals("v2.6.0", parsed!!.tagName)
        assertTrue(parsed.isUpdateAvailable)
        assertEquals(
            "https://github.com/dangayachmadhav364-eng/standby-app/releases/download/v2.6.0/Lume-v2.6.0.apk",
            parsed.apkDownloadUrl
        )

        // Reject untrusted / spoofed release URLs
        val spoofedJson = validJson.replace(
            "https://github.com/dangayachmadhav364-eng/standby-app/releases",
            "https://evil.example.com/releases"
        )
        assertNull(ReleaseUpdateChecker.parseLatestReleaseJson(spoofedJson, "2.5.0"))
    }

    @Test
    fun sleepTimerCyclesPresetsAndFormatsCountdown() {
        SleepTimerManager.cancel()
        assertEquals(15, SleepTimerManager.nextPresetMinutes(0L))
        assertEquals(30, SleepTimerManager.nextPresetMinutes(15 * 60_000L))
        assertEquals(45, SleepTimerManager.nextPresetMinutes(30 * 60_000L))
        assertEquals(60, SleepTimerManager.nextPresetMinutes(45 * 60_000L))
        assertEquals(0, SleepTimerManager.nextPresetMinutes(60 * 60_000L))

        val now = 1_000_000L
        assertEquals(15, SleepTimerManager.cycle(now))
        assertTrue(SleepTimerManager.isActive(now))
        assertEquals("15:00", SleepTimerManager.formatCountdown(SleepTimerManager.remainingMillis(now)))
        SleepTimerManager.cancel()
        assertFalse(SleepTimerManager.isActive(now))
    }

    @Test
    fun weatherTempFormattingSupportsCelsiusAndFahrenheit() {
        assertEquals("0°C", WeatherRepository.formatTemp(0, useFahrenheit = false))
        assertEquals("32°F", WeatherRepository.formatTemp(0, useFahrenheit = true))
        assertEquals("25°C", WeatherRepository.formatTemp(25, useFahrenheit = false))
        assertEquals("77°F", WeatherRepository.formatTemp(25, useFahrenheit = true))
    }
}
