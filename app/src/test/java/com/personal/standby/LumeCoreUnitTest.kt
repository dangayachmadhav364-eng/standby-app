package com.personal.standby

import com.personal.standby.data.CalendarEventItem
import com.personal.standby.data.deduplicateCalendarEvents
import com.personal.standby.prefs.BeatMode
import com.personal.standby.ui.faces.quantizeSubsecond
import com.personal.standby.ui.theme.LumeColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LumeCoreUnitTest {

    @Test
    fun beatModeQuantizationMatchesHorologySpecs() {
        assertEquals(0.0, quantizeSubsecond(0.95, BeatMode.QUARTZ_1HZ), 1e-6)
        assertEquals(0.5, quantizeSubsecond(0.56, BeatMode.HIGH_BEAT_8HZ), 1e-6)
        assertEquals(0.875, quantizeSubsecond(0.99, BeatMode.HIGH_BEAT_8HZ), 1e-6)
        assertEquals(0.42, quantizeSubsecond(0.42, BeatMode.CONTINUOUS), 1e-6)
    }

    @Test
    fun calendarDeduplicationCollapsesSameDayDuplicatesAndKeepsOngoingEvents() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 23, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = baseCal.timeInMillis
        val raw = listOf(
            // Past event -> filtered out
            CalendarEventItem("Finished Sync", now - 7_200_000L, now - 3_600_000L, false),
            // Ongoing event -> kept!
            CalendarEventItem("Ongoing Lecture", now - 1_800_000L, now + 1_800_000L, false),
            // Duplicate all-day holiday across two calendars -> collapsed to 1
            CalendarEventItem("Hazarat Ali's Birthday", now + 86_400_000L, now + 172_800_000L, true),
            CalendarEventItem("  hazarat ali's birthday ", now + 86_400_000L, now + 172_800_000L, true),
            // Distinct event -> kept
            CalendarEventItem("Team Review", now + 7_200_000L, now + 10_800_000L, false)
        )

        val cleaned = deduplicateCalendarEvents(raw, nowMillis = now, limit = 5)
        assertEquals(3, cleaned.size)
        assertEquals("Ongoing Lecture", cleaned[0].title)
        assertTrue(cleaned[0].timeLabel.startsWith("Now"))
        assertEquals("Hazarat Ali's Birthday", cleaned[1].title)
        assertEquals("Team Review", cleaned[2].title)
    }

    @Test
    fun allAccentSwatchesAndNightCrimsonMeetWcagAaContrast() {
        fun contrastRatio(c1: Long, c2: Long): Double {
            val l1 = LumeColors.relativeLuminance(c1)
            val l2 = LumeColors.relativeLuminance(c2)
            val hi = maxOf(l1, l2)
            val lo = minOf(l1, l2)
            return (hi + 0.05) / (lo + 0.05)
        }

        val palette = LumeColors.AccentSwatches.map { it.second } + listOf(0xFFD91E18L)
        for (accent in palette) {
            val fg = LumeColors.onAccentArgb(accent)
            val cr = contrastRatio(accent, fg)
            assertTrue("Contrast too low for 0x${accent.toString(16)}: $cr", cr >= 4.5)
        }
    }
}
