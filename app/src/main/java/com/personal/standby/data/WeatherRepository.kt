package com.personal.standby.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.personal.standby.BuildConfig
import com.personal.standby.prefs.StandByPreferences
import com.personal.standby.security.SafeNetworkGuard
import com.personal.standby.ui.faces.TimeFormatHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class HourlyWeatherPoint(
    val hourLabel: String,
    val tempC: Int,
    val code: Int
)

data class WeatherExtras(
    val sunriseEpochMs: Long? = null,
    val sunsetEpochMs: Long? = null,
    val precipProbabilityPct: Int? = null,
    val uvIndex: Double? = null
)

data class WeatherSnapshot(
    val cityLabel: String,
    val currentTempC: Int,
    val apparentTempC: Int,
    val weatherCode: Int,
    val conditionText: String,
    val hourly: List<HourlyWeatherPoint>,
    val updatedAtMillis: Long,
    val sunriseEpochMs: Long? = null,
    val sunsetEpochMs: Long? = null,
    val precipProbabilityPct: Int? = null,
    val uvIndex: Double? = null
)

class WeatherRepository(
    private val context: Context,
    private val prefs: StandByPreferences
) {
    companion object {
        private const val REFRESH_INTERVAL_MS = 30 * 60 * 1000L

        fun convertTemp(tempC: Int, useFahrenheit: Boolean): Int =
            if (useFahrenheit) ((tempC * 9.0 / 5.0) + 32.0).roundToInt() else tempC

        fun formatTemp(tempC: Int, useFahrenheit: Boolean): String =
            "${convertTemp(tempC, useFahrenheit)}°${if (useFahrenheit) "F" else "C"}"

        fun formatSunTime(
            epochMs: Long,
            timeZone: TimeZone,
            use24Hour: Boolean
        ): String = TimeFormatHelper.formatShortTime(epochMs, use24Hour, timeZone)

        /**
         * Pure-JVM formatter converting a UTC epoch second timestamp into local `HH:mm`
         * using the explicit UTC offset returned by Open-Meteo (`utc_offset_seconds`).
         */
        fun formatUtcOffsetEpochHour(epochSeconds: Long, utcOffsetSeconds: Int): String {
            val localSeconds = epochSeconds + utcOffsetSeconds.toLong()
            val daySeconds = ((localSeconds % 86_400L) + 86_400L) % 86_400L
            val hour = (daySeconds / 3_600L).toInt()
            val minute = ((daySeconds % 3_600L) / 60L).toInt()
            return String.format(Locale.US, "%02d:%02d", hour, minute)
        }

        fun wmoDescription(code: Int): String = when (code) {
            0 -> "Clear"
            1, 2 -> "Partly Cloudy"
            3 -> "Overcast"
            45, 48 -> "Fog"
            51, 53, 55 -> "Drizzle"
            61, 63, 65 -> "Rain"
            71, 73, 75 -> "Snow"
            80, 81, 82 -> "Showers"
            95, 96, 99 -> "Thunderstorm"
            else -> "Conditions"
        }

        /**
         * Parses optional Open-Meteo `daily` extras (sunrise/sunset unix timestamps,
         * max precipitation probability, and max UV index). Missing, null, malformed,
         * or out-of-range fields independently degrade to `null`.
         */
        fun parseSunAndExtras(root: JSONObject): WeatherExtras {
            val daily = root.optJSONObject("daily") ?: return WeatherExtras()
            val sunriseMs = readPositiveEpochMs(daily.optJSONArray("sunrise"), 0)
            val sunsetMs = readPositiveEpochMs(daily.optJSONArray("sunset"), 0)
            val precipPct = readFiniteDouble(daily.optJSONArray("precipitation_probability_max"), 0)
                ?.roundToInt()
                ?.coerceIn(0, 100)
            val uvIndex = readFiniteDouble(daily.optJSONArray("uv_index_max"), 0)
                ?.takeIf { it >= 0.0 }
            return WeatherExtras(
                sunriseEpochMs = sunriseMs,
                sunsetEpochMs = sunsetMs,
                precipProbabilityPct = precipPct,
                uvIndex = uvIndex
            )
        }

        /**
         * Pure-JVM parser for Open-Meteo weather JSON responses.
         * Supports both `timeformat=unixtime` numeric timestamps and legacy ISO-8601 strings
         * already stored in cache.
         */
        fun parseWeatherJson(
            raw: String,
            cityLabel: String,
            timestamp: Long
        ): WeatherSnapshot? {
            if (raw.isBlank()) return null
            return try {
                val root = JSONObject(raw)
                val current = root.getJSONObject("current")
                val tempDouble = current.getDouble("temperature_2m")
                if (!tempDouble.isFinite()) return null
                val tempC = tempDouble.toInt()
                val apparentRaw = current.optDouble("apparent_temperature", tempDouble)
                val apparentC = if (apparentRaw.isFinite()) apparentRaw.toInt() else tempC
                val code = current.optInt("weather_code", 0)
                val utcOffsetSeconds = root.optInt("utc_offset_seconds", 0)

                val hourlyObj = root.optJSONObject("hourly")
                val hourlyList = mutableListOf<HourlyWeatherPoint>()
                if (hourlyObj != null) {
                    val times = hourlyObj.optJSONArray("time")
                    val temps = hourlyObj.optJSONArray("temperature_2m")
                    val codes = hourlyObj.optJSONArray("weather_code")
                    if (times != null && temps != null && codes != null) {
                        val availableCount = minOf(times.length(), temps.length(), codes.length())
                        val currentTimeRaw = current.opt("time")
                        val currentEpochSec = readEpochSeconds(currentTimeRaw)
                        val currentHourPrefix = if (currentTimeRaw is String) currentTimeRaw.take(13) else ""

                        var startIdx = 0
                        if (currentEpochSec != null) {
                            for (i in 0 until availableCount) {
                                val tSec = readEpochSeconds(times.opt(i))
                                if (tSec != null && tSec <= currentEpochSec) {
                                    startIdx = i
                                }
                            }
                        } else if (currentHourPrefix.isNotEmpty()) {
                            for (i in 0 until availableCount) {
                                val tStr = times.optString(i, "")
                                if (tStr.startsWith(currentHourPrefix)) {
                                    startIdx = i
                                    break
                                }
                            }
                        }

                        val endIdx = minOf(availableCount, startIdx + 6)
                        for (i in startIdx until endIdx) {
                            if (temps.isNull(i) || codes.isNull(i)) continue
                            val pointTemp = readFiniteDouble(temps, i) ?: continue
                            val pointCodeRaw = codes.opt(i)
                            val pointCode = when (pointCodeRaw) {
                                is Number -> pointCodeRaw.toInt()
                                is String -> pointCodeRaw.trim().toIntOrNull() ?: continue
                                else -> continue
                            }
                            val timeRaw = times.opt(i)
                            val pointEpochSec = readEpochSeconds(timeRaw)
                            val hourLabel = if (pointEpochSec != null) {
                                formatUtcOffsetEpochHour(pointEpochSec, utcOffsetSeconds)
                            } else {
                                val tStr = times.optString(i, "")
                                tStr.substringAfter("T", tStr).take(5)
                            }
                            hourlyList.add(
                                HourlyWeatherPoint(
                                    hourLabel = hourLabel,
                                    tempC = pointTemp.toInt(),
                                    code = pointCode
                                )
                            )
                        }
                    }
                }

                val extras = parseSunAndExtras(root)
                WeatherSnapshot(
                    cityLabel = cityLabel,
                    currentTempC = tempC,
                    apparentTempC = apparentC,
                    weatherCode = code,
                    conditionText = wmoDescription(code),
                    hourly = hourlyList,
                    updatedAtMillis = timestamp,
                    sunriseEpochMs = extras.sunriseEpochMs,
                    sunsetEpochMs = extras.sunsetEpochMs,
                    precipProbabilityPct = extras.precipProbabilityPct,
                    uvIndex = extras.uvIndex
                )
            } catch (_: Exception) {
                null
            }
        }

        private fun readEpochSeconds(raw: Any?): Long? = when (raw) {
            is Long -> if (raw > 0L) raw else null
            is Int -> if (raw > 0) raw.toLong() else null
            is Number -> {
                val d = raw.toDouble()
                if (d.isFinite() && d > 0.0) d.toLong() else null
            }
            is String -> raw.trim().toLongOrNull()?.takeIf { it > 0L }
            else -> null
        }

        private fun readPositiveEpochMs(arr: JSONArray?, index: Int): Long? {
            if (arr == null || index !in 0 until arr.length() || arr.isNull(index)) return null
            val sec = readEpochSeconds(arr.opt(index)) ?: return null
            return sec * 1000L
        }

        private fun readFiniteDouble(arr: JSONArray?, index: Int): Double? {
            if (arr == null || index !in 0 until arr.length() || arr.isNull(index)) return null
            val value = when (val raw = arr.opt(index)) {
                is Number -> raw.toDouble()
                is String -> raw.trim().toDoubleOrNull() ?: return null
                else -> return null
            }
            return if (value.isFinite()) value else null
        }
    }

    suspend fun getWeather(forceRefresh: Boolean = false): WeatherSnapshot? =
        withContext(Dispatchers.IO) {
            val settings = prefs.settingsFlow.first()
            val now = System.currentTimeMillis()
            val cached = parseWeatherJson(
                settings.cachedWeatherJson,
                settings.weatherCityLabel,
                settings.cachedWeatherTimestamp
            )
            if (!forceRefresh && cached != null && (now - settings.cachedWeatherTimestamp) < REFRESH_INTERVAL_MS) {
                return@withContext cached
            }

            val (lat, lon, hasLiveLocation) = resolveCoordinates(settings.weatherLat, settings.weatherLon)
            val resolvedCity = if (hasLiveLocation) {
                resolveCityName(lat, lon) ?: settings.weatherCityLabel
            } else {
                settings.weatherCityLabel
            }
            if (resolvedCity != settings.weatherCityLabel && resolvedCity.isNotBlank()) {
                prefs.setWeatherLocation(lat, lon, resolvedCity)
            }

            val urlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,apparent_temperature,weather_code&hourly=temperature_2m,weather_code&daily=sunrise,sunset,uv_index_max,precipitation_probability_max&forecast_days=1&timeformat=unixtime&timezone=auto",
                lat,
                lon
            )

            val freshJson = SafeNetworkGuard.fetchSafeHttpsBytes(
                urlString = urlStr,
                maxBytes = SafeNetworkGuard.MAX_WEATHER_JSON_BYTES,
                connectTimeoutMs = 8000,
                readTimeoutMs = 8000,
                userAgent = "LumeAndroid/${BuildConfig.VERSION_NAME}",
                maxRedirects = 0,
                allowedHosts = setOf("api.open-meteo.com")
            )?.toString(Charsets.UTF_8)

            if (!freshJson.isNullOrBlank()) {
                prefs.setCachedWeather(freshJson, now)
                parseWeatherJson(freshJson, resolvedCity, now) ?: cached
            } else {
                cached
            }
        }

    @SuppressLint("MissingPermission")
    private fun resolveCoordinates(fallbackLat: Double, fallbackLon: Double): Triple<Double, Double, Boolean> {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return Triple(fallbackLat, fallbackLon, false)

        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            if (loc != null) Triple(loc.latitude, loc.longitude, true)
            else Triple(fallbackLat, fallbackLon, false)
        } catch (_: Exception) {
            Triple(fallbackLat, fallbackLon, false)
        }
    }

    private suspend fun resolveCityName(lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        return withTimeoutOrNull(2_000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    val locales = context.resources.configuration.locales
                    val locale = if (!locales.isEmpty) locales[0] else Locale.US
                    val geocoder = Geocoder(context, locale)
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        val addr = addresses.firstOrNull()
                        val name = addr?.locality?.takeIf { it.isNotBlank() }
                            ?: addr?.subAdminArea?.takeIf { it.isNotBlank() }
                            ?: addr?.adminArea?.takeIf { it.isNotBlank() }
                        if (cont.isActive) cont.resume(name)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }
}
