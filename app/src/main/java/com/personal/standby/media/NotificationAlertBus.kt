package com.personal.standby.media

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Ephemeral in-memory representation of a high-priority notification for
 * iPhone StandBy-style glanceable takeover. Never persisted, logged, or sent over the network.
 */
data class GlanceableNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val icon: Bitmap?,
    val postedAtMillis: Long
)

object NotificationAlertBus {

    private val _active = MutableStateFlow<GlanceableNotification?>(null)
    val active: StateFlow<GlanceableNotification?> = _active.asStateFlow()

    fun post(alert: GlanceableNotification) {
        _active.value = alert
    }

    fun dismiss(key: String? = null) {
        if (key == null || _active.value?.key == key) {
            _active.value = null
        }
    }

    fun clear() {
        _active.value = null
    }

    /**
     * Pure JVM filter preventing media, ongoing, low-priority, summary, or self notifications
     * from interrupting the bedside display.
     */
    fun shouldShowBanner(
        packageName: String,
        ownPackageName: String,
        isOngoing: Boolean,
        isGroupSummary: Boolean,
        isMediaNotification: Boolean,
        importanceOrPriority: Int,
        hasDisplayText: Boolean,
        minImportanceThreshold: Int = 0
    ): Boolean {
        if (packageName.isBlank() || packageName == ownPackageName) return false
        if (isOngoing || isGroupSummary || isMediaNotification) return false
        if (!hasDisplayText) return false
        return importanceOrPriority >= minImportanceThreshold
    }
}
