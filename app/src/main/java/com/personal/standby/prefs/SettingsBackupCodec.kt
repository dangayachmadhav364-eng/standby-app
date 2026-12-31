package com.personal.standby.prefs

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JVM codec for exporting and importing [StandBySettings] as versioned JSON.
 * Ephemeral weather cache fields are intentionally omitted so backups stay clean and portable.
 */
object SettingsBackupCodec {

    const val SCHEMA_VERSION = 1
    const val MAX_BACKUP_BYTES = 128 * 1024
    private const val APP_ID = "lume"

    fun encode(settings: StandBySettings): String {
        val root = JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("app", APP_ID)
            put("allowWired", settings.allowWired)
            put("allowWireless", settings.allowWireless)
            put("chargingPromptEnabled", settings.chargingPromptEnabled)
            put("autoLaunchWhenLocked", settings.autoLaunchWhenLocked)
            put("selectedFace", settings.selectedFace.name)
            put("beatMode", settings.beatMode.name)
            put("accentColorArgb", settings.accentColorArgb)
            put("defaultPage", settings.defaultPage.coerceIn(0, 3))
            put("burnInProtectionEnabled", settings.burnInProtectionEnabled)
            put("lockScreenPrivacyEnabled", settings.lockScreenPrivacyEnabled)
            put("timeFormatMode", settings.timeFormatMode.name)
            put("autoFadeHudEnabled", settings.autoFadeHudEnabled)
            put("forceLandscapeDreamEnabled", settings.forceLandscapeDreamEnabled)
            put("overlayLaunchEnabled", settings.overlayLaunchEnabled)
            put("ambientAlbumGlowEnabled", settings.ambientAlbumGlowEnabled)
            put("worldTimeCitiesCsv", settings.worldTimeCitiesCsv)
            put("useFahrenheit", settings.useFahrenheit)
            put("leftWidget", settings.leftWidget.name)
            put("rightWidget", settings.rightWidget.name)
            // Note: Android revokes SAF persistable URI grants on uninstall, so users may need
            // to re-pick their photo slideshow folder after reinstalling and restoring.
            put("photoTreeUri", settings.photoTreeUri)
            put("nightModeEnabled", settings.nightModeEnabled)
            val lux = if (settings.nightModeLuxThreshold.isFinite()) {
                settings.nightModeLuxThreshold.coerceIn(0f, 500f).toDouble()
            } else {
                StandBySettings().nightModeLuxThreshold.toDouble()
            }
            put("nightModeLuxThreshold", lux)
            put("displaySleepMode", settings.displaySleepMode.name)
            put("standByNotificationsEnabled", settings.standByNotificationsEnabled)
            put("notificationTapToReveal", settings.notificationTapToReveal)
            put("weatherLat", if (settings.weatherLat.isFinite()) settings.weatherLat.coerceIn(-90.0, 90.0) else StandBySettings().weatherLat)
            put("weatherLon", if (settings.weatherLon.isFinite()) settings.weatherLon.coerceIn(-180.0, 180.0) else StandBySettings().weatherLon)
            put("weatherCityLabel", settings.weatherCityLabel)
            put("alarmsJson", sanitizeJsonArrayString(settings.alarmsJson))
            put("timersJson", sanitizeJsonArrayString(settings.timersJson))
            put("smartStackEnabled", settings.smartStackEnabled)
            put("idleChromeFadeEnabled", settings.idleChromeFadeEnabled)
            put("sunriseRampEnabled", settings.sunriseRampEnabled)
            put("sunriseRampMinutes", settings.sunriseRampMinutes.coerceIn(5, 15))
            put("widgetVisualStyle", settings.widgetVisualStyle.name)
            put("homeWidgetBg", settings.homeWidgetBg.name)
            put("showHomeWidgetLabels", settings.showHomeWidgetLabels)
            put("worldClocksLayout", settings.worldClocksLayout.name)
            put("defaultBatteryMetric", settings.defaultBatteryMetric)
            put("defaultWeatherMetric", settings.defaultWeatherMetric)
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): StandBySettings? {
        if (rawJson.isBlank()) return null
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) return null

        val root = try {
            JSONObject(rawJson)
        } catch (_: Exception) {
            return null
        }

        if (root.has("app")) {
            val app = root.opt("app")
            if (app !is String || app != APP_ID) return null
        }

        if (!root.has("schemaVersion")) return null
        val versionValue = root.opt("schemaVersion")
        if (versionValue !is Number ||
            versionValue.toInt() != SCHEMA_VERSION ||
            versionValue.toDouble() != SCHEMA_VERSION.toDouble()
        ) {
            return null
        }

        val defaults = StandBySettings()

