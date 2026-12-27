package com.personal.standby

import com.personal.standby.ui.PermissionStatus
import com.personal.standby.ui.components.StopwatchStateHolder
import com.personal.standby.ui.theme.LumeColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase6DesignUnitTest {

    @Test
    fun allTextTokensPassWcagAaOnAllOledSurfaces() {
        val surfaces = listOf(
            "Background" to 0xFF000000L,
            "CardSurface" to 0xFF0E0E12L,
            "ElevatedSurface" to 0xFF18181FL
        )
        val texts = listOf(
            "TextPrimary" to 0xFFF5F5F7L,
            "TextSecondary" to 0xFFA6A6B4L,
            "TextMuted" to 0xFF8E8E9EL
        )
        for ((tName, tArgb) in texts) {
            for ((sName, sArgb) in surfaces) {
                val cr = LumeColors.contrastRatio(tArgb, sArgb)
                assertTrue(
                    "$tName on $sName failed WCAG AA (expected >= 4.5, got $cr)",
                    cr >= 4.5
                )
            }
        }
    }

    @Test
    fun stopwatchStateHolderPersistsElapsedAndComputesLapDeltas() {
        StopwatchStateHolder.reset()
        assertFalse(StopwatchStateHolder.running)
        assertEquals(0L, StopwatchStateHolder.elapsedAt(10_000L))

        StopwatchStateHolder.toggle(nowMs = 1_000L)
        assertTrue(StopwatchStateHolder.running)
        assertEquals(4_000L, StopwatchStateHolder.elapsedAt(5_000L))

        val lap1 = StopwatchStateHolder.recordLap(nowMs = 11_000L)
        assertNotNull(lap1)
        assertEquals(1, lap1!!.number)
        assertEquals(10_000L, lap1.totalMs)
        assertEquals(10_000L, lap1.deltaMs)

        val lap2 = StopwatchStateHolder.recordLap(nowMs = 26_000L)
        assertEquals(2, lap2!!.number)
        assertEquals(25_000L, lap2.totalMs)
        assertEquals(15_000L, lap2.deltaMs)

        StopwatchStateHolder.toggle(nowMs = 31_000L)
        assertFalse(StopwatchStateHolder.running)
        assertEquals(30_000L, StopwatchStateHolder.elapsedAt(99_000L))

        StopwatchStateHolder.reset()
        assertTrue(StopwatchStateHolder.laps.isEmpty())
    }

    @Test
    fun permissionStatusCountsReadyItemsAccurately() {
        val partial = PermissionStatus(
            notifications = true,
            listener = true,
            calendar = false,
            location = true,
            exactAlarms = true,
            overlay = true,
            fullScreenIntent = false,
            batteryUnrestricted = true
        )
        assertEquals(8, partial.totalCount)
        assertEquals(6, partial.readyCount)
    }
}
