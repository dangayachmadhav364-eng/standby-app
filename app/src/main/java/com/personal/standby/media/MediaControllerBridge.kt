package com.personal.standby.media

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import com.personal.standby.security.MediaUriKind
import com.personal.standby.security.SafeNetworkGuard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

/**
 * Pure JVM ranking descriptor used by [MediaControllerBridge.pickBestSessionIndex].
 */
data class SessionCandidate(
    val isPlayingOrBuffering: Boolean,
    val hasTitle: Boolean,
    val hasActions: Boolean
)

class MediaControllerBridge(private val context: Context) {

    companion object {
        /**
         * Ranks active media sessions so an actively playing track always wins,
         * and a paused track with real metadata beats a dead/empty session with stale actions.
         */
        fun pickBestSessionIndex(candidates: List<SessionCandidate>): Int {
            if (candidates.isEmpty()) return -1
            return candidates.indices.maxByOrNull { idx ->
                val c = candidates[idx]
                when {
                    c.isPlayingOrBuffering && c.hasTitle -> 50
                    c.isPlayingOrBuffering -> 40
                    c.hasTitle && c.hasActions -> 30
                    c.hasTitle -> 20
                    c.hasActions -> 10
                    else -> 0
                }
            } ?: -1
        }
    }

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
    private var lastFallbackSnapshot: MediaNotificationSnapshot? = null
    private var started = false
    private var sessionListenerRegistered = false
    private var pendingFallbackRunnable: Runnable? = null

    @Volatile private var lastLoadedUri: String? = null
    @Volatile private var lastLoadedUriBitmap: Bitmap? = null

