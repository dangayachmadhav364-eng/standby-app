package com.personal.standby.ui.faces

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Pure JVM equirectangular projection, solar day/night terminator math,
 * and simplified low-poly continent land-mask polygons for the StandBy World Map clock.
 *
 * Uses zero Android dependencies so all geometry and astronomy invariants are unit-testable.
 */
object WorldMapMath {

    /**
     * Projects latitude (-90..90) and longitude (-180..180) onto normalized (0..1, 0..1) map space
     * using equirectangular projection cropped to latitudes [-58°, +78°] (classic StandBy framing,
     * keeping continents large and omitting Antarctica dead space).
     */
    const val MIN_LAT = -58.0
    const val MAX_LAT = 78.0

    fun projectX(lonDeg: Double): Float {
        val clamped = lonDeg.coerceIn(-180.0, 180.0)
        return ((clamped + 180.0) / 360.0).toFloat()
    }

    fun projectY(latDeg: Double): Float {
        val clamped = latDeg.coerceIn(MIN_LAT, MAX_LAT)
        return ((MAX_LAT - clamped) / (MAX_LAT - MIN_LAT)).toFloat()
    }

    /**
     * Approximate day of year (1..365) derived strictly from UTC epoch milliseconds.
     */
    fun utcDayOfYear(epochMillis: Long): Int {
        val daysSinceEpoch = floor(epochMillis / 86_400_000.0).toLong()
        val wrapped = ((daysSinceEpoch % 365L) + 365L) % 365L
        return wrapped.toInt() + 1
    }

    /**
     * Approximate solar declination in degrees (`[-23.44, +23.44]`).
     */
    fun solarDeclinationDeg(epochMillis: Long): Double {
        val doy = utcDayOfYear(epochMillis)
        return -23.44 * cos(2.0 * PI * (doy + 10) / 365.0)
    }

    /**
     * Subsolar longitude in degrees (`[-180, +180]`) where solar noon is currently occurring.
     */
    fun subsolarLongitudeDeg(epochMillis: Long): Double {
        val dayMs = ((epochMillis % 86_400_000L) + 86_400_000L) % 86_400_000L
        val utcHours = dayMs / 3_600_000.0
        val raw = (12.0 - utcHours) * 15.0
        return ((raw + 540.0) % 360.0) - 180.0
    }

    /**
     * Returns solar altitude sine `sin(α) = sin(lat)*sin(decl) + cos(lat)*cos(decl)*cos(H)`.
     * Positive values are daylight; values near 0 form the twilight terminator.
     */
    fun solarElevationSin(latDeg: Double, lonDeg: Double, epochMillis: Long): Double {
        val declRad = solarDeclinationDeg(epochMillis) * PI / 180.0
        val latRad = latDeg * PI / 180.0
        val hourAngleRad = (lonDeg - subsolarLongitudeDeg(epochMillis)) * PI / 180.0
        return sin(latRad) * sin(declRad) + cos(latRad) * cos(declRad) * cos(hourAngleRad)
    }

    fun isDaylight(latDeg: Double, lonDeg: Double, epochMillis: Long): Boolean =
        solarElevationSin(latDeg, lonDeg, epochMillis) > 0.0

