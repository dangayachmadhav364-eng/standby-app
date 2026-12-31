package com.personal.standby.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "standby_prefs")

enum class ClockFaceId(val displayName: String, val isAnalog: Boolean) {
    CLASSIC("Classic", true),
    MINIMAL("Minimal", true),
    ROMAN("Roman", true),
    CHRONOGRAPH("Chronograph", true),
    RAILWAY("Railway", true),
    WORLD_TIME("World Time", true),
    WORLD_MAP("World Map", false),
    LARGE_DIGITAL("Large Digital", false),
    FLIP_CLOCK("Flip Clock", false),
    SOLAR_DIGITAL("Solar", false)
}

enum class DisplaySleepMode(val displayName: String) {
    NEVER("Never"),
    AFTER_20S("20s"),
    AUTO_DARK("Auto")
}

enum class BeatMode(val displayName: String) {
    QUARTZ_1HZ("1Hz"),
    HIGH_BEAT_8HZ("8Hz"),
    CONTINUOUS("Sweep")
}

enum class TimeFormatMode(val displayName: String) {
    SYSTEM("Auto"),
    HOUR_12("12h"),
    HOUR_24("24h")
}

enum class WidgetType(val displayName: String) {
    CLOCK("Clock"),
    CALENDAR("Calendar & Alarm"),
    WEATHER("Weather"),
    BATTERY("Battery"),
    STOPWATCH("Stopwatch"),
    MEDIA("Now Playing"),
    WORLD_CLOCKS("World Clocks"),
    TIMER_DIAL("Timer Dial"),
    SUN_MOON("Sun & Moon"),
    NIGHT_SOUND("Sleep Sounds"),
    FOCUS_BREATH("Focus & Breath")
}

enum class WidgetVisualStyle(val displayName: String) {
    TINTED("StandBy"),
    MONO("Mono")
}

enum class HomeWidgetBg(val displayName: String) {
    OLED("Black"),
    SMOKED("Smoked"),
    TRANSPARENT("Clear")
}

enum class WorldClocksLayout(val displayName: String) {
    DIALS("Dials"),
    LIST("List")
}

data class StandBySettings(
    val allowWired: Boolean = true,
    val allowWireless: Boolean = true,
    val chargingPromptEnabled: Boolean = true,
    val autoLaunchWhenLocked: Boolean = true,
    val selectedFace: ClockFaceId = ClockFaceId.CHRONOGRAPH,
    val beatMode: BeatMode = BeatMode.CONTINUOUS,
    val accentColorArgb: Long = 0xFFFF5500L,
    val defaultPage: Int = 0,
    val burnInProtectionEnabled: Boolean = true,
    val lockScreenPrivacyEnabled: Boolean = true,
    val timeFormatMode: TimeFormatMode = TimeFormatMode.SYSTEM,
    val autoFadeHudEnabled: Boolean = true,
    val forceLandscapeDreamEnabled: Boolean = true,
    val overlayLaunchEnabled: Boolean = false,
    val ambientAlbumGlowEnabled: Boolean = true,
    val worldTimeCitiesCsv: String = "DEL,LON,NYC,TYO",
    val useFahrenheit: Boolean = false,
    val leftWidget: WidgetType = WidgetType.CLOCK,
    val rightWidget: WidgetType = WidgetType.MEDIA,
    val photoTreeUri: String = "",
    val nightModeEnabled: Boolean = true,
    val nightModeLuxThreshold: Float = 5f,
    val displaySleepMode: DisplaySleepMode = DisplaySleepMode.NEVER,
    val standByNotificationsEnabled: Boolean = true,
    val notificationTapToReveal: Boolean = true,
    val weatherLat: Double = 26.9124,
    val weatherLon: Double = 75.7873,
    val weatherCityLabel: String = "Local",
    val cachedWeatherJson: String = "",
    val cachedWeatherTimestamp: Long = 0L,
    val alarmsJson: String = "[]",
    val timersJson: String = "[]",
    val smartStackEnabled: Boolean = false,
    val idleChromeFadeEnabled: Boolean = true,
    val sunriseRampEnabled: Boolean = false,
    val sunriseRampMinutes: Int = 8,
    val widgetVisualStyle: WidgetVisualStyle = WidgetVisualStyle.TINTED,
    val homeWidgetBg: HomeWidgetBg = HomeWidgetBg.OLED,
    val showHomeWidgetLabels: Boolean = false,
    val worldClocksLayout: WorldClocksLayout = WorldClocksLayout.DIALS,
    val defaultBatteryMetric: String = "PERCENT",
    val defaultWeatherMetric: String = "TEMP"
)