        return StandBySettings(
            allowWired = root.optSafeBoolean("allowWired", defaults.allowWired),
            allowWireless = root.optSafeBoolean("allowWireless", defaults.allowWireless),
            chargingPromptEnabled = root.optSafeBoolean("chargingPromptEnabled", defaults.chargingPromptEnabled),
            autoLaunchWhenLocked = root.optSafeBoolean("autoLaunchWhenLocked", defaults.autoLaunchWhenLocked),
            selectedFace = parseEnum(root.optSafeStringOrNull("selectedFace"), defaults.selectedFace),
            beatMode = parseEnum(root.optSafeStringOrNull("beatMode"), defaults.beatMode),
            accentColorArgb = root.optSafeLong("accentColorArgb", defaults.accentColorArgb),
            defaultPage = root.optSafeInt("defaultPage", defaults.defaultPage).coerceIn(0, 3),
            burnInProtectionEnabled = root.optSafeBoolean("burnInProtectionEnabled", defaults.burnInProtectionEnabled),
            lockScreenPrivacyEnabled = root.optSafeBoolean("lockScreenPrivacyEnabled", defaults.lockScreenPrivacyEnabled),
            timeFormatMode = parseEnum(root.optSafeStringOrNull("timeFormatMode"), defaults.timeFormatMode),
            autoFadeHudEnabled = root.optSafeBoolean("autoFadeHudEnabled", defaults.autoFadeHudEnabled),
            forceLandscapeDreamEnabled = root.optSafeBoolean("forceLandscapeDreamEnabled", defaults.forceLandscapeDreamEnabled),
            overlayLaunchEnabled = root.optSafeBoolean("overlayLaunchEnabled", defaults.overlayLaunchEnabled),
            ambientAlbumGlowEnabled = root.optSafeBoolean("ambientAlbumGlowEnabled", defaults.ambientAlbumGlowEnabled),
            worldTimeCitiesCsv = root.optSafeString("worldTimeCitiesCsv", defaults.worldTimeCitiesCsv),
            useFahrenheit = root.optSafeBoolean("useFahrenheit", defaults.useFahrenheit),
            leftWidget = parseEnum(root.optSafeStringOrNull("leftWidget"), defaults.leftWidget),
            rightWidget = parseEnum(root.optSafeStringOrNull("rightWidget"), defaults.rightWidget),
            // Android revokes SAF grants on uninstall; user may need to re-pick their photo folder.
            photoTreeUri = root.optSafeString("photoTreeUri", defaults.photoTreeUri),
            nightModeEnabled = root.optSafeBoolean("nightModeEnabled", defaults.nightModeEnabled),
            nightModeLuxThreshold = root.optSafeDouble("nightModeLuxThreshold", defaults.nightModeLuxThreshold.toDouble())
                .let { if (it.isFinite()) it.toFloat().coerceIn(0f, 500f) else defaults.nightModeLuxThreshold },
            displaySleepMode = parseEnum(root.optSafeStringOrNull("displaySleepMode"), defaults.displaySleepMode),
            standByNotificationsEnabled = root.optSafeBoolean("standByNotificationsEnabled", defaults.standByNotificationsEnabled),
            notificationTapToReveal = root.optSafeBoolean("notificationTapToReveal", defaults.notificationTapToReveal),
            weatherLat = root.optSafeDouble("weatherLat", defaults.weatherLat)
                .let { if (it.isFinite()) it.coerceIn(-90.0, 90.0) else defaults.weatherLat },
            weatherLon = root.optSafeDouble("weatherLon", defaults.weatherLon)
                .let { if (it.isFinite()) it.coerceIn(-180.0, 180.0) else defaults.weatherLon },
            weatherCityLabel = root.optSafeString("weatherCityLabel", defaults.weatherCityLabel),
            cachedWeatherJson = defaults.cachedWeatherJson,
            cachedWeatherTimestamp = defaults.cachedWeatherTimestamp,
            alarmsJson = root.optSafeJsonArrayString("alarmsJson"),
            timersJson = root.optSafeJsonArrayString("timersJson"),
            smartStackEnabled = root.optSafeBoolean("smartStackEnabled", defaults.smartStackEnabled),
            idleChromeFadeEnabled = root.optSafeBoolean("idleChromeFadeEnabled", defaults.idleChromeFadeEnabled),
            sunriseRampEnabled = root.optSafeBoolean("sunriseRampEnabled", defaults.sunriseRampEnabled),
            sunriseRampMinutes = root.optSafeInt("sunriseRampMinutes", defaults.sunriseRampMinutes).coerceIn(5, 15),
            widgetVisualStyle = parseEnum(root.optSafeStringOrNull("widgetVisualStyle"), defaults.widgetVisualStyle),
            homeWidgetBg = parseEnum(root.optSafeStringOrNull("homeWidgetBg"), defaults.homeWidgetBg),
            showHomeWidgetLabels = root.optSafeBoolean("showHomeWidgetLabels", defaults.showHomeWidgetLabels),
            worldClocksLayout = parseEnum(root.optSafeStringOrNull("worldClocksLayout"), defaults.worldClocksLayout),
            defaultBatteryMetric = root.optSafeString("defaultBatteryMetric", defaults.defaultBatteryMetric),
            defaultWeatherMetric = root.optSafeString("defaultWeatherMetric", defaults.defaultWeatherMetric)
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return try {
            enumValueOf<T>(raw)
        } catch (_: Exception) {
            fallback
        }
    }

    private fun sanitizeJsonArrayString(raw: String): String {
        if (raw.isBlank()) return "[]"
        return try {
            JSONArray(raw).toString()
        } catch (_: Exception) {
            "[]"
        }
    }

    private fun JSONObject.optSafeBoolean(key: String, fallback: Boolean): Boolean {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        return if (value is Boolean) value else fallback
    }

    private fun JSONObject.optSafeInt(key: String, fallback: Int): Int {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        return if (value is Number && value.toDouble().isFinite()) value.toInt() else fallback
    }

    private fun JSONObject.optSafeLong(key: String, fallback: Long): Long {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        return if (value is Number && value.toDouble().isFinite()) value.toLong() else fallback
    }

    private fun JSONObject.optSafeDouble(key: String, fallback: Double): Double {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        return if (value is Number) value.toDouble() else fallback
    }

    private fun JSONObject.optSafeString(key: String, fallback: String): String {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)
        return if (value is String) value else fallback
    }

    private fun JSONObject.optSafeStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val value = opt(key)
        return value as? String
    }

    private fun JSONObject.optSafeJsonArrayString(key: String): String {
        if (!has(key) || isNull(key)) return "[]"
        return when (val value = opt(key)) {
            is JSONArray -> value.toString()
            is String -> sanitizeJsonArrayString(value)
            else -> "[]"
        }
    }
}
