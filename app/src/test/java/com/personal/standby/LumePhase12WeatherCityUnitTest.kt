package com.personal.standby

import com.personal.standby.data.WeatherRepository
import com.personal.standby.data.WeatherSnapshot
import com.personal.standby.ui.components.WorldCitySlotEditor
import com.personal.standby.ui.faces.WorldTimeCatalog
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class LumePhase12WeatherCityUnitTest {

    @Test
    fun weatherSnapshotDefaultsNewSolarAndExtraFieldsToNull() {
        val snapshot = WeatherSnapshot(
            cityLabel = "Delhi",
            currentTempC = 24,
            apparentTempC = 23,
            weatherCode = 0,
            conditionText = "Clear",
            hourly = emptyList(),
            updatedAtMillis = 1_735_531_200_000L
        )
        assertNull(snapshot.sunriseEpochMs)
        assertNull(snapshot.sunsetEpochMs)
        assertNull(snapshot.precipProbabilityPct)
        assertNull(snapshot.uvIndex)
    }

    @Test
    fun parseWeatherJsonExtractsUnixtimeHourlyAndDailyExtras() {
        val sunriseSec = 1_735_521_000L
        val sunsetSec = 1_735_558_800L
        val currentSec = 1_735_536_900L // 15 min into hour starting 1_735_536_000
        val istOffsetSec = 19_800 // UTC+05:30

        val json = """
            {
              "utc_offset_seconds": $istOffsetSec,
              "current": {
                "time": $currentSec,
                "temperature_2m": 22.7,
                "apparent_temperature": 21.3,
                "weather_code": 2
              },
              "hourly": {
                "time": [
                  ${1_735_532_400L},
                  ${1_735_536_000L},
                  ${1_735_539_600L},
                  ${1_735_543_200L}
                ],
                "temperature_2m": [20.1, 22.5, 24.0, 25.2],
                "weather_code": [1, 2, 0, 0]
              },
              "daily": {
                "time": [1735497000],
                "sunrise": [$sunriseSec],
                "sunset": [$sunsetSec],
                "uv_index_max": [6.4],
                "precipitation_probability_max": [42]
              }
            }
        """.trimIndent()

        val parsed = WeatherRepository.parseWeatherJson(json, "New Delhi", 1_735_537_000_000L)
        assertNotNull(parsed)
        parsed!!

        assertEquals("New Delhi", parsed.cityLabel)
        assertEquals(22, parsed.currentTempC)
        assertEquals(21, parsed.apparentTempC)
        assertEquals(2, parsed.weatherCode)
        assertEquals("Partly Cloudy", parsed.conditionText)
        assertEquals(sunriseSec * 1000L, parsed.sunriseEpochMs)
        assertEquals(sunsetSec * 1000L, parsed.sunsetEpochMs)
        assertEquals(42, parsed.precipProbabilityPct)
        assertNotNull(parsed.uvIndex)
        assertEquals(6.4, parsed.uvIndex!!, 0.0001)

        // Should align startIdx to latest hourly timestamp <= currentSec (index 1 -> 3 points left)
        assertEquals(3, parsed.hourly.size)
        val expectedStartLabel = WeatherRepository.formatUtcOffsetEpochHour(1_735_536_000L, istOffsetSec)
        assertEquals(expectedStartLabel, parsed.hourly[0].hourLabel)
        assertEquals(22, parsed.hourly[0].tempC)
        assertEquals(2, parsed.hourly[0].code)
    }

    @Test
    fun parseWeatherJsonRemainsResilientToLegacyIsoCacheAndMissingDailyExtras() {
        val legacyJson = """
            {
              "current": {
                "time": "2026-12-30T09:15",
                "temperature_2m": 18.4,
                "weather_code": 61
              },
              "hourly": {
                "time": ["2026-12-30T08:00", "2026-12-30T09:00", "2026-12-30T10:00"],
                "temperature_2m": [17.0, 18.4, 19.2],
                "weather_code": [3, 61, 80]
              }
            }
        """.trimIndent()

        val parsed = WeatherRepository.parseWeatherJson(legacyJson, "London", 999L)
        assertNotNull(parsed)
        parsed!!

        assertEquals(18, parsed.currentTempC)
        assertEquals(18, parsed.apparentTempC)
        assertEquals("Rain", parsed.conditionText)
        assertNull(parsed.sunriseEpochMs)
        assertNull(parsed.sunsetEpochMs)
        assertNull(parsed.precipProbabilityPct)
        assertNull(parsed.uvIndex)
        assertEquals(2, parsed.hourly.size)
        assertEquals("09:00", parsed.hourly[0].hourLabel)
        assertEquals("10:00", parsed.hourly[1].hourLabel)
    }

    @Test
    fun parseSunAndExtrasHandlesNullsBoundsAndMalformedValuesIndependently() {
        val messy = JSONObject(
            """
            {
              "daily": {
                "sunrise": [null],
                "sunset": ["2026-12-30T17:45"],
                "precipitation_probability_max": [145],
                "uv_index_max": [-2.0]
              }
            }
            """.trimIndent()
        )
        val extras1 = WeatherRepository.parseSunAndExtras(messy)
        assertNull(extras1.sunriseEpochMs)
        assertNull(extras1.sunsetEpochMs)
        assertEquals(100, extras1.precipProbabilityPct)
        assertNull(extras1.uvIndex)

        val negativePrecip = JSONObject(
            """
            {
              "daily": {
                "sunrise": [-10],
                "sunset": [0],
                "precipitation_probability_max": [-12],
                "uv_index_max": [0.0]
              }
            }
            """.trimIndent()
        )
        val extras2 = WeatherRepository.parseSunAndExtras(negativePrecip)
        assertNull(extras2.sunriseEpochMs)
        assertNull(extras2.sunsetEpochMs)
        assertEquals(0, extras2.precipProbabilityPct)
        assertNotNull(extras2.uvIndex)
        assertEquals(0.0, extras2.uvIndex!!, 0.0001)

        // Blank and invalid JSON still fail closed to null
        assertNull(WeatherRepository.parseWeatherJson("", "Delhi", 0L))
        assertNull(WeatherRepository.parseWeatherJson("{broken", "Delhi", 0L))

        // Partial hourly arrays (null temp entry) should skip bad row instead of failing snapshot
        val partialHourly = """
            {
              "current": { "time": 1735536000, "temperature_2m": 15.0, "weather_code": 0 },
              "hourly": {
                "time": [1735536000, 1735539600],
                "temperature_2m": [null, 16.5],
                "weather_code": [0, 1]
              }
            }
        """.trimIndent()
        val parsedPartial = WeatherRepository.parseWeatherJson(partialHourly, "Paris", 123L)
        assertNotNull(parsedPartial)
        assertEquals(1, parsedPartial!!.hourly.size)
        assertEquals(16, parsedPartial.hourly[0].tempC)
    }

    @Test
    fun formatSunTimeAndOffsetHourAreTimezoneSafe() {
        val utc = TimeZone.getTimeZone("UTC")
        val ist = TimeZone.getTimeZone("Asia/Kolkata")
        // 2026-01-01T01:30:00Z == 07:00 IST
        val epochSec = 1_767_231_000L
        assertEquals("01:30", WeatherRepository.formatSunTime(epochSec * 1000L, utc, use24Hour = true))
        assertEquals("1:30 AM", WeatherRepository.formatSunTime(epochSec * 1000L, utc, use24Hour = false))
        assertEquals("07:00", WeatherRepository.formatSunTime(epochSec * 1000L, ist, use24Hour = true))
        assertEquals("07:00", WeatherRepository.formatUtcOffsetEpochHour(epochSec, 19_800))
        // Negative offset wrapping across midnight: 01:30Z - 5h = 20:30 previous day
        assertEquals("20:30", WeatherRepository.formatUtcOffsetEpochHour(epochSec, -18_000))
    }

    @Test
    fun replaceCitySlotReplacesSwapsAndRejectsInvalidInputs() {
        val initial = WorldTimeCatalog.DEFAULT_CSV // DEL,LON,NYC,TYO

        // Standard replacement (case-insensitive + whitespace)
        assertEquals("SFO,LON,NYC,TYO", WorldCitySlotEditor.replaceCitySlot(initial, 0, " sfo "))
        assertEquals("DEL,LON,NYC,DXB", WorldCitySlotEditor.replaceCitySlot(initial, 3, "DXB"))

        // Selecting a city already present in another slot swaps cleanly without duplicates
        assertEquals("LON,DEL,NYC,TYO", WorldCitySlotEditor.replaceCitySlot(initial, 1, "del"))
        assertEquals("TYO,LON,NYC,DEL", WorldCitySlotEditor.replaceCitySlot(initial, 0, "TYO"))

        // Selecting the same city in the same slot is a no-op
        assertEquals(initial, WorldCitySlotEditor.replaceCitySlot(initial, 2, "NYC"))

        // Unknown city code or out-of-bounds slot returns normalized CSV unchanged
        assertEquals(initial, WorldCitySlotEditor.replaceCitySlot(initial, 0, "ZZZ"))
        assertEquals(initial, WorldCitySlotEditor.replaceCitySlot(initial, -1, "PAR"))
        assertEquals(initial, WorldCitySlotEditor.replaceCitySlot(initial, 4, "PAR"))

        // Empty CSV normalizes from defaults before replacing
        val fromEmpty = WorldCitySlotEditor.replaceCitySlot("", 0, "PAR")
        assertEquals("PAR,LON,NYC,TYO", fromEmpty)
        assertTrue(WorldTimeCatalog.resolveCities(fromEmpty).map { it.code }.distinct().size == 4)
    }
}
