package com.personal.standby

import com.personal.standby.prefs.BeatMode
import com.personal.standby.prefs.ClockFaceId
import com.personal.standby.prefs.WidgetType
import com.personal.standby.ui.faces.ChronoStateHolder
import com.personal.standby.ui.faces.ClockTickPolicy
import com.personal.standby.ui.faces.TickRateMode
import com.personal.standby.ui.faces.WorldTimeCatalog
import com.personal.standby.ui.pages.AlbumGlowExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class LumePhase3CUnitTest {

    @Test
    fun albumGlowExtractorClampsBrightColorsAndHandlesEmptyOrDarkInputs() {
        assertEquals(0xFF000000L, AlbumGlowExtractor.extractMutedGlowArgb(intArrayOf()))
        assertEquals(0xFF000000L, AlbumGlowExtractor.extractMutedGlowArgb(intArrayOf(0xFF050505.toInt())))

        val brightOrange = IntArray(16) { 0xFFFF6600.toInt() }
        val glow = AlbumGlowExtractor.extractMutedGlowArgb(brightOrange)
        val r = ((glow shr 16) and 0xFF).toInt()
        val g = ((glow shr 8) and 0xFF).toInt()
        val b = (glow and 0xFF).toInt()
        assertTrue("Expected muted glow max channel <= 88, got ($r,$g,$b)", maxOf(r, g, b) <= 88)
        assertTrue("Expected red-dominant orange tint, got ($r,$g,$b)", r > g && g > b)
    }

    @Test
    fun chronoTachymeterAndLapSplitsWorkCleanly() {
        assertNull(ChronoStateHolder.tachymeterUnitsPerHour(5_000L))
        assertNull(ChronoStateHolder.tachymeterUnitsPerHour(65_000L))
        assertEquals(120, ChronoStateHolder.tachymeterUnitsPerHour(30_000L))
        assertEquals(60, ChronoStateHolder.tachymeterUnitsPerHour(60_000L))
        assertEquals(500, ChronoStateHolder.tachymeterUnitsPerHour(7_200L))

        ChronoStateHolder.reset()
        ChronoStateHolder.toggle(nowMs = 1_000L)
        val lap1 = ChronoStateHolder.recordLap(nowMs = 11_000L)
        assertNotNull(lap1)
        assertEquals(1, lap1!!.number)
        assertEquals(10_000L, lap1.totalMs)
        assertEquals(10_000L, lap1.deltaMs)

        val lap2 = ChronoStateHolder.recordLap(nowMs = 26_000L)
        assertEquals(2, lap2!!.number)
        assertEquals(25_000L, lap2.totalMs)
        assertEquals(15_000L, lap2.deltaMs)

        ChronoStateHolder.reset()
        assertTrue(ChronoStateHolder.laps.isEmpty())
    }

    @Test
    fun worldTimeCatalogResolvesDeduplicatesCyclesAndFormatsOffsets() {
        val resolved = WorldTimeCatalog.resolveCities("del, del, bad, lon")
        assertEquals(4, resolved.size)
        assertEquals("DEL", resolved[0].code)
        assertEquals("LON", resolved[1].code)
        assertEquals(4, resolved.map { it.code }.toSet().size)

        val cycled = WorldTimeCatalog.cycleCityAt("DEL,LON,NYC,TYO", 0)
        val after = WorldTimeCatalog.resolveCities(cycled)
        assertEquals(4, after.map { it.code }.toSet().size)
        assertNotEquals("DEL", after[0].code)

        assertEquals("UTC+5:30", WorldTimeCatalog.formatUtcOffset(TimeZone.getTimeZone("Asia/Kolkata"), 0L))
    }

    @Test
    fun clockTickPolicyRespectsSelectedDigitalFaceInWidgetsPage() {
        assertEquals(
            TickRateMode.SECOND_ALIGNED,
            ClockTickPolicy.resolveTickMode(
                currentPage = 1,
                selectedFace = ClockFaceId.FLIP_CLOCK,
                beatMode = BeatMode.CONTINUOUS,
                leftWidget = WidgetType.CLOCK,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = false,
                isOverheating = false
            )
        )
        assertEquals(
            TickRateMode.INTERVAL_125MS,
            ClockTickPolicy.resolveTickMode(
                currentPage = 1,
                selectedFace = ClockFaceId.RAILWAY,
                beatMode = BeatMode.HIGH_BEAT_8HZ,
                leftWidget = WidgetType.CLOCK,
                rightWidget = WidgetType.MEDIA,
                chronoRunning = false,
                isOverheating = false
            )
        )
    }
}
