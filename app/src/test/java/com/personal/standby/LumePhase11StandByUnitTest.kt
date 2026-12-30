package com.personal.standby

import com.personal.standby.data.DisplaySleepPolicy
import com.personal.standby.data.MotionWakeMonitor
import com.personal.standby.media.NotificationAlertBus
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.DisplaySleepMode
import com.personal.standby.prefs.SettingsBackupCodec
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.ui.faces.WorldMapMath
import com.personal.standby.ui.faces.WorldTimeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase11StandByUnitTest {

    @Test
    fun worldMapMathProjectionAndSolarTerminatorHoldPhysicalInvariants() {
        // Equirectangular bounds
        assertEquals(0f, WorldMapMath.projectX(-180.0), 1e-5f)
        assertEquals(0.5f, WorldMapMath.projectX(0.0), 1e-5f)
        assertEquals(1f, WorldMapMath.projectX(180.0), 1e-5f)
        assertEquals(0f, WorldMapMath.projectY(WorldMapMath.MAX_LAT), 1e-5f)
        assertEquals(1f, WorldMapMath.projectY(WorldMapMath.MIN_LAT), 1e-5f)

        // Solar declination must stay within Earth's axial tilt (±23.44°)
        val jan1 = 1_767_225_600_000L
        val jun21 = jan1 + 171L * 86_400_000L
        val decDecl = WorldMapMath.solarDeclinationDeg(jan1)
        val junDecl = WorldMapMath.solarDeclinationDeg(jun21)
        assertTrue("Expected dec declination in [-24, 24], got $decDecl", decDecl in -24.0..24.0)
        assertTrue("Expected jun declination in [18, 24], got $junDecl", junDecl in 18.0..24.0)

        // At 12:00 UTC, prime meridian (lon=0) is daylight and antimeridian (lon=180) is night
        val noonUtc = jan1 + 12L * 3_600_000L
        assertTrue(WorldMapMath.isDaylight(0.0, 0.0, noonUtc))
        assertFalse(WorldMapMath.isDaylight(0.0, 180.0, noonUtc))
    }

    @Test
    fun worldTimeCatalogCoordinatesAndLandMaskAreAccurate() {
        assertEquals(12, WorldTimeCatalog.ALL_CITIES.size)
        for (city in WorldTimeCatalog.ALL_CITIES) {
            assertTrue("${city.code} lat out of bounds: ${city.lat}", city.lat in -60.0..75.0)
            assertTrue("${city.code} lon out of bounds: ${city.lon}", city.lon in -180.0..180.0)
            assertTrue("${city.code} (${city.lat}, ${city.lon}) should resolve as land", WorldMapMath.isLand(city.lon, city.lat))
        }
        // Key landmasses resolve true; open Pacific/Atlantic resolve false
        assertTrue(WorldMapMath.isLand(77.2, 28.6))     // New Delhi
        assertTrue(WorldMapMath.isLand(-74.0, 40.7))    // New York
        assertTrue(WorldMapMath.isLand(151.2, -33.8))   // Sydney
        assertFalse(WorldMapMath.isLand(-150.0, 0.0))   // Central Pacific
        assertFalse(WorldMapMath.isLand(-30.0, 25.0))   // Mid-Atlantic
    }

    @Test
    fun notificationAlertBusFilterBlocksNoiseAndAllowsRealAlerts() {
        assertTrue(
            NotificationAlertBus.shouldShowBanner(
                packageName = "com.whatsapp",
                ownPackageName = "com.personal.standby",
                isOngoing = false,
                isGroupSummary = false,
                isMediaNotification = false,
                importanceOrPriority = 1,
                hasDisplayText = true,
                minImportanceThreshold = 0
            )
        )
        assertFalse(
            NotificationAlertBus.shouldShowBanner(
                packageName = "com.personal.standby",
                ownPackageName = "com.personal.standby",
                isOngoing = false,
                isGroupSummary = false,
                isMediaNotification = false,
                importanceOrPriority = 2,
                hasDisplayText = true
            )
        )
        assertFalse(
            NotificationAlertBus.shouldShowBanner(
                packageName = "com.spotify.music",
                ownPackageName = "com.personal.standby",
                isOngoing = true,
                isGroupSummary = false,
                isMediaNotification = true,
                importanceOrPriority = 0,
                hasDisplayText = true
            )
        )
        assertFalse(
            NotificationAlertBus.shouldShowBanner(
                packageName = "com.google.android.apps.messaging",
                ownPackageName = "com.personal.standby",
                isOngoing = false,
                isGroupSummary = true,
                isMediaNotification = false,
                importanceOrPriority = 1,
                hasDisplayText = true
            )
        )
        assertFalse(
            NotificationAlertBus.shouldShowBanner(
                packageName = "com.example.quiet",
                ownPackageName = "com.personal.standby",
                isOngoing = false,
                isGroupSummary = false,
                isMediaNotification = false,
                importanceOrPriority = -1,
                hasDisplayText = true,
                minImportanceThreshold = 0
            )
        )
    }

    @Test
    fun displaySleepPolicyAndMotionWakeNudgeRespectAllGuards() {
        assertFalse(
            DisplaySleepPolicy.shouldSleep(
                mode = DisplaySleepMode.NEVER,
                nightModeActive = true,
                hasActiveOverlay = false,
                hasRingingAlert = false,
                hasNotificationBanner = false,
                idleDurationMs = 60_000L
            )
        )
        assertTrue(
            DisplaySleepPolicy.shouldSleep(
                mode = DisplaySleepMode.AFTER_20S,
                nightModeActive = false,
                hasActiveOverlay = false,
                hasRingingAlert = false,
                hasNotificationBanner = false,
                idleDurationMs = 20_000L
            )
        )
        assertFalse(
            DisplaySleepPolicy.shouldSleep(
                mode = DisplaySleepMode.AUTO_DARK,
                nightModeActive = false,
                hasActiveOverlay = false,
                hasRingingAlert = false,
                hasNotificationBanner = false,
                idleDurationMs = 30_000L
            )
        )
        assertTrue(
            DisplaySleepPolicy.shouldSleep(
                mode = DisplaySleepMode.AUTO_DARK,
                nightModeActive = true,
                hasActiveOverlay = false,
                hasRingingAlert = false,
                hasNotificationBanner = false,
                idleDurationMs = 30_000L
            )
        )
        assertFalse(
            DisplaySleepPolicy.shouldSleep(
                mode = DisplaySleepMode.AFTER_20S,
                nightModeActive = true,
                hasActiveOverlay = false,
                hasRingingAlert = true,
                hasNotificationBanner = false,
                idleDurationMs = 60_000L
            )
        )

        assertFalse(MotionWakeMonitor.isWakeNudge(0.1f, 0.1f, 0.1f))
        assertTrue(MotionWakeMonitor.isWakeNudge(0.9f, 0.2f, 0.0f))
        assertFalse(MotionWakeMonitor.isWakeNudge(Float.NaN, 1.0f, 0.0f))
    }

    @Test
    fun settingsBackupCodecRoundTripsV320StandByFields() {
        val original = StandBySettings(
            selectedFace = ClockFaceId.WORLD_MAP,
            displaySleepMode = DisplaySleepMode.AUTO_DARK,
            standByNotificationsEnabled = false,
            notificationTapToReveal = false,
            smartStackEnabled = true,
            idleChromeFadeEnabled = false,
            sunriseRampEnabled = true,
            sunriseRampMinutes = 12
        )
        val encoded = SettingsBackupCodec.encode(original)
        val decoded = SettingsBackupCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(ClockFaceId.WORLD_MAP, decoded!!.selectedFace)
        assertEquals(DisplaySleepMode.AUTO_DARK, decoded.displaySleepMode)
        assertFalse(decoded.standByNotificationsEnabled)
        assertFalse(decoded.notificationTapToReveal)
        assertTrue(decoded.smartStackEnabled)
        assertFalse(decoded.idleChromeFadeEnabled)
        assertTrue(decoded.sunriseRampEnabled)
        assertEquals(12, decoded.sunriseRampMinutes)

        // Legacy v1 payload omitting Phase 12 keys still imports cleanly with safe defaults
        val legacyDecoded = SettingsBackupCodec.decode("""{"schemaVersion":1,"app":"lume"}""")
        assertNotNull(legacyDecoded)
        assertFalse(legacyDecoded!!.smartStackEnabled)
        assertTrue(legacyDecoded.idleChromeFadeEnabled)
        assertFalse(legacyDecoded.sunriseRampEnabled)
        assertEquals(8, legacyDecoded.sunriseRampMinutes)

        // Out-of-range sunriseRampMinutes clamps to 5..15
        val clampedLow = SettingsBackupCodec.decode("""{"schemaVersion":1,"app":"lume","sunriseRampMinutes":1}""")
        val clampedHigh = SettingsBackupCodec.decode("""{"schemaVersion":1,"app":"lume","sunriseRampMinutes":45}""")
        assertEquals(5, clampedLow!!.sunriseRampMinutes)
        assertEquals(15, clampedHigh!!.sunriseRampMinutes)
    }
}