class StandByPreferences(private val context: Context) {

    private object Keys {
        val ALLOW_WIRED = booleanPreferencesKey("allow_wired")
        val ALLOW_WIRELESS = booleanPreferencesKey("allow_wireless")
        val CHARGING_PROMPT = booleanPreferencesKey("charging_prompt_enabled")
        val AUTO_LAUNCH_WHEN_LOCKED = booleanPreferencesKey("auto_launch_when_locked")
        val SELECTED_FACE = stringPreferencesKey("selected_face")
        val BEAT_MODE = stringPreferencesKey("beat_mode")
        val ACCENT_COLOR = longPreferencesKey("accent_color_argb")
        val DEFAULT_PAGE = intPreferencesKey("default_page")
        val BURN_IN_PROTECTION = booleanPreferencesKey("burn_in_protection")
        val LOCK_SCREEN_PRIVACY = booleanPreferencesKey("lock_screen_privacy")
        val TIME_FORMAT_MODE = stringPreferencesKey("time_format_mode")
        val AUTO_FADE_HUD = booleanPreferencesKey("auto_fade_hud")
        val FORCE_LANDSCAPE_DREAM = booleanPreferencesKey("force_landscape_dream")
        val OVERLAY_LAUNCH = booleanPreferencesKey("overlay_launch_enabled")
        val AMBIENT_ALBUM_GLOW = booleanPreferencesKey("ambient_album_glow")
        val WORLD_TIME_CITIES = stringPreferencesKey("world_time_cities_csv")
        val USE_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
        val LEFT_WIDGET = stringPreferencesKey("left_widget")
        val RIGHT_WIDGET = stringPreferencesKey("right_widget")
        val PHOTO_TREE_URI = stringPreferencesKey("photo_tree_uri")
        val NIGHT_MODE_ENABLED = booleanPreferencesKey("night_mode_enabled")
        val NIGHT_MODE_LUX = floatPreferencesKey("night_mode_lux")
        val DISPLAY_SLEEP_MODE = stringPreferencesKey("display_sleep_mode")
        val STANDBY_NOTIFICATIONS = booleanPreferencesKey("standby_notifications_enabled")
        val NOTIFICATION_TAP_TO_REVEAL = booleanPreferencesKey("notification_tap_to_reveal")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val CACHED_WEATHER_JSON = stringPreferencesKey("cached_weather_json")
        val CACHED_WEATHER_TS = longPreferencesKey("cached_weather_ts")
        val ALARMS_JSON = stringPreferencesKey("alarms_json")
        val TIMERS_JSON = stringPreferencesKey("timers_json")
        val SMART_STACK_ENABLED = booleanPreferencesKey("smart_stack_enabled")
        val IDLE_CHROME_FADE_ENABLED = booleanPreferencesKey("idle_chrome_fade_enabled")
        val SUNRISE_RAMP_ENABLED = booleanPreferencesKey("sunrise_ramp_enabled")
        val SUNRISE_RAMP_MINUTES = intPreferencesKey("sunrise_ramp_minutes")
        val WIDGET_VISUAL_STYLE = stringPreferencesKey("widget_visual_style")
        val HOME_WIDGET_BG = stringPreferencesKey("home_widget_bg")
        val SHOW_HOME_WIDGET_LABELS = booleanPreferencesKey("show_home_widget_labels")
        val WORLD_CLOCKS_LAYOUT = stringPreferencesKey("world_clocks_layout")
        val DEFAULT_BATTERY_METRIC = stringPreferencesKey("default_battery_metric")
        val DEFAULT_WEATHER_METRIC = stringPreferencesKey("default_weather_metric")
    }

