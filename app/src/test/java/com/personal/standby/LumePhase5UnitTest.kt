package com.personal.standby

import com.personal.standby.charging.LockScreenLaunchPolicy
import com.personal.standby.charging.PlugInAction
import com.personal.standby.data.ReleaseUpdateChecker
import com.personal.standby.prefs.BeatMode
import com.personal.standby.ui.faces.ChronoStateHolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase5UnitTest {

    @Test
    fun lockScreenLaunchPolicyRoutesLockedUnlockedAndReconnectStates() {
        // Disallowed charger type always ignored
        assertEquals(
            PlugInAction.IGNORE,
            LockScreenLaunchPolicy.resolvePlugInAction(
                allowedByChargerType = false,
                withinReconnectWindow = true,
                isDeviceLocked = true,
                autoLaunchWhenLocked = true,
                chargingPromptEnabled = true
            )
        )

        // Under 20s reconnect takes priority over normal launch/prompt
        assertEquals(
            PlugInAction.AUTO_RESUME_20S,
            LockScreenLaunchPolicy.resolvePlugInAction(
                allowedByChargerType = true,
                withinReconnectWindow = true,
                isDeviceLocked = true,
                autoLaunchWhenLocked = false,
                chargingPromptEnabled = false
            )
        )

        // Locked + autoLaunchWhenLocked -> wakes and launches directly over lock screen
        assertEquals(
            PlugInAction.AUTO_LAUNCH_LOCKED,
            LockScreenLaunchPolicy.resolvePlugInAction(
                allowedByChargerType = true,
                withinReconnectWindow = false,
                isDeviceLocked = true,
                autoLaunchWhenLocked = true,
                chargingPromptEnabled = false
            )
        )

        // Locked + auto-launch disabled + prompt enabled -> lock-screen no-unlock prompt
        assertEquals(
            PlugInAction.SHOW_LOCK_SCREEN_PROMPT,
            LockScreenLaunchPolicy.resolvePlugInAction(
                allowedByChargerType = true,
                withinReconnectWindow = false,
                isDeviceLocked = true,
                autoLaunchWhenLocked = false,
                chargingPromptEnabled = true
            )
        )

        // Unlocked + prompt enabled -> standard unlocked prompt
        assertEquals(
            PlugInAction.SHOW_UNLOCKED_PROMPT,
            LockScreenLaunchPolicy.resolvePlugInAction(
                allowedByChargerType = true,
                withinReconnectWindow = false,
                isDeviceLocked = false,
                autoLaunchWhenLocked = true,
                chargingPromptEnabled = true
            )
        )
    }

    @Test
    fun chronoTriCompaxTotalizersAndCadenceLabelsMatchSpecs() {
        // 1h 15m 0s = 4_500_000 ms -> 1.25h on 12h subdial, 15.0m on 30m subdial
        val elapsed = (75L * 60_000L)
        assertEquals(1.25, ChronoStateHolder.chronoHoursAt(elapsed), 1e-6)
        assertEquals(15.0, ChronoStateHolder.chronoMinutesAt(elapsed), 1e-6)

        // 13h wraps to 1.0h on 12h totalizer
        assertEquals(1.0, ChronoStateHolder.chronoHoursAt(13L * 3_600_000L), 1e-6)

        assertEquals("36,000 VPH", ChronoStateHolder.movementCadenceLabel(BeatMode.CONTINUOUS))
        assertEquals("28,800 VPH", ChronoStateHolder.movementCadenceLabel(BeatMode.HIGH_BEAT_8HZ))
        assertEquals("QUARTZ · 1HZ", ChronoStateHolder.movementCadenceLabel(BeatMode.QUARTZ_1HZ))
    }

    @Test
    fun releaseUpdateCheckerParsesWebRedirectFallbackAndRejectsUntrustedHosts() {
        val parsed = ReleaseUpdateChecker.parseRedirectReleaseLocation(
            "https://github.com/dangayachmadhav364-eng/standby-app/releases/tag/v2.7.0",
            currentVersion = "2.6.0"
        )
        assertNotNull(parsed)
        assertEquals("v2.7.0", parsed!!.tagName)
        assertTrue(parsed.isUpdateAvailable)
        assertEquals(
            "https://github.com/dangayachmadhav364-eng/standby-app/releases/download/v2.7.0/Lume-v2.7.0.apk",
            parsed.apkDownloadUrl
        )

        val sameVer = ReleaseUpdateChecker.parseRedirectReleaseLocation(
            "https://github.com/dangayachmadhav364-eng/standby-app/releases/tag/v2.6.0",
            currentVersion = "2.6.0"
        )
        assertNotNull(sameVer)
        assertFalse(sameVer!!.isUpdateAvailable)

        // Untrusted domain or malformed tag must be rejected
        assertNull(
            ReleaseUpdateChecker.parseRedirectReleaseLocation(
                "https://evil.example.com/dangayachmadhav364-eng/standby-app/releases/tag/v9.9.9",
                currentVersion = "2.6.0"
            )
        )
        assertNull(
            ReleaseUpdateChecker.parseRedirectReleaseLocation(
                "https://github.com/dangayachmadhav364-eng/standby-app/releases/tag/not-a-semver",
                currentVersion = "2.6.0"
            )
        )
    }
}
