package com.personal.standby.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable

/**
 * Shared bridge connecting StandByNotificationListenerService with active MediaControllerBridge instances
 * for Tier-3 Notification LargeIcon album art fallback and live media-notification updates.
 */
object MediaNotificationBridge {
    @Volatile
    private var largeIconProvider: ((String) -> Bitmap?)? = null

    @Volatile
    private var mediaUpdateCallback: (() -> Unit)? = null

    fun setLargeIconProvider(provider: ((String) -> Bitmap?)?) {
        largeIconProvider = provider
    }

    fun setMediaUpdateCallback(callback: (() -> Unit)?) {
        mediaUpdateCallback = callback
    }

    fun getLargeIcon(packageName: String): Bitmap? =
        runCatching { largeIconProvider?.invoke(packageName) }.getOrNull()

    fun notifyMediaNotificationUpdated() {
        try { mediaUpdateCallback?.invoke() } catch (_: Exception) {}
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
}
