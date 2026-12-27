package com.personal.standby

import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.SettingsBackupCodec
import com.personal.standby.prefs.StandBySettings
import com.personal.standby.prefs.TimeFormatMode
import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.theme.LumeColors
import com.personal.standby.ui.theme.LumeThemes
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase7UnitTest {

    @Test
    fun settingsBackupRoundTripsAllUserFieldsAndOmitsEphemeralWeatherCache() {
        val alarms = """[{"id":"a1","hour":7,"minute":15,"enabled":true,"label":"Wake"}]"""
        val timers = """[{"id":"t1","durationMs":300000,"label":"Tea"}]"""
        val original = StandBySettings(
            allowWired = false,
            allowWireless = true,
            chargingPromptEnabled = false,
            autoLaunchWhenLocked = false,
            selectedFace = ClockFaceId.WORLD_TIME,
            beatMode = BeatMode.HIGH_BEAT_8HZ,
            accentColorArgb = 0xFFFFB020L,
            defaultPage = 2,
            burnInProtectionEnabled = false,
            lockScreenPrivacyEnabled = false,
            timeFormatMode = TimeFormatMode.HOUR_24,
            autoFadeHudEnabled = false,
            forceLandscapeDreamEnabled = false,
            overlayLaunchEnabled = true,
            ambientAlbumGlowEnabled = false,
            worldTimeCitiesCsv = "TYO,SGP,LON,NYC",
            useFahrenheit = true,
            leftWidget = WidgetType.WEATHER,
            rightWidget = WidgetType.STOPWATCH,
            photoTreeUri = "content://com.android.externalstorage.documents/tree/primary%3APictures",
            nightModeEnabled = false,
            nightModeLuxThreshold = 12.5f,
            weatherLat = 35.6762,
            weatherLon = 139.6503,
            weatherCityLabel = "Tokyo",
            cachedWeatherJson = """{"tempC":21.5}""",
            cachedWeatherTimestamp = 1_700_000_000_000L,
            alarmsJson = alarms,
            timersJson = timers
        )

        val encoded = SettingsBackupCodec.encode(original)
        val rawObj = JSONObject(encoded)
        assertEquals(SettingsBackupCodec.SCHEMA_VERSION, rawObj.getInt("schemaVersion"))
        assertEquals("lume", rawObj.getString("app"))
        assertFalse(rawObj.has("cachedWeatherJson"))
        assertFalse(rawObj.has("cachedWeatherTimestamp"))

        val decoded = SettingsBackupCodec.decode(encoded)
        assertNotNull(decoded)
        decoded!!

        assertEquals(original.allowWired, decoded.allowWired)
        assertEquals(original.allowWireless, decoded.allowWireless)
        assertEquals(original.chargingPromptEnabled, decoded.chargingPromptEnabled)
        assertEquals(original.autoLaunchWhenLocked, decoded.autoLaunchWhenLocked)
        assertEquals(original.selectedFace, decoded.selectedFace)
        assertEquals(original.beatMode, decoded.beatMode)
        assertEquals(original.accentColorArgb, decoded.accentColorArgb)
        assertEquals(original.defaultPage, decoded.defaultPage)
        assertEquals(original.burnInProtectionEnabled, decoded.burnInProtectionEnabled)
        assertEquals(original.lockScreenPrivacyEnabled, decoded.lockScreenPrivacyEnabled)
        assertEquals(original.timeFormatMode, decoded.timeFormatMode)
        assertEquals(original.autoFadeHudEnabled, decoded.autoFadeHudEnabled)
        assertEquals(original.forceLandscapeDreamEnabled, decoded.forceLandscapeDreamEnabled)
        assertEquals(original.overlayLaunchEnabled, decoded.overlayLaunchEnabled)
        assertEquals(original.ambientAlbumGlowEnabled, decoded.ambientAlbumGlowEnabled)
        assertEquals(original.worldTimeCitiesCsv, decoded.worldTimeCitiesCsv)
        assertEquals(original.useFahrenheit, decoded.useFahrenheit)
        assertEquals(original.leftWidget, decoded.leftWidget)
        assertEquals(original.rightWidget, decoded.rightWidget)
        assertEquals(original.photoTreeUri, decoded.photoTreeUri)
        assertEquals(original.nightModeEnabled, decoded.nightModeEnabled)
        assertEquals(original.nightModeLuxThreshold, decoded.nightModeLuxThreshold, 0.001f)
        assertEquals(original.weatherLat, decoded.weatherLat, 0.0001)
        assertEquals(original.weatherLon, decoded.weatherLon, 0.0001)
        assertEquals(original.weatherCityLabel, decoded.weatherCityLabel)

        val decodedAlarms = JSONArray(decoded.alarmsJson)
        assertEquals(1, decodedAlarms.length())
        assertEquals("a1", decodedAlarms.getJSONObject(0).getString("id"))
        assertEquals(7, decodedAlarms.getJSONObject(0).getInt("hour"))
        assertEquals(15, decodedAlarms.getJSONObject(0).getInt("minute"))
        assertTrue(decodedAlarms.getJSONObject(0).getBoolean("enabled"))
        assertEquals("Wake", decodedAlarms.getJSONObject(0).getString("label"))

        val decodedTimers = JSONArray(decoded.timersJson)
        assertEquals(1, decodedTimers.length())
        assertEquals("t1", decodedTimers.getJSONObject(0).getString("id"))
        assertEquals(300_000L, decodedTimers.getJSONObject(0).getLong("durationMs"))
        assertEquals("Tea", decodedTimers.getJSONObject(0).getString("label"))

        // Ephemeral weather cache must reset to defaults on decode
        assertEquals("", decoded.cachedWeatherJson)
        assertEquals(0L, decoded.cachedWeatherTimestamp)
    }

    @Test
    fun settingsBackupDecodeRejectsInvalidAppVersionMalformedAndOversizedPayloads() {
        assertNull(SettingsBackupCodec.decode(""))
        assertNull(SettingsBackupCodec.decode("   "))
        assertNull(SettingsBackupCodec.decode("{not valid json"))
        assertNull(SettingsBackupCodec.decode("[]"))

        // Wrong app identifier
        assertNull(SettingsBackupCodec.decode("""{"schemaVersion":1,"app":"other"}"""))

        // Missing or unsupported schema versions
        assertNull(SettingsBackupCodec.decode("""{"app":"lume"}"""))
        assertNull(SettingsBackupCodec.decode("""{"schemaVersion":0,"app":"lume"}"""))
        assertNull(SettingsBackupCodec.decode("""{"schemaVersion":-1,"app":"lume"}"""))
        assertNull(SettingsBackupCodec.decode("""{"schemaVersion":2,"app":"lume"}"""))
        assertNull(SettingsBackupCodec.decode("""{"schemaVersion":1.5,"app":"lume"}"""))
        assertNull(SettingsBackupCodec.decode("""{"schemaVersion":"1","app":"lume"}"""))

        // Oversized payload (> MAX_BACKUP_BYTES)
        val hugePadding = "a".repeat(SettingsBackupCodec.MAX_BACKUP_BYTES + 1)
        val oversized = """{"schemaVersion":1,"app":"lume","weatherCityLabel":"$hugePadding"}"""
        assertNull(SettingsBackupCodec.decode(oversized))
    }

    @Test
    fun settingsBackupDecodeClampsRangesAndFallsBackOnUnknownEnumsAndBadArrays() {
        val defaults = StandBySettings()

        val tooLowJson = """
            {
              "schemaVersion": 1,
              "app": "lume",
              "selectedFace": "UNKNOWN_FACE",
              "beatMode": "HYPER_100HZ",
              "timeFormatMode": "STARDATE",
              "leftWidget": "NOT_A_WIDGET",
              "rightWidget": "ALSO_FAKE",
              "defaultPage": -7,
              "nightModeLuxThreshold": -25.0,
              "weatherLat": -120.5,
              "weatherLon": -250.25,
              "alarmsJson": "{not-an-array}",
              "timersJson": "broken"
            }
        """.trimIndent()

        val low = SettingsBackupCodec.decode(tooLowJson)
        assertNotNull(low)
        low!!
        assertEquals(defaults.selectedFace, low.selectedFace)
        assertEquals(defaults.beatMode, low.beatMode)
        assertEquals(defaults.timeFormatMode, low.timeFormatMode)
        assertEquals(defaults.leftWidget, low.leftWidget)
        assertEquals(defaults.rightWidget, low.rightWidget)
        assertEquals(0, low.defaultPage)
        assertEquals(0f, low.nightModeLuxThreshold, 0.001f)
        assertEquals(-90.0, low.weatherLat, 0.0001)
        assertEquals(-180.0, low.weatherLon, 0.0001)
        assertEquals("[]", low.alarmsJson)
        assertEquals("[]", low.timersJson)

        val tooHighJson = """
            {
              "schemaVersion": 1,
              "defaultPage": 42,
              "nightModeLuxThreshold": 9999.0,
              "weatherLat": 180.0,
              "weatherLon": 360.0,
              "alarmsJson": 12345,
              "timersJson": null
            }
        """.trimIndent()

        val high = SettingsBackupCodec.decode(tooHighJson)
        assertNotNull(high)
        high!!
        assertEquals(3, high.defaultPage)
        assertEquals(500f, high.nightModeLuxThreshold, 0.001f)
        assertEquals(90.0, high.weatherLat, 0.0001)
        assertEquals(180.0, high.weatherLon, 0.0001)
        assertEquals("[]", high.alarmsJson)
        assertEquals("[]", high.timersJson)
    }

    @Test
    fun allCuratedThemesPassWcagAaContrastAndOledSafety() {
        val presets = LumeThemes.Presets
        assertEquals(7, presets.size)
        assertEquals(7, presets.map { it.id }.toSet().size)
        assertEquals(7, presets.map { it.accentArgb }.toSet().size)

        val textPrimaryArgb = 0xFFF5F5F7L
        val textSecondaryArgb = 0xFFA6A6B4L
        val pureBlack = 0xFF000000L

        for (preset in presets) {
            assertEquals(preset, LumeThemes.findByAccent(preset.accentArgb))

            // Surfaces remain ultra-dark OLED-safe
            assertTrue(
                "${preset.id} cardTint too bright",
                LumeColors.relativeLuminance(preset.cardTintArgb) < 0.02
            )
            assertTrue(
                "${preset.id} elevatedTint too bright",
                LumeColors.relativeLuminance(preset.elevatedTintArgb) < 0.02
            )

            val surfaces = listOf(
                "Background" to pureBlack,
                "cardTint" to preset.cardTintArgb,
                "elevatedTint" to preset.elevatedTintArgb
            )
            val texts = listOf(
                "TextPrimary" to textPrimaryArgb,
                "TextSecondary" to textSecondaryArgb,
                "textMuted" to preset.textMutedArgb
            )

            for ((tName, tArgb) in texts) {
                for ((sName, sArgb) in surfaces) {
                    val cr = LumeColors.contrastRatio(tArgb, sArgb)
                    assertTrue(
                        "${preset.id}: $tName on $sName failed WCAG AA (expected >= 4.5, got $cr)",
                        cr >= 4.5
                    )
                }
            }

            val onAccent = LumeColors.onAccentArgb(preset.accentArgb)
            val accentCr = LumeColors.contrastRatio(onAccent, preset.accentArgb)
            assertTrue(
                "${preset.id}: onAccent failed WCAG AA on accent (expected >= 4.5, got $accentCr)",
                accentCr >= 4.5
            )
        }

        assertNull(LumeThemes.findByAccent(0xFF123456L))
    }
}
