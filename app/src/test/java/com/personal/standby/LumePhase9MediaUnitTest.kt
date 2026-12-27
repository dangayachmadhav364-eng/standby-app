package com.personal.standby

import com.personal.standby.data.BatteryMonitor
import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.MediaNotificationBridge
import com.personal.standby.media.SessionCandidate
import com.personal.standby.media.StandByNotificationListenerService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LumePhase9MediaUnitTest {

    private val fullComponent =
        "com.personal.standby/com.personal.standby.media.StandByNotificationListenerService"
    private val shortComponent =
        "com.personal.standby/.media.StandByNotificationListenerService"

    @Test
    fun matchesListenerComponentMatchesExactFullAndShortNames() {
        assertTrue(
            MediaNotificationBridge.matchesListenerComponent(
                enabledSetting = fullComponent,
                fullComponent = fullComponent,
                shortComponent = shortComponent
            )
        )
        assertTrue(
            MediaNotificationBridge.matchesListenerComponent(
                enabledSetting = shortComponent,
                fullComponent = fullComponent,
                shortComponent = shortComponent
            )
        )
        assertTrue(
            MediaNotificationBridge.matchesListenerComponent(
                enabledSetting = "com.other.app/.OtherListener: $shortComponent :com.third/.Svc",
                fullComponent = fullComponent,
                shortComponent = shortComponent
            )
        )
    }

    @Test
    fun matchesListenerComponentRejectsBlankAndPrefixCollisions() {
        assertFalse(
            MediaNotificationBridge.matchesListenerComponent(
                enabledSetting = null,
                fullComponent = fullComponent,
                shortComponent = shortComponent
            )
        )
        assertFalse(
            MediaNotificationBridge.matchesListenerComponent(
                enabledSetting = "   ",
                fullComponent = fullComponent,
                shortComponent = shortComponent
            )
        )
        assertFalse(
            MediaNotificationBridge.matchesListenerComponent(
                enabledSetting = "com.personal.standby.fake/.media.StandByNotificationListenerService",
                fullComponent = fullComponent,
                shortComponent = shortComponent
            )
        )
        assertFalse(
            MediaNotificationBridge.matchesListenerComponent(
                enabledSetting = "${fullComponent}Extra",
                fullComponent = fullComponent,
                shortComponent = shortComponent
            )
        )
    }

    @Test
    fun pickBestSessionIndexReturnsMinusOneWhenEmpty() {
        assertEquals(-1, MediaControllerBridge.pickBestSessionIndex(emptyList()))
    }

    @Test
    fun pickBestSessionIndexPrioritizesPlayingAndRealMetadataOverStaleSessions() {
        // Playing with title beats paused with title+actions and stale actions-only
        val playingWins = listOf(
            SessionCandidate(isPlayingOrBuffering = false, hasTitle = false, hasActions = true),
            SessionCandidate(isPlayingOrBuffering = false, hasTitle = true, hasActions = true),
            SessionCandidate(isPlayingOrBuffering = true, hasTitle = true, hasActions = false)
        )
        assertEquals(2, MediaControllerBridge.pickBestSessionIndex(playingWins))

        // Playing without title still beats paused with title+actions
        val bufferingBeatsPaused = listOf(
            SessionCandidate(isPlayingOrBuffering = false, hasTitle = true, hasActions = true),
            SessionCandidate(isPlayingOrBuffering = true, hasTitle = false, hasActions = false)
        )
        assertEquals(1, MediaControllerBridge.pickBestSessionIndex(bufferingBeatsPaused))

        // Paused with title beats dead/untitled session with stale actions
        val pausedWithTitleBeatsDead = listOf(
            SessionCandidate(isPlayingOrBuffering = false, hasTitle = false, hasActions = true),
            SessionCandidate(isPlayingOrBuffering = false, hasTitle = true, hasActions = false)
        )
        assertEquals(1, MediaControllerBridge.pickBestSessionIndex(pausedWithTitleBeatsDead))
    }

    @Test
    fun resolveCompactActionIndicesPrefersValidExtraAndFallsBackSafely() {
        assertEquals(
            listOf(1, 2, 3),
            StandByNotificationListenerService.resolveCompactActionIndices(intArrayOf(1, 2, 3), actionCount = 5)
        )
        assertEquals(
            listOf(1, 2),
            StandByNotificationListenerService.resolveCompactActionIndices(intArrayOf(-1, 1, 1, 2, 9), actionCount = 4)
        )
        assertEquals(
            listOf(0, 1, 2),
            StandByNotificationListenerService.resolveCompactActionIndices(null, actionCount = 5)
        )
        assertEquals(
            listOf(0),
            StandByNotificationListenerService.resolveCompactActionIndices(intArrayOf(9), actionCount = 1)
        )
        assertEquals(
            emptyList<Int>(),
            StandByNotificationListenerService.resolveCompactActionIndices(null, actionCount = 0)
        )
    }

    @Test
    fun computeOverheatingUsesRealisticThresholdsAndHysteresis() {
        // Normal fast-charging temps (40–44.9 °C) must NOT throttle clocks to 1 Hz
        assertFalse(BatteryMonitor.computeOverheating(40.1f, wasOverheating = false))
        assertFalse(BatteryMonitor.computeOverheating(42.5f, wasOverheating = false))
        assertFalse(BatteryMonitor.computeOverheating(44.9f, wasOverheating = false))

        // Triggers at 45.0 °C+
        assertTrue(BatteryMonitor.computeOverheating(45.0f, wasOverheating = false))
        assertTrue(BatteryMonitor.computeOverheating(46.2f, wasOverheating = false))

        // Hysteresis keeps thermal-safe active until temp drops to <= 42.0 °C
        assertTrue(BatteryMonitor.computeOverheating(43.5f, wasOverheating = true))
        assertTrue(BatteryMonitor.computeOverheating(42.1f, wasOverheating = true))
        assertFalse(BatteryMonitor.computeOverheating(42.0f, wasOverheating = true))

        // Bogus / non-finite sensor values never lock the app into thermal safe mode
        assertFalse(BatteryMonitor.computeOverheating(Float.NaN, wasOverheating = false))
        assertFalse(BatteryMonitor.computeOverheating(412.0f, wasOverheating = false))
    }
}
