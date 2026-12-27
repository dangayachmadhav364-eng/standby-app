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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class HourlyWeatherPoint(
    val hourLabel: String,
    val tempC: Int,
    val code: Int
)

data class WeatherSnapshot(
    val cityLabel: String,
    val currentTempC: Int,
    val apparentTempC: Int,
    val weatherCode: Int,
    val conditionText: String,
    val hourly: List<HourlyWeatherPoint>,
    val updatedAtMillis: Long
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
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,apparent_temperature,weather_code&hourly=temperature_2m,weather_code&forecast_days=1&timezone=auto",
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
                    val geocoder = Geocoder(context, Locale.getDefault())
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

    private fun parseWeatherJson(
        raw: String,
        cityLabel: String,
        timestamp: Long
    ): WeatherSnapshot? {
        if (raw.isBlank()) return null
        return runCatching {
            val root = JSONObject(raw)
            val current = root.getJSONObject("current")
            val tempC = current.getDouble("temperature_2m").toInt()
            val apparentC = current.optDouble("apparent_temperature", tempC.toDouble()).toInt()
            val code = current.optInt("weather_code", 0)

            val hourlyObj = root.optJSONObject("hourly")
            val hourlyList = mutableListOf<HourlyWeatherPoint>()
            if (hourlyObj != null) {
                val times = hourlyObj.optJSONArray("time")
                val temps = hourlyObj.optJSONArray("temperature_2m")
                val codes = hourlyObj.optJSONArray("weather_code")
                val currentHourPrefix = current.optString("time", "").take(13)
                var startIdx = 0
                if (times != null && currentHourPrefix.isNotEmpty()) {
                    for (i in 0 until times.length()) {
                        if (times.getString(i).startsWith(currentHourPrefix)) {
                            startIdx = i
                            break
                        }
                    }
                }
                if (times != null && temps != null && codes != null) {
                    val endIdx = minOf(times.length(), startIdx + 6)
                    for (i in startIdx until endIdx) {
                        val tStr = times.getString(i)
                        val hh = tStr.substringAfter("T", tStr).take(5)
                        hourlyList.add(
                            HourlyWeatherPoint(
                                hourLabel = hh,
                                tempC = temps.getDouble(i).toInt(),
                                code = codes.getInt(i)
                            )
                        )
                    }
                }
            }

            WeatherSnapshot(
                cityLabel = cityLabel,
                currentTempC = tempC,
                apparentTempC = apparentC,
                weatherCode = code,
                conditionText = wmoDescription(code),
                hourly = hourlyList,
                updatedAtMillis = timestamp
            )
        }.getOrNull()
    }
}
