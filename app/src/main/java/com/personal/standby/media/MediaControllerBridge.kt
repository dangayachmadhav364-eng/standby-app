package com.personal.standby.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NowPlayingState(
    val hasPermission: Boolean = false,
    val hasActiveSession: Boolean = false,
    val packageName: String = "",
    val title: String = "Nothing Playing",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val lastPositionUpdateElapsedMs: Long = 0L
)

class MediaControllerBridge(private val context: Context) {

    private val sessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent =
        ComponentName(context, StandByNotificationListenerService::class.java)

    private val _state = MutableStateFlow(NowPlayingState())
    val state: StateFlow<NowPlayingState> = _state.asStateFlow()

    private var activeController: MediaController? = null
    private var started = false

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishFromController()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishFromController()
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    fun isNotificationAccessGranted(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.contains(context.packageName)
    }

    fun start() {
        if (started) return
        val granted = isNotificationAccessGranted()
        if (!granted) {
            _state.value = NowPlayingState(hasPermission = false)
            return
        }
        runCatching {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent)
            val controllers = sessionManager.getActiveSessions(listenerComponent)
            bindBestController(controllers)
            started = true
        }.onFailure {
            _state.value = NowPlayingState(hasPermission = false)
        }
    }

    fun stop() {
        if (!started) return
        runCatching {
            activeController?.unregisterCallback(controllerCallback)
            sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
        }
        activeController = null
        started = false
    }

    fun playPause() {
        val ctrl = activeController ?: return
        val playing = ctrl.playbackState?.state == PlaybackState.STATE_PLAYING
        if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play()
    }

    fun next() {
        activeController?.transportControls?.skipToNext()
    }

    fun previous() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun seekTo(posMs: Long) {
        activeController?.transportControls?.seekTo(posMs.coerceAtLeast(0L))
    }

    private fun bindBestController(controllers: List<MediaController>) {
        activeController?.unregisterCallback(controllerCallback)
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()

        activeController = chosen
        chosen?.registerCallback(controllerCallback)
        publishFromController()
    }

    private fun publishFromController() {
        val ctrl = activeController
        if (ctrl == null) {
            _state.value = NowPlayingState(hasPermission = true, hasActiveSession = false)
            return
        }
        val meta = ctrl.metadata
        val pb = ctrl.playbackState
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        _state.value = NowPlayingState(
            hasPermission = true,
            hasActiveSession = true,
            packageName = ctrl.packageName,
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Unknown Track",
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            albumArt = art,
            isPlaying = pb?.state == PlaybackState.STATE_PLAYING,
            positionMs = pb?.position ?: 0L,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            playbackSpeed = pb?.playbackSpeed ?: 1f,
            lastPositionUpdateElapsedMs = pb?.lastPositionUpdateTime ?: 0L
        )
    }
}
