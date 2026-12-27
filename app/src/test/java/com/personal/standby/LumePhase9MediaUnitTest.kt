package com.personal.standby

import com.personal.standby.media.MediaControllerBridge
import com.personal.standby.media.MediaNotificationBridge
import com.personal.standby.media.SessionCandidate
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
}
