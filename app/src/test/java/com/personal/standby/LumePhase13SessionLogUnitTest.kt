package com.personal.standby

import com.personal.standby.diagnostics.LumeSurface
import com.personal.standby.diagnostics.SessionEndReason
import com.personal.standby.diagnostics.SessionLogCodec
import com.personal.standby.diagnostics.SessionLogEntry
import com.personal.standby.diagnostics.SessionTrigger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class LumePhase13SessionLogUnitTest {

    @Test
    fun codecRoundTripsActiveAndClosedEntriesAndHandlesMalformedJson() {
        val entries = listOf(
            SessionLogEntry(
                id = 2L,
                surface = LumeSurface.ACTIVITY,
                trigger = SessionTrigger.AUTO_LAUNCH_LOCKED,
                startEpochMs = 1_767_139_200_000L,
                endEpochMs = null,
                lockedAtStart = true,
                overlayEnabled = true,
                canDrawOverlays = true,
                pluggedLabel = "AC",
                endReason = SessionEndReason.ACTIVE,
                versionName = "3.3.1"
            ),
            SessionLogEntry(
                id = 1L,
                surface = LumeSurface.OVERLAY,
                trigger = SessionTrigger.QS_TILE,
                startEpochMs = 1_767_135_600_000L,
                endEpochMs = 1_767_137_400_000L,
                lockedAtStart = false,
                overlayEnabled = true,
                canDrawOverlays = true,
                pluggedLabel = "WIRELESS",
                endReason = SessionEndReason.UNPLUG_KILLSWITCH,
                versionName = "3.3.1"
            )
        )

        val decoded = SessionLogCodec.decode(SessionLogCodec.encode(entries))
        assertEquals(2, decoded.size)
        assertEquals(LumeSurface.ACTIVITY, decoded[0].surface)
        assertEquals(SessionTrigger.AUTO_LAUNCH_LOCKED, decoded[0].trigger)
        assertNull(decoded[0].endEpochMs)
        assertTrue(decoded[0].lockedAtStart)
        assertEquals("AC", decoded[0].pluggedLabel)
        assertEquals(SessionEndReason.UNPLUG_KILLSWITCH, decoded[1].endReason)
        assertEquals(1_767_137_400_000L, decoded[1].endEpochMs)

        assertTrue(SessionLogCodec.decode("").isEmpty())
        assertTrue(SessionLogCodec.decode(null).isEmpty())
        assertTrue(SessionLogCodec.decode("{not-json").isEmpty())
    }

    @Test
    fun recordStartClosesStaleSameSurfaceEntryAndCapsRingBuffer() {
        val baseMs = 1_767_139_200_000L
        var list = emptyList<SessionLogEntry>()
        for (i in 1..(SessionLogCodec.MAX_ENTRIES + 10)) {
            list = SessionLogCodec.recordStart(
                existing = list,
                entry = SessionLogEntry(
                    id = i.toLong(),
                    surface = LumeSurface.ACTIVITY,
                    trigger = SessionTrigger.MANUAL,
                    startEpochMs = baseMs + i * 60_000L
                )
            )
        }
        assertEquals(SessionLogCodec.MAX_ENTRIES, list.size)
        assertEquals((SessionLogCodec.MAX_ENTRIES + 10).toLong(), list.first().id)
        assertNull(list.first().endEpochMs)
        // Previous same-surface active entry was auto-closed as SYSTEM_STOP
        assertEquals(SessionEndReason.SYSTEM_STOP, list[1].endReason)
        assertEquals(list.first().startEpochMs, list[1].endEpochMs)
    }

    @Test
    fun todayTotalsClampsOvernightSessionsAtLocalMidnight() {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.DECEMBER, 31, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val midnight = cal.timeInMillis
        val twoHoursBeforeMidnight = midnight - 2L * 3_600_000L
        val fiveThirtyFiveAm = midnight + (5L * 60L + 35L) * 60_000L
        val nowMs = midnight + 8L * 3_600_000L

        val entries = listOf(
            // Crosses midnight: 2h yesterday + 5h35m today -> only 5h35m counts today
            SessionLogEntry(
                id = 1L,
                surface = LumeSurface.ACTIVITY,
                trigger = SessionTrigger.AUTO_LAUNCH_LOCKED,
                startEpochMs = twoHoursBeforeMidnight,
                endEpochMs = fiveThirtyFiveAm,
                lockedAtStart = true
            ),
            // 15m overlay today
            SessionLogEntry(
                id = 2L,
                surface = LumeSurface.OVERLAY,
                trigger = SessionTrigger.WIDGET,
                startEpochMs = midnight + 6L * 3_600_000L,
                endEpochMs = midnight + 6L * 3_600_000L + 15L * 60_000L
            ),
            // Active 30m screen saver right now
            SessionLogEntry(
                id = 3L,
                surface = LumeSurface.SCREEN_SAVER,
                trigger = SessionTrigger.SCREEN_SAVER,
                startEpochMs = nowMs - 30L * 60_000L,
                endEpochMs = null
            )
        )

        val totals = SessionLogCodec.todayTotals(entries, nowMs, tz)
        assertEquals((5L * 60L + 35L) * 60_000L, totals.activityMs)
        assertEquals(15L * 60_000L, totals.overlayMs)
        assertEquals(30L * 60_000L, totals.screenSaverMs)
        assertEquals("5h 35m", SessionLogCodec.formatDuration(totals.activityMs))
        assertEquals("15m", SessionLogCodec.formatDuration(totals.overlayMs))
        assertEquals("30m", SessionLogCodec.formatDuration(totals.screenSaverMs))
    }

    @Test
    fun formatHelpersAndTriggerResolutionHandleAllCases() {
        assertEquals("0m", SessionLogCodec.formatDuration(0L))
        assertEquals("<1m", SessionLogCodec.formatDuration(15_000L))
        assertEquals("42m", SessionLogCodec.formatDuration(42L * 60_000L))
        assertEquals("2h 5m", SessionLogCodec.formatDuration((2L * 60L + 5L) * 60_000L))

        assertEquals("UNPLUGGED", SessionLogCodec.resolvePluggedLabel(0))
        assertEquals("AC", SessionLogCodec.resolvePluggedLabel(1))
        assertEquals("USB", SessionLogCodec.resolvePluggedLabel(2))
        assertEquals("WIRELESS", SessionLogCodec.resolvePluggedLabel(4))
        assertEquals("DOCK", SessionLogCodec.resolvePluggedLabel(8))

        assertEquals(
            SessionTrigger.QS_TILE,
            SessionLogCodec.resolveTriggerFromExtras("QS_TILE", lockScreenLaunch = true, autoResumed = false, fromChargingPrompt = false)
        )
        assertEquals(
            SessionTrigger.AUTO_RESUME_20S,
            SessionLogCodec.resolveTriggerFromExtras(null, lockScreenLaunch = false, autoResumed = true, fromChargingPrompt = true)
        )
        assertEquals(
            SessionTrigger.AUTO_LAUNCH_LOCKED,
            SessionLogCodec.resolveTriggerFromExtras("INVALID", lockScreenLaunch = true, autoResumed = false, fromChargingPrompt = false)
        )
        assertEquals(
            SessionTrigger.CHARGING_PROMPT,
            SessionLogCodec.resolveTriggerFromExtras(null, lockScreenLaunch = false, autoResumed = false, fromChargingPrompt = true)
        )
        assertEquals(
            SessionTrigger.MANUAL,
            SessionLogCodec.resolveTriggerFromExtras(null, lockScreenLaunch = false, autoResumed = false, fromChargingPrompt = false)
        )

        val now = 1_767_168_000_000L
        val report = SessionLogCodec.formatPlainText(
            entries = listOf(
                SessionLogEntry(
                    id = 1L,
                    surface = LumeSurface.ACTIVITY,
                    trigger = SessionTrigger.AUTO_LAUNCH_LOCKED,
                    startEpochMs = now - 60L * 60_000L,
                    endEpochMs = now,
                    lockedAtStart = true,
                    overlayEnabled = true,
                    canDrawOverlays = true,
                    pluggedLabel = "AC",
                    endReason = SessionEndReason.UNPLUG_KILLSWITCH,
                    versionName = "3.3.1"
                )
            ),
            nowEpochMs = now,
            timeZone = TimeZone.getTimeZone("UTC"),
            locale = Locale.US
        )
        assertTrue(report.contains("Activity=1h 0m"))
        assertTrue(report.contains("Auto-launch (Locked)"))
        assertTrue(report.contains("Locked"))
        assertTrue(report.contains("OverlayPref=ON"))
        assertTrue(report.contains("Draw=OK"))
        assertTrue(report.contains("v3.3.1"))

        val jsonStr = SessionLogCodec.encodeReportJson(
            entries = listOf(
                SessionLogEntry(
                    id = 1L,
                    surface = LumeSurface.ACTIVITY,
                    trigger = SessionTrigger.AUTO_LAUNCH_LOCKED,
                    startEpochMs = now - 60L * 60_000L,
                    endEpochMs = now,
                    lockedAtStart = true,
                    overlayEnabled = true,
                    canDrawOverlays = true,
                    pluggedLabel = "AC",
                    endReason = SessionEndReason.UNPLUG_KILLSWITCH,
                    versionName = "3.3.2"
                )
            ),
            nowEpochMs = now,
            appVersion = "3.3.2",
            timeZone = TimeZone.getTimeZone("UTC")
        )
        val obj = org.json.JSONObject(jsonStr)
        assertEquals(1, obj.getInt("schemaVersion"))
        assertEquals("3.3.2", obj.getString("appVersion"))
        assertEquals("UTC", obj.getString("timeZone"))
        assertEquals("1h 0m", obj.getJSONObject("todayTotals").getString("activityFormatted"))
        assertEquals(1, obj.getJSONArray("entries").length())
        assertEquals("ACTIVITY", obj.getJSONArray("entries").getJSONObject(0).getString("surface"))
    }
}
