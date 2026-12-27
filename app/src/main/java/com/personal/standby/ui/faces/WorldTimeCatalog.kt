package com.personal.standby.ui.faces

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

data class WorldCity(
    val code: String,
    val name: String,
    val timeZoneId: String,
    val lat: Double = 0.0,
    val lon: Double = 0.0
)

object WorldTimeCatalog {

    const val DEFAULT_CSV = "DEL,LON,NYC,TYO"

    val ALL_CITIES: List<WorldCity> = listOf(
        WorldCity("DEL", "New Delhi", "Asia/Kolkata", 28.6139, 77.2090),
        WorldCity("LON", "London", "Europe/London", 51.5074, -0.1278),
        WorldCity("NYC", "New York", "America/New_York", 40.7128, -74.0060),
        WorldCity("TYO", "Tokyo", "Asia/Tokyo", 35.6762, 139.6503),
        WorldCity("DXB", "Dubai", "Asia/Dubai", 25.2048, 55.2708),
        WorldCity("SIN", "Singapore", "Asia/Singapore", 1.3521, 103.8198),
        WorldCity("PAR", "Paris", "Europe/Paris", 48.8566, 2.3522),
        WorldCity("ZRH", "Zurich", "Europe/Zurich", 47.3769, 8.5417),
        WorldCity("HKG", "Hong Kong", "Asia/Hong_Kong", 22.3193, 114.1694),
        WorldCity("SYD", "Sydney", "Australia/Sydney", -33.8688, 151.2093),
        WorldCity("SFO", "San Francisco", "America/Los_Angeles", 37.7749, -122.4194),
        WorldCity("LAX", "Los Angeles", "America/Los_Angeles", 34.0522, -118.2437)
    )

    private val byCode = ALL_CITIES.associateBy { it.code }

    fun resolveCities(csv: String): List<WorldCity> {
        val parsed = csv.split(",")
            .map { it.trim().uppercase(Locale.US) }
            .mapNotNull { byCode[it] }
            .distinctBy { it.code }
        if (parsed.size >= 4) return parsed.take(4)

        val filled = parsed.toMutableList()
        for (fallback in ALL_CITIES) {
            if (filled.size >= 4) break
            if (filled.none { it.code == fallback.code }) {
                filled.add(fallback)
            }
        }
        return filled
    }

    fun toCsv(cities: List<WorldCity>): String =
        cities.take(4).joinToString(",") { it.code }

    fun cycleCityAt(currentCsv: String, slotIndex: Int): String {
        val list = resolveCities(currentCsv).toMutableList()
        if (slotIndex !in list.indices) return toCsv(list)
        val current = list[slotIndex]
        val startIdx = ALL_CITIES.indexOfFirst { it.code == current.code }.coerceAtLeast(0)
        for (step in 1..ALL_CITIES.size) {
            val candidate = ALL_CITIES[(startIdx + step) % ALL_CITIES.size]
            if (list.none { it.code == candidate.code }) {
                list[slotIndex] = candidate
                break
            }
        }
        return toCsv(list)
    }

    fun formatUtcOffset(timeZone: TimeZone, epochMillis: Long): String {
        val offsetMs = timeZone.getOffset(epochMillis)
        val sign = if (offsetMs >= 0) "+" else "-"
        val totalMin = abs(offsetMs) / 60_000
        val h = totalMin / 60
        val m = totalMin % 60
        return if (m == 0) "UTC$sign$h" else String.format(Locale.US, "UTC%s%d:%02d", sign, h, m)
    }

    fun isDaytime(timeZone: TimeZone, epochMillis: Long): Boolean {
        val hour = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }
            .get(Calendar.HOUR_OF_DAY)
        return hour in 6..18
    }
}