    /**
     * Classic point-in-polygon ray-casting test over closed `(lon, lat)` flat float arrays
     * (`[lon0, lat0, lon1, lat1, ...]`). Zero allocations.
     */
    fun pointInPolygon(lonDeg: Double, latDeg: Double, polyLonLat: FloatArray): Boolean {
        val count = polyLonLat.size / 2
        if (count < 3) return false
        var inside = false
        var j = count - 1
        for (i in 0 until count) {
            val xi = polyLonLat[i * 2].toDouble()
            val yi = polyLonLat[i * 2 + 1].toDouble()
            val xj = polyLonLat[j * 2].toDouble()
            val yj = polyLonLat[j * 2 + 1].toDouble()
            val intersects = ((yi > latDeg) != (yj > latDeg)) &&
                (lonDeg < (xj - xi) * (latDeg - yi) / ((yj - yi).let { if (it == 0.0) 1e-9 else it }) + xi)
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    fun isLand(lonDeg: Double, latDeg: Double): Boolean {
        for (idx in LAND_POLYGONS.indices) {
            if (pointInPolygon(lonDeg, latDeg, LAND_POLYGONS[idx])) return true
        }
        return false
    }

    /**
     * Simplified continent & major island outlines in `(lon, lat)` pairs for crisp OLED dot-matrix rendering.
     */
    val LAND_POLYGONS: Array<FloatArray> = arrayOf(
        // North America
        floatArrayOf(
            -168f, 65f, -162f, 70f, -140f, 70f, -124f, 68f, -108f, 68f, -94f, 66f,
            -84f, 62f, -79f, 54f, -66f, 58f, -55f, 50f, -66f, 44f, -73f, 40f,
            -80f, 25f, -83f, 29f, -95f, 29f, -97f, 22f, -89f, 21f, -83f, 10f,
            -78f, 8f, -86f, 12f, -96f, 16f, -106f, 20f, -114f, 29f, -120f, 33f,
            -124f, 38f, -125f, 42f, -125f, 49f, -135f, 57f, -152f, 59f, -164f, 55f
        ),
        // Greenland
        floatArrayOf(
            -44f, 60f, -53f, 66f, -58f, 75f, -38f, 78f, -20f, 75f, -22f, 67f, -34f, 64f
        ),
        // South America
        floatArrayOf(
            -78f, 10f, -72f, 12f, -60f, 8f, -50f, 2f, -35f, -6f, -38f, -14f,
            -42f, -23f, -50f, -29f, -57f, -37f, -65f, -45f, -68f, -54f, -73f, -52f,
            -73f, -40f, -71f, -28f, -72f, -18f, -81f, -5f, -78f, 4f
        ),
        // Europe (including Iberia, Italy, Scandinavia)
        floatArrayOf(
            -9f, 37f, -9f, 43f, -2f, 43f, -4f, 48f, 2f, 51f, 8f, 54f,
            10f, 58f, 6f, 62f, 14f, 68f, 26f, 71f, 32f, 69f, 30f, 60f,
            24f, 58f, 20f, 55f, 29f, 46f, 26f, 40f, 20f, 39f, 16f, 42f,
            12f, 44f, 5f, 43f, 0f, 39f, -5f, 36f
        ),
        // UK & Ireland
        floatArrayOf(
            -6f, 50f, -5f, 55f, -2f, 58f, 1f, 53f, 1f, 51f
        ),
        // Africa
        floatArrayOf(
            -16f, 15f, -13f, 28f, -6f, 36f, 10f, 37f, 20f, 32f, 32f, 31f,
            39f, 21f, 43f, 12f, 51f, 11f, 45f, 2f, 41f, -10f, 36f, -20f,
            30f, -31f, 20f, -35f, 15f, -28f, 12f, -16f, 9f, -1f, 10f, 4f,
            -4f, 5f, -14f, 10f
        ),
        // Madagascar
        floatArrayOf(
            44f, -25f, 47f, -25f, 50f, -14f, 48f, -13f, 44f, -19f
        ),
        // Asia + Middle East + India + SE Asia
        floatArrayOf(
            27f, 41f, 32f, 69f, 58f, 71f, 88f, 73f, 120f, 72f, 148f, 70f,
            172f, 66f, 160f, 58f, 142f, 54f, 134f, 44f, 128f, 35f, 122f, 39f,
            122f, 30f, 116f, 22f, 108f, 21f, 109f, 12f, 105f, 1f, 103.2f, 0.5f, 99f, 6f,
            96f, 17f, 89f, 22f, 85f, 19f, 80f, 8f, 77f, 8f, 72f, 21f,
            66f, 25f, 56f, 26f, 59f, 22f, 52f, 16f, 43f, 13f, 35f, 29f,
            35f, 36f, 27f, 36f
        ),
        // Sri Lanka
        floatArrayOf(
            79.6f, 6.0f, 81.8f, 6.0f, 81.5f, 9.6f, 79.8f, 9.5f
        ),
        // Japan
        floatArrayOf(
            130f, 31f, 136f, 33f, 141.5f, 36f, 145f, 44f, 141.5f, 44.5f, 137f, 37f, 131f, 34f
        ),
        // Indonesia / Maritime SE Asia
        floatArrayOf(
            95f, 5f, 105f, -6f, 115f, -8f, 120f, -8f, 115f, -6f, 103f, 0f
        ),
        floatArrayOf(
            109f, 1f, 118f, 6f, 118f, -2f, 111f, -3f
        ),
        // Australia
        floatArrayOf(
            114f, -22f, 122f, -18f, 131f, -12f, 136f, -12f, 142f, -11f,
            148f, -19f, 153.5f, -27f, 152f, -37f, 141f, -38f, 132f, -32f,
            122f, -34f, 115f, -34f, 113f, -26f
        ),
        // New Zealand
        floatArrayOf(
            167f, -46f, 173f, -41f, 178f, -36f, 174f, -35f, 169f, -42f
        )
    )
}
