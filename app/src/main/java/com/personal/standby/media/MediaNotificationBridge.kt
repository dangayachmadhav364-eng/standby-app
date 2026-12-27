package com.personal.standby.media

import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.media.session.MediaSession

/**
 * Fallback media snapshot extracted directly from an active media notification
 * when MediaSessionManager.getActiveSessions(...) is empty or blocked by OEM ROMs.
 */
data class MediaNotificationSnapshot(
    val packageName: String,
    val title: String,
    val artist: String,
    val largeIcon: Bitmap?,
    val prevIntent: PendingIntent? = null,
    val playPauseIntent: PendingIntent? = null,
    val nextIntent: PendingIntent? = null,
    val isPlayingHint: Boolean? = null
)

/**
 * Shared bridge connecting StandByNotificationListenerService with active MediaControllerBridge
 * instances for:
 * 1. Direct MediaSession.Token recovery from Notification.EXTRA_MEDIA_SESSION
 * 2. Fallback title/artist/artwork + PendingIntent transport actions from media notifications
 * 3. Tier-3 Notification LargeIcon album art fallback & live listener connection notifications
 */
object MediaNotificationBridge {
    @Volatile
    var isListenerConnected: Boolean = false
        private set

    @Volatile
    private var largeIconProvider: ((String) -> Bitmap?)? = null

    @Volatile
    private var mediaTokensProvider: (() -> List<MediaSession.Token>)? = null

    @Volatile
    private var fallbackSnapshotProvider: ((String?) -> MediaNotificationSnapshot?)? = null

    @Volatile
    private var mediaUpdateCallback: (() -> Unit)? = null

    fun setListenerConnected(connected: Boolean) {
        isListenerConnected = connected
    }

    fun setLargeIconProvider(provider: ((String) -> Bitmap?)?) {
        largeIconProvider = provider
    }

    fun setMediaTokensProvider(provider: (() -> List<MediaSession.Token>)?) {
        mediaTokensProvider = provider
    }

    fun setFallbackSnapshotProvider(provider: ((String?) -> MediaNotificationSnapshot?)?) {
        fallbackSnapshotProvider = provider
    }

    fun setMediaUpdateCallback(callback: (() -> Unit)?) {
        mediaUpdateCallback = callback
    }

    fun getLargeIcon(packageName: String): Bitmap? = try {
        largeIconProvider?.invoke(packageName)
    } catch (_: Exception) {
        null
    }

    fun getMediaSessionTokens(): List<MediaSession.Token> = try {
        mediaTokensProvider?.invoke().orEmpty()
    } catch (_: Exception) {
        emptyList()
    }

    fun getFallbackSnapshot(preferredPackage: String? = null): MediaNotificationSnapshot? = try {
        fallbackSnapshotProvider?.invoke(preferredPackage)
    } catch (_: Exception) {
        null
    }

    fun notifyMediaNotificationUpdated() {
        try {
            mediaUpdateCallback?.invoke()
        } catch (_: Exception) {
            // Ignore transient callback errors
        }
    }

    fun drawableToBitmap(drawable: Drawable): Bitmap {
        val w = drawable.intrinsicWidth.coerceIn(64, 320)
        val h = drawable.intrinsicHeight.coerceIn(64, 320)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp
    }

    /**
     * Strictly matches colon-separated entries in Settings.Secure "enabled_notification_listeners"
     * against both full and short flattened component names (avoiding prefix false positives).
     */
    fun matchesListenerComponent(
        enabledSetting: String?,
        fullComponent: String,
        shortComponent: String
    ): Boolean {
        if (enabledSetting.isNullOrBlank()) return false
        return enabledSetting.split(':').any { raw ->
            val entry = raw.trim()
            entry == fullComponent || entry == shortComponent
        }
    }
}