    val settingsFlow: Flow<StandBySettings> = context.dataStore.data.map { prefs ->
        StandBySettings(
            allowWired = prefs[Keys.ALLOW_WIRED] ?: true,
            allowWireless = prefs[Keys.ALLOW_WIRELESS] ?: true,
            chargingPromptEnabled = prefs[Keys.CHARGING_PROMPT] ?: true,
            autoLaunchWhenLocked = prefs[Keys.AUTO_LAUNCH_WHEN_LOCKED] ?: true,
            selectedFace = prefs[Keys.SELECTED_FACE]?.let {
                try { ClockFaceId.valueOf(it) } catch (_: Exception) { null }
            } ?: ClockFaceId.CHRONOGRAPH,
            beatMode = prefs[Keys.BEAT_MODE]?.let {
                try { BeatMode.valueOf(it) } catch (_: Exception) { null }
            } ?: BeatMode.CONTINUOUS,
            accentColorArgb = prefs[Keys.ACCENT_COLOR] ?: 0xFFFF5500L,
            defaultPage = (prefs[Keys.DEFAULT_PAGE] ?: 0).coerceIn(0, 3),
            burnInProtectionEnabled = prefs[Keys.BURN_IN_PROTECTION] ?: true,
            lockScreenPrivacyEnabled = prefs[Keys.LOCK_SCREEN_PRIVACY] ?: true,
            timeFormatMode = prefs[Keys.TIME_FORMAT_MODE]?.let {
                try { TimeFormatMode.valueOf(it) } catch (_: Exception) { null }
            } ?: TimeFormatMode.SYSTEM,
            autoFadeHudEnabled = prefs[Keys.AUTO_FADE_HUD] ?: true,
            forceLandscapeDreamEnabled = prefs[Keys.FORCE_LANDSCAPE_DREAM] ?: true,
            overlayLaunchEnabled = prefs[Keys.OVERLAY_LAUNCH] ?: false,
            ambientAlbumGlowEnabled = prefs[Keys.AMBIENT_ALBUM_GLOW] ?: true,
            worldTimeCitiesCsv = prefs[Keys.WORLD_TIME_CITIES] ?: "DEL,LON,NYC,TYO",
            useFahrenheit = prefs[Keys.USE_FAHRENHEIT] ?: false,
            leftWidget = prefs[Keys.LEFT_WIDGET]?.let {
                try { WidgetType.valueOf(it) } catch (_: Exception) { null }
            } ?: WidgetType.CLOCK,
            rightWidget = prefs[Keys.RIGHT_WIDGET]?.let {
                try { WidgetType.valueOf(it) } catch (_: Exception) { null }
            } ?: WidgetType.MEDIA,
            photoTreeUri = prefs[Keys.PHOTO_TREE_URI] ?: "",
            nightModeEnabled = prefs[Keys.NIGHT_MODE_ENABLED] ?: true,
            nightModeLuxThreshold = prefs[Keys.NIGHT_MODE_LUX] ?: 5f,
            displaySleepMode = prefs[Keys.DISPLAY_SLEEP_MODE]?.let {
                try { DisplaySleepMode.valueOf(it) } catch (_: Exception) { null }
            } ?: DisplaySleepMode.NEVER,
            standByNotificationsEnabled = prefs[Keys.STANDBY_NOTIFICATIONS] ?: true,
            notificationTapToReveal = prefs[Keys.NOTIFICATION_TAP_TO_REVEAL] ?: true,
            weatherLat = prefs[Keys.WEATHER_LAT] ?: 26.9124,
            weatherLon = prefs[Keys.WEATHER_LON] ?: 75.7873,
            weatherCityLabel = prefs[Keys.WEATHER_CITY] ?: "Local",
            cachedWeatherJson = prefs[Keys.CACHED_WEATHER_JSON] ?: "",
            cachedWeatherTimestamp = prefs[Keys.CACHED_WEATHER_TS] ?: 0L,
            alarmsJson = prefs[Keys.ALARMS_JSON] ?: "[]",
            timersJson = prefs[Keys.TIMERS_JSON] ?: "[]",
            smartStackEnabled = prefs[Keys.SMART_STACK_ENABLED] ?: false,
            idleChromeFadeEnabled = prefs[Keys.IDLE_CHROME_FADE_ENABLED] ?: true,
            sunriseRampEnabled = prefs[Keys.SUNRISE_RAMP_ENABLED] ?: false,
            sunriseRampMinutes = (prefs[Keys.SUNRISE_RAMP_MINUTES] ?: 8).coerceIn(5, 15),
            widgetVisualStyle = prefs[Keys.WIDGET_VISUAL_STYLE]?.let {
                try { WidgetVisualStyle.valueOf(it) } catch (_: Exception) { null }
            } ?: WidgetVisualStyle.TINTED,
            homeWidgetBg = prefs[Keys.HOME_WIDGET_BG]?.let {
                try { HomeWidgetBg.valueOf(it) } catch (_: Exception) { null }
            } ?: HomeWidgetBg.OLED,
            showHomeWidgetLabels = prefs[Keys.SHOW_HOME_WIDGET_LABELS] ?: false,
            worldClocksLayout = prefs[Keys.WORLD_CLOCKS_LAYOUT]?.let {
                try { WorldClocksLayout.valueOf(it) } catch (_: Exception) { null }
            } ?: WorldClocksLayout.DIALS,
            defaultBatteryMetric = prefs[Keys.DEFAULT_BATTERY_METRIC] ?: "PERCENT",
            defaultWeatherMetric = prefs[Keys.DEFAULT_WEATHER_METRIC] ?: "TEMP"
        )
    }