    private fun cancelPendingFallback() {
        pendingFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingFallbackRunnable = null
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            cancelPendingFallback()
            publishFromController()
        }
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            cancelPendingFallback()
            publishFromController()
        }
        override fun onSessionDestroyed() {
            cancelPendingFallback()
            mainHandler.post { refreshSessions() }
        }
    }

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(mergeWithNotificationTokens(controllers.orEmpty()))
        }

    fun isNotificationAccessGranted(): Boolean {
        val enabled = Settings.Secure.getString(
            appContext.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return MediaNotificationBridge.matchesListenerComponent(
            enabledSetting = enabled,
            fullComponent = listenerComponent.flattenToString(),
            shortComponent = listenerComponent.flattenToShortString()
        )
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
        if (!MediaNotificationBridge.isListenerConnected) {
            requestListenerRebindIfPermitted()
        }
        if (started && sessionListenerRegistered) {
            refreshSessions()
            return
        }
        started = true
        try {
            if (!sessionListenerRegistered) {
                sessionManager.addOnActiveSessionsChangedListener(
                    sessionsListener,
                    listenerComponent,
                    mainHandler
                )
                sessionListenerRegistered = true
            }
        } catch (_: Exception) {
            // Permission is enabled in Settings but binder may still be rebinding on OEM ROMs (e.g. OxygenOS)
            sessionListenerRegistered = false
            requestListenerRebindIfPermitted()
        }
        refreshSessions()
    }

    fun refreshSessions() {
        if (!isNotificationAccessGranted()) {
            _state.value = NowPlayingState(hasPermission = false)
            return
        }
        if (!MediaNotificationBridge.isListenerConnected) {
            requestListenerRebindIfPermitted()
        }
        val systemControllers = try {
            if (!sessionListenerRegistered) {
                sessionManager.addOnActiveSessionsChangedListener(
                    sessionsListener,
                    listenerComponent,
                    mainHandler
                )
                sessionListenerRegistered = true
            }
            sessionManager.getActiveSessions(listenerComponent)
        } catch (_: Exception) {
            requestListenerRebindIfPermitted()
            emptyList()
        }
        bindBestController(mergeWithNotificationTokens(systemControllers))
    }

    fun stop() {
        cancelPendingFallback()
        MediaNotificationBridge.setMediaUpdateCallback(null)
        if (!started) return
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {}
        if (sessionListenerRegistered) {
            try {
                sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
            } catch (_: Exception) {}
            sessionListenerRegistered = false
        }
        activeController = null
        lastFallbackSnapshot = null
        started = false
    }

    fun playPause() {
        cancelPendingFallback()
        if (activeController == null) refreshSessions()
        val ctrl = activeController
        val fallback = MediaNotificationBridge.getFallbackSnapshot(ctrl?.packageName)
            ?: lastFallbackSnapshot
        if (ctrl == null) {
            val wantPlay = fallback?.isPlayingHint == false
            val keyCode = if (fallback?.isPlayingHint == null) {
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            } else if (wantPlay) {
                KeyEvent.KEYCODE_MEDIA_PLAY
            } else {
                KeyEvent.KEYCODE_MEDIA_PAUSE
            }
            if (!sendPendingIntent(fallback?.playPauseIntent)) {
                dispatchSystemMediaKey(keyCode)
            }
            mainHandler.postDelayed({ refreshSessions() }, 300L)
            return
        }

        val pb = ctrl.playbackState
        val wasPlaying = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING
        val explicitKey = if (wasPlaying) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY

        val sentPrimary = try {
            if (wasPlaying) {
                ctrl.transportControls.pause()
            } else {
                ctrl.transportControls.play()
            }
            true
        } catch (_: Exception) {
            false
        }

        if (!sentPrimary) {
            escalatePlayPause(ctrl, wasPlaying, explicitKey)
            return
        }

        // Verify the player actually flipped state; if transportControls was silently dropped
        // (common on OxygenOS / Bluetooth proxy / custom sessions), escalate with explicit key
        // or notification PendingIntent without double-toggling.
        val expectedToken = ctrl.sessionToken
        val check = Runnable {
            pendingFallbackRunnable = null
            val current = activeController ?: return@Runnable
            if (current.sessionToken != expectedToken) return@Runnable
            val nowState = current.playbackState?.state
            val isNowPlaying = nowState == PlaybackState.STATE_PLAYING ||
                nowState == PlaybackState.STATE_BUFFERING
            if (isNowPlaying == wasPlaying) {
                escalatePlayPause(current, wasPlaying, explicitKey)
            }
        }
        pendingFallbackRunnable = check
        mainHandler.postDelayed(check, 450L)
    }

    private fun escalatePlayPause(ctrl: MediaController, wasPlaying: Boolean, explicitKey: Int) {
        if (!dispatchControllerKey(ctrl, explicitKey)) {
            val fallback = MediaNotificationBridge.getFallbackSnapshot(ctrl.packageName)
                ?: lastFallbackSnapshot
            val pi = fallback?.playPauseIntent
            // Only send the toggle PendingIntent when we know playback hasn't already flipped
            val currentPlaying = ctrl.playbackState?.state.let {
                it == PlaybackState.STATE_PLAYING || it == PlaybackState.STATE_BUFFERING
            }
            if (currentPlaying == wasPlaying && sendPendingIntent(pi)) {
                mainHandler.postDelayed({ refreshSessions() }, 300L)
                return
            }
            dispatchSystemMediaKey(explicitKey)
        }
        mainHandler.postDelayed({ refreshSessions() }, 300L)
    }

    fun pause() {
        cancelPendingFallback()
        val ctrl = activeController
        if (ctrl == null) {
            if (_state.value.isPlaying) {
                val fallback = MediaNotificationBridge.getFallbackSnapshot(null) ?: lastFallbackSnapshot
                if (!sendPendingIntent(fallback?.playPauseIntent)) {
                    dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
                }
            }
            return
        }
        val sentPrimary = try {
            ctrl.transportControls.pause()
            true
        } catch (_: Exception) {
            false
        }
        if (!sentPrimary) {
            escalatePlayPause(ctrl, wasPlaying = true, explicitKey = KeyEvent.KEYCODE_MEDIA_PAUSE)
            return
        }
        val expectedToken = ctrl.sessionToken
        val check = Runnable {
            pendingFallbackRunnable = null
            val current = activeController ?: return@Runnable
            if (current.sessionToken != expectedToken) return@Runnable
            val st = current.playbackState?.state
            if (st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_BUFFERING) {
                escalatePlayPause(current, wasPlaying = true, explicitKey = KeyEvent.KEYCODE_MEDIA_PAUSE)
            }
        }
        pendingFallbackRunnable = check
        mainHandler.postDelayed(check, 450L)
    }

    fun next() {
        cancelPendingFallback()
        if (activeController == null) refreshSessions()
        val ctrl = activeController
        if (ctrl == null) {
            val fallback = MediaNotificationBridge.getFallbackSnapshot(null) ?: lastFallbackSnapshot
            if (!sendPendingIntent(fallback?.nextIntent)) {
                dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            }
            mainHandler.postDelayed({ refreshSessions() }, 350L)
            return
        }
        val beforeTitle = ctrl.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: ctrl.metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val beforePos = ctrl.playbackState?.position ?: -1L
        val sentPrimary = try {
            ctrl.transportControls.skipToNext()
            true
        } catch (_: Exception) {
            false
        }
        if (!sentPrimary) {
            escalateSkip(ctrl, isNext = true)
            return
        }
        val expectedToken = ctrl.sessionToken
        val check = Runnable {
            pendingFallbackRunnable = null
            val current = activeController ?: return@Runnable
            if (current.sessionToken != expectedToken) return@Runnable
            val afterTitle = current.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: current.metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            val afterPos = current.playbackState?.position ?: -1L
            val trackChanged = afterTitle != beforeTitle || (beforePos > 3_000L && afterPos in 0L..2_500L)
            if (!trackChanged) {
                escalateSkip(current, isNext = true)
            }
        }
        pendingFallbackRunnable = check
        mainHandler.postDelayed(check, 600L)
    }

    fun previous() {
        cancelPendingFallback()
        if (activeController == null) refreshSessions()
        val ctrl = activeController
        if (ctrl == null) {
            val fallback = MediaNotificationBridge.getFallbackSnapshot(null) ?: lastFallbackSnapshot
            if (!sendPendingIntent(fallback?.prevIntent)) {
                dispatchSystemMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            mainHandler.postDelayed({ refreshSessions() }, 350L)
            return
        }
        val beforeTitle = ctrl.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: ctrl.metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val beforePos = ctrl.playbackState?.position ?: -1L
        val sentPrimary = try {
            ctrl.transportControls.skipToPrevious()
            true
        } catch (_: Exception) {
            false
        }
        if (!sentPrimary) {
            escalateSkip(ctrl, isNext = false)
            return
        }
        val expectedToken = ctrl.sessionToken
        val check = Runnable {
            pendingFallbackRunnable = null
            val current = activeController ?: return@Runnable
            if (current.sessionToken != expectedToken) return@Runnable
            val afterTitle = current.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: current.metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            val afterPos = current.playbackState?.position ?: -1L
            val changed = afterTitle != beforeTitle || (beforePos > 3_000L && afterPos in 0L..2_500L)
            if (!changed) {
                escalateSkip(current, isNext = false)
            }
        }
        pendingFallbackRunnable = check
        mainHandler.postDelayed(check, 600L)
    }

    private fun escalateSkip(ctrl: MediaController, isNext: Boolean) {
        val keyCode = if (isNext) KeyEvent.KEYCODE_MEDIA_NEXT else KeyEvent.KEYCODE_MEDIA_PREVIOUS
        if (!dispatchControllerKey(ctrl, keyCode)) {
            val fallback = MediaNotificationBridge.getFallbackSnapshot(ctrl.packageName)
                ?: lastFallbackSnapshot
            val pi = if (isNext) fallback?.nextIntent else fallback?.prevIntent
            if (!sendPendingIntent(pi)) {
                dispatchSystemMediaKey(keyCode)
            }
        }
        mainHandler.postDelayed({ refreshSessions() }, 350L)
    }

    fun seekTo(posMs: Long) {
        val ctrl = activeController ?: return
        try {
            ctrl.transportControls.seekTo(posMs.coerceAtLeast(0L))
        } catch (_: Exception) {}
    }

    private fun sendPendingIntent(pi: PendingIntent?): Boolean {
        if (pi == null) return false
        return try {
            pi.send()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun dispatchControllerKey(ctrl: MediaController, keyCode: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        val down = KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0)
        val up = KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0)
        val okDown = try { ctrl.dispatchMediaButtonEvent(down) } catch (_: Exception) { false }
        val okUp = try { ctrl.dispatchMediaButtonEvent(up) } catch (_: Exception) { false }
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

    private fun mergeWithNotificationTokens(systemControllers: List<MediaController>): List<MediaController> {
        val seen = HashSet<MediaSession.Token>()
        val merged = ArrayList<MediaController>(systemControllers.size + 2)
        for (ctrl in systemControllers) {
            if (seen.add(ctrl.sessionToken)) {
                merged.add(ctrl)
            }
        }
        val notifTokens = MediaNotificationBridge.getMediaSessionTokens()
        for (token in notifTokens) {
            if (seen.add(token)) {
                try {
                    merged.add(MediaController(appContext, token))
                } catch (_: Exception) {
                    // Token may have just been destroyed
                }
            }
        }
        return merged
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val candidates = controllers.map { ctrl ->
            val pb = ctrl.playbackState
            val state = pb?.state
            val isPlayingOrBuffering =
                state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
            val meta = ctrl.metadata
            val hasTitle = !meta?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
                !meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNullOrBlank()
            val hasActions = (pb?.actions ?: 0L) != 0L
            SessionCandidate(isPlayingOrBuffering, hasTitle, hasActions)
        }
        val idx = pickBestSessionIndex(candidates)
        val chosen = if (idx >= 0) controllers[idx] else null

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
            // Fallback directly to active media notification snapshot (title/artist/art + PendingIntents)
            val fallback = MediaNotificationBridge.getFallbackSnapshot(null)
            lastFallbackSnapshot = fallback
            if (fallback != null) {
                _state.value = NowPlayingState(
                    hasPermission = true,
                    hasActiveSession = true,
                    packageName = fallback.packageName,
                    title = fallback.title,
                    artist = fallback.artist,
                    albumArt = fallback.largeIcon,
                    isPlaying = fallback.isPlayingHint ?: false,
                    positionMs = 0L,
                    durationMs = 0L,
                    playbackSpeed = 1f,
                    lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
                )
            } else {
                lastLoadedUri = null
                lastLoadedUriBitmap = null
                _state.value = NowPlayingState(hasPermission = true, hasActiveSession = false)
            }
            return
        }

        val meta = ctrl.metadata
        val pb = ctrl.playbackState
        val fallback = MediaNotificationBridge.getFallbackSnapshot(ctrl.packageName)
        lastFallbackSnapshot = fallback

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
            fallback?.largeIcon ?: MediaNotificationBridge.getLargeIcon(ctrl.packageName)
        } else {
            null
        }

        val immediateArt = directArt
            ?: (if (artUriStr != null && artUriStr == lastLoadedUri) lastLoadedUriBitmap else null)
            ?: notifArt

        val isPlayingNow = pb?.state == PlaybackState.STATE_PLAYING ||
            pb?.state == PlaybackState.STATE_BUFFERING

        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)?.takeIf { it.isNotBlank() }
            ?: fallback?.title
            ?: "Unknown Track"

        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.takeIf { it.isNotBlank() }
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
            ?: fallback?.artist
            ?: ""

        val next = NowPlayingState(
            hasPermission = true,
            hasActiveSession = true,
            packageName = ctrl.packageName,
            title = title,
            artist = artist,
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
