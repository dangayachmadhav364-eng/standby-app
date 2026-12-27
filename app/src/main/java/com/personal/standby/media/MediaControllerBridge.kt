package com.personal.standby.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.personal.standby.security.MediaUriKind
import com.personal.standby.security.SafeNetworkGuard
import java.util.concurrent.Executors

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

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val artExecutor = Executors.newSingleThreadExecutor()
    private val sessionManager =
        appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val listenerComponent =
        ComponentName(appContext, StandByNotificationListenerService::class.java)

    private val _state = MutableStateFlow(NowPlayingState())
    val state: StateFlow<NowPlayingState> = _state.asStateFlow()

    private var activeController: MediaController? = null
    private var started = false

    @Volatile private var lastLoadedUri: String? = null
    @Volatile private var lastLoadedUriBitmap: Bitmap? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publishFromController()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publishFromController()
        override fun onSessionDestroyed() {
            mainHandler.post { refreshSessions() }
        }
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    fun isNotificationAccessGranted(): Boolean {
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return enabled.contains(listenerComponent.flattenToString()) ||
            enabled.contains(appContext.packageName)
    }

    fun requestListenerRebindIfPermitted() {
        if (!isNotificationAccessGranted()) return
        try {
            NotificationListenerService.requestRebind(listenerComponent)
        } catch (_: Exception) {}
    }

    fun start() {
        val granted = isNotificationAccessGranted()
        if (!granted) {
            _state.value = NowPlayingState(hasPermission = false)
            return
        }
        MediaNotificationBridge.setMediaUpdateCallback {
            mainHandler.post { refreshSessions() }
        }
        if (started) {
            refreshSessions()
            return
        }
        try {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, listenerComponent, mainHandler)
            val controllers = sessionManager.getActiveSessions(listenerComponent)
            bindBestController(controllers)
            started = true
        } catch (_: Exception) {
            _state.value = NowPlayingState(hasPermission = false)
        }
    }

    fun refreshSessions() {
        if (!isNotificationAccessGranted()) {
            _state.value = NowPlayingState(hasPermission = false)
            return
        }
        try {
            val controllers = sessionManager.getActiveSessions(listenerComponent)
            bindBestController(controllers)
        } catch (_: Exception) {}
    }

    fun stop() {
        MediaNotificationBridge.setMediaUpdateCallback(null)
        if (!started) return
        try {
            activeController?.unregisterCallback(controllerCallback)
            sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {}
        activeController = null
        started = false
    }

    fun playPause() {
        if (activeController == null) refreshSessions()
        val ctrl = activeController
        if (ctrl == null) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            return
        }
        val pb = ctrl.playbackState
        val playing = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING
        val actions = pb?.actions ?: 0L

        val handled = when {
            playing && (actions and PlaybackState.ACTION_PAUSE) != 0L -> {
                ctrl.transportControls.pause()
                true
            }
            !playing && (actions and PlaybackState.ACTION_PLAY) != 0L -> {
                ctrl.transportControls.play()
                true
            }
            (actions and PlaybackState.ACTION_PLAY_PAUSE) != 0L -> {
                dispatchControllerKey(ctrl, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            else -> {
                // Single fallback dispatch only (prevents double-toggle)
                if (!dispatchControllerKey(ctrl, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) {
                    if (playing) ctrl.transportControls.pause() else ctrl.transportControls.play()
                }
                true
            }
        }
        if (!handled) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun pause() {
        val ctrl = activeController ?: return
        try { ctrl.transportControls.pause() } catch (_: Exception) {}
    }

    fun next() {
        if (activeController == null) refreshSessions()
        val ctrl = activeController
        if (ctrl == null) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            return
        }
        val actions = ctrl.playbackState?.actions ?: 0L
        if ((actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L || actions == 0L) {
            ctrl.transportControls.skipToNext()
        } else if (!dispatchControllerKey(ctrl, KeyEvent.KEYCODE_MEDIA_NEXT)) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun previous() {
        if (activeController == null) refreshSessions()
        val ctrl = activeController
        if (ctrl == null) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            return
        }
        val actions = ctrl.playbackState?.actions ?: 0L
        if ((actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L || actions == 0L) {
            ctrl.transportControls.skipToPrevious()
        } else if (!dispatchControllerKey(ctrl, KeyEvent.KEYCODE_MEDIA_PREVIOUS)) {
            dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    fun seekTo(posMs: Long) {
        activeController?.transportControls?.seekTo(posMs.coerceAtLeast(0L))
    }

    private fun dispatchControllerKey(ctrl: MediaController, keyCode: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
        val okDown = runCatching { ctrl.dispatchMediaButtonEvent(down) }.getOrDefault(false)
        val okUp = runCatching { ctrl.dispatchMediaButtonEvent(up) }.getOrDefault(false)
        return okDown || okUp
    }

    private fun dispatchSystemMediaKey(keyCode: Int) {
        try {
            val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Exception) {}
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val chosen = controllers.firstOrNull {
            val s = it.playbackState?.state
            s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
        } ?: controllers.firstOrNull {
            (it.playbackState?.actions ?: 0L) != 0L
        } ?: controllers.firstOrNull()

        if (activeController?.sessionToken != chosen?.sessionToken) {
            try { activeController?.unregisterCallback(controllerCallback) } catch (_: Exception) {}
            activeController = chosen
            try { chosen?.registerCallback(controllerCallback, mainHandler) } catch (_: Exception) {}
        }
        publishFromController()
    }

    private fun publishFromController() {
        val ctrl = activeController
        if (ctrl == null) {
            lastLoadedUri = null
            lastLoadedUriBitmap = null
            _state.value = NowPlayingState(hasPermission = true, hasActiveSession = false)
            return
        }
        val meta = ctrl.metadata
        val pb = ctrl.playbackState

        // Tier 1: Direct Bitmap in MediaMetadata
        val directArt = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        // Tier 2: Cached URI bitmap
        val artUriStr = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ART_URI)?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)?.takeIf { it.isNotBlank() }

        // Tier 3: Notification LargeIcon fallback (Spotify / Apple Music / YouTube Music)
        val notifArt = if (directArt == null) {
            MediaNotificationBridge.getLargeIcon(ctrl.packageName)
        } else {
            null
        }

        val immediateArt = directArt
            ?: (if (artUriStr != null && artUriStr == lastLoadedUri) lastLoadedUriBitmap else null)
            ?: notifArt

        val isPlayingNow = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING

        val next = NowPlayingState(
            hasPermission = true,
            hasActiveSession = true,
            packageName = ctrl.packageName,
            title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
                ?: "Unknown Track",
            artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
                ?: "",
            albumArt = immediateArt,
            isPlaying = isPlayingNow,
            positionMs = pb?.position ?: 0L,
            durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L,
            playbackSpeed = pb?.playbackSpeed ?: 1f,
            lastPositionUpdateElapsedMs = pb?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime()
        )
        _state.value = next

        // Async Tier 2 URI load when direct bitmap is absent and URI changed
        if (directArt == null && artUriStr != null && artUriStr != lastLoadedUri) {
            val expectedToken = ctrl.sessionToken
            artExecutor.execute {
                val decoded = loadBitmapFromUri(artUriStr)
                if (decoded != null && activeController?.sessionToken == expectedToken) {
                    lastLoadedUri = artUriStr
                    lastLoadedUriBitmap = decoded
                    _state.value = _state.value.copy(albumArt = decoded)
                }
            }
        }
    }

    private fun loadBitmapFromUri(uriString: String): Bitmap? {
        return try {
            when (SafeNetworkGuard.classifyMediaUri(uriString)) {
                MediaUriKind.REMOTE_HTTPS -> {
                    val bytes = SafeNetworkGuard.fetchSafeHttpsBytes(
                        urlString = uriString,
                        maxBytes = SafeNetworkGuard.MAX_ALBUM_ART_BYTES,
                        connectTimeoutMs = 5000,
                        readTimeoutMs = 5000,
                        maxRedirects = 2
                    ) ?: return null
                    SafeNetworkGuard.decodeBoundedBitmap(bytes, maxDim = 320)
                }
                MediaUriKind.LOCAL_CONTENT -> {
                    val uri = Uri.parse(uriString)
                    val src = ImageDecoder.createSource(appContext.contentResolver, uri)
                    ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                        val maxDim = 320
                        val w = info.size.width
                        val h = info.size.height
                        if (w > maxDim || h > maxDim) {
                            val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
                            decoder.setTargetSize(
                                (w * ratio).toInt().coerceAtLeast(1),
                                (h * ratio).toInt().coerceAtLeast(1)
                            )
                        }
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                }
                MediaUriKind.UNSAFE -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}