    suspend fun setAllowWired(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_WIRED] = enabled }
    }

    suspend fun setAllowWireless(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_WIRELESS] = enabled }
    }

    suspend fun setChargingPromptEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CHARGING_PROMPT] = enabled }
    }

    suspend fun setAutoLaunchWhenLocked(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LAUNCH_WHEN_LOCKED] = enabled }
    }

    suspend fun setSelectedFace(face: ClockFaceId) {
        context.dataStore.edit { it[Keys.SELECTED_FACE] = face.name }
    }

    suspend fun setBeatMode(mode: BeatMode) {
        context.dataStore.edit { it[Keys.BEAT_MODE] = mode.name }
    }

    suspend fun setAccentColor(argb: Long) {
        context.dataStore.edit { it[Keys.ACCENT_COLOR] = argb }
    }

    suspend fun setDefaultPage(page: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_PAGE] = page.coerceIn(0, 3) }
    }

    suspend fun setBurnInProtectionEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BURN_IN_PROTECTION] = enabled }
    }

    suspend fun setLockScreenPrivacyEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_SCREEN_PRIVACY] = enabled }
    }

    suspend fun setTimeFormatMode(mode: TimeFormatMode) {
        context.dataStore.edit { it[Keys.TIME_FORMAT_MODE] = mode.name }
    }

    suspend fun setAutoFadeHudEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_FADE_HUD] = enabled }
    }

    suspend fun setForceLandscapeDreamEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FORCE_LANDSCAPE_DREAM] = enabled }
    }

    suspend fun setOverlayLaunchEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OVERLAY_LAUNCH] = enabled }
    }

    suspend fun setAmbientAlbumGlowEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AMBIENT_ALBUM_GLOW] = enabled }
    }

    suspend fun setWorldTimeCitiesCsv(csv: String) {
        context.dataStore.edit { it[Keys.WORLD_TIME_CITIES] = csv }
    }

    suspend fun setUseFahrenheit(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_FAHRENHEIT] = enabled }
    }

    suspend fun setLeftWidget(widget: WidgetType) {
        context.dataStore.edit { it[Keys.LEFT_WIDGET] = widget.name }
    }

    suspend fun setRightWidget(widget: WidgetType) {
        context.dataStore.edit { it[Keys.RIGHT_WIDGET] = widget.name }
    }

    suspend fun setPhotoTreeUri(uri: String) {
        context.dataStore.edit { it[Keys.PHOTO_TREE_URI] = uri }
    }

    suspend fun setNightModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NIGHT_MODE_ENABLED] = enabled }
    }

    suspend fun setNightModeLuxThreshold(lux: Float) {
        context.dataStore.edit { it[Keys.NIGHT_MODE_LUX] = lux }
    }

    suspend fun setDisplaySleepMode(mode: DisplaySleepMode) {
        context.dataStore.edit { it[Keys.DISPLAY_SLEEP_MODE] = mode.name }
    }

    suspend fun setStandByNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.STANDBY_NOTIFICATIONS] = enabled }
    }

    suspend fun setNotificationTapToReveal(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATION_TAP_TO_REVEAL] = enabled }
    }

    suspend fun setWeatherLocation(lat: Double, lon: Double, label: String) {
        context.dataStore.edit {
            it[Keys.WEATHER_LAT] = lat
            it[Keys.WEATHER_LON] = lon
            it[Keys.WEATHER_CITY] = label
        }
    }

    suspend fun setCachedWeather(json: String, timestamp: Long) {
        context.dataStore.edit {
            it[Keys.CACHED_WEATHER_JSON] = json
            it[Keys.CACHED_WEATHER_TS] = timestamp
        }
    }

    suspend fun setAlarmsJson(json: String) {
        context.dataStore.edit { it[Keys.ALARMS_JSON] = json }
    }

    suspend fun setTimersJson(json: String) {
        context.dataStore.edit { it[Keys.TIMERS_JSON] = json }
    }

    suspend fun setSmartStackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SMART_STACK_ENABLED] = enabled }
    }

    suspend fun setIdleChromeFadeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IDLE_CHROME_FADE_ENABLED] = enabled }
    }

    suspend fun setSunriseRampEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SUNRISE_RAMP_ENABLED] = enabled }
    }

    suspend fun setSunriseRampMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.SUNRISE_RAMP_MINUTES] = minutes.coerceIn(5, 15) }
    }

    suspend fun setWidgetVisualStyle(style: WidgetVisualStyle) {
        context.dataStore.edit { it[Keys.WIDGET_VISUAL_STYLE] = style.name }
    }

    suspend fun setHomeWidgetBg(bg: HomeWidgetBg) {
        context.dataStore.edit { it[Keys.HOME_WIDGET_BG] = bg.name }
    }

    suspend fun setShowHomeWidgetLabels(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HOME_WIDGET_LABELS] = show }
    }

    suspend fun setWorldClocksLayout(layout: WorldClocksLayout) {
        context.dataStore.edit { it[Keys.WORLD_CLOCKS_LAYOUT] = layout.name }
    }

    suspend fun setDefaultBatteryMetric(metric: String) {
        context.dataStore.edit { it[Keys.DEFAULT_BATTERY_METRIC] = metric }
    }

    suspend fun setDefaultWeatherMetric(metric: String) {
        context.dataStore.edit { it[Keys.DEFAULT_WEATHER_METRIC] = metric }
    }

    suspend fun restoreSettings(snapshot: StandBySettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALLOW_WIRED] = snapshot.allowWired
            prefs[Keys.ALLOW_WIRELESS] = snapshot.allowWireless
            prefs[Keys.CHARGING_PROMPT] = snapshot.chargingPromptEnabled
            prefs[Keys.AUTO_LAUNCH_WHEN_LOCKED] = snapshot.autoLaunchWhenLocked
            prefs[Keys.SELECTED_FACE] = snapshot.selectedFace.name
            prefs[Keys.BEAT_MODE] = snapshot.beatMode.name
            prefs[Keys.ACCENT_COLOR] = snapshot.accentColorArgb
            prefs[Keys.DEFAULT_PAGE] = snapshot.defaultPage.coerceIn(0, 3)
            prefs[Keys.BURN_IN_PROTECTION] = snapshot.burnInProtectionEnabled
            prefs[Keys.LOCK_SCREEN_PRIVACY] = snapshot.lockScreenPrivacyEnabled
            prefs[Keys.TIME_FORMAT_MODE] = snapshot.timeFormatMode.name
            prefs[Keys.AUTO_FADE_HUD] = snapshot.autoFadeHudEnabled
            prefs[Keys.FORCE_LANDSCAPE_DREAM] = snapshot.forceLandscapeDreamEnabled
            prefs[Keys.OVERLAY_LAUNCH] = snapshot.overlayLaunchEnabled
            prefs[Keys.AMBIENT_ALBUM_GLOW] = snapshot.ambientAlbumGlowEnabled
            prefs[Keys.WORLD_TIME_CITIES] = snapshot.worldTimeCitiesCsv
            prefs[Keys.USE_FAHRENHEIT] = snapshot.useFahrenheit
            prefs[Keys.LEFT_WIDGET] = snapshot.leftWidget.name
            prefs[Keys.RIGHT_WIDGET] = snapshot.rightWidget.name
            prefs[Keys.PHOTO_TREE_URI] = snapshot.photoTreeUri
            prefs[Keys.NIGHT_MODE_ENABLED] = snapshot.nightModeEnabled
            prefs[Keys.NIGHT_MODE_LUX] = snapshot.nightModeLuxThreshold.coerceIn(0f, 500f)
            prefs[Keys.DISPLAY_SLEEP_MODE] = snapshot.displaySleepMode.name
            prefs[Keys.STANDBY_NOTIFICATIONS] = snapshot.standByNotificationsEnabled
            prefs[Keys.NOTIFICATION_TAP_TO_REVEAL] = snapshot.notificationTapToReveal
            prefs[Keys.WEATHER_LAT] = snapshot.weatherLat.coerceIn(-90.0, 90.0)
            prefs[Keys.WEATHER_LON] = snapshot.weatherLon.coerceIn(-180.0, 180.0)
            prefs[Keys.WEATHER_CITY] = snapshot.weatherCityLabel
            if (snapshot.cachedWeatherJson.isNotBlank()) {
                prefs[Keys.CACHED_WEATHER_JSON] = snapshot.cachedWeatherJson
                prefs[Keys.CACHED_WEATHER_TS] = snapshot.cachedWeatherTimestamp
            }
            prefs[Keys.ALARMS_JSON] = snapshot.alarmsJson
            prefs[Keys.TIMERS_JSON] = snapshot.timersJson
            prefs[Keys.SMART_STACK_ENABLED] = snapshot.smartStackEnabled
            prefs[Keys.IDLE_CHROME_FADE_ENABLED] = snapshot.idleChromeFadeEnabled
            prefs[Keys.SUNRISE_RAMP_ENABLED] = snapshot.sunriseRampEnabled
            prefs[Keys.SUNRISE_RAMP_MINUTES] = snapshot.sunriseRampMinutes.coerceIn(5, 15)
            prefs[Keys.WIDGET_VISUAL_STYLE] = snapshot.widgetVisualStyle.name
            prefs[Keys.HOME_WIDGET_BG] = snapshot.homeWidgetBg.name
            prefs[Keys.SHOW_HOME_WIDGET_LABELS] = snapshot.showHomeWidgetLabels
            prefs[Keys.WORLD_CLOCKS_LAYOUT] = snapshot.worldClocksLayout.name
            prefs[Keys.DEFAULT_BATTERY_METRIC] = snapshot.defaultBatteryMetric
            prefs[Keys.DEFAULT_WEATHER_METRIC] = snapshot.defaultWeatherMetric
        }
    }
}
