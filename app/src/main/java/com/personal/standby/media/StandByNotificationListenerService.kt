package com.personal.standby.media

import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.session.MediaSession
import android.os.BatteryManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import com.personal.standby.charging.ChargingPromptNotifier
import com.personal.standby.charging.LockScreenLaunchPolicy
import com.personal.standby.charging.PlugInAction
import com.personal.standby.charging.UnplugReconnectStore
import com.personal.standby.overlay.LumeLaunchRouter
import com.personal.standby.prefs.StandByPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Bound by Android once Notification Access is granted.
 * Powers:
 * 1. Instant charger plug-in auto-launch (when locked) & prompt notifications
 * 2. Direct MediaSession.Token & notification action extraction (prevents silent OEM failures)
 * 3. Tier-3 Notification LargeIcon album art fallback & live media notification updates
 * 4. MediaSessionManager.getActiveSessions(...) access for MediaControllerBridge
 */
class StandByNotificationListenerService : NotificationListenerService() {

    companion object {
        /**
         * Pure JVM helper to resolve valid MediaStyle compact action indices
         * (usually [prev, play/pause, next]) when notification action labels don't match.
         */
        fun resolveCompactActionIndices(compactIndices: IntArray?, actionCount: Int): List<Int> {
            if (actionCount <= 0) return emptyList()
            val valid = compactIndices
                ?.filter { it in 0 until actionCount }
                ?.distinct()
                .orEmpty()
            if (valid.isNotEmpty()) return valid
            return when {
                actionCount >= 3 -> listOf(0, 1, 2)
                actionCount == 1 -> listOf(0)
                else -> emptyList()
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiverRegistered = false

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    serviceScope.launch {
                        val settings = try {
                            StandByPreferences(applicationContext).settingsFlow.first()
                        } catch (_: Exception) {
                            return@launch
                        }

                        val batteryIntent = applicationContext.registerReceiver(
                            null,
                            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
                        )
                        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
                        val isWireless = (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0
                        val isWired = (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 ||
                            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 ||
                            (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0

                        val allowed = when {
                            isWireless -> settings.allowWireless
                            isWired -> settings.allowWired
                            else -> settings.allowWired || settings.allowWireless
                        }

                        val withinReconnect = if (allowed) {
                            UnplugReconnectStore.consumeAutoResumeIfWithinWindow(applicationContext)
                        } else {
                            false
                        }
                        val locked = LumeLaunchRouter.isDeviceLocked(applicationContext)

                        when (
                            LockScreenLaunchPolicy.resolvePlugInAction(
                                allowedByChargerType = allowed,
                                withinReconnectWindow = withinReconnect,
                                isDeviceLocked = locked,
                                autoLaunchWhenLocked = settings.autoLaunchWhenLocked,
                                chargingPromptEnabled = settings.chargingPromptEnabled
                            )
                        ) {
                            PlugInAction.AUTO_RESUME_20S -> {
                                ChargingPromptNotifier.cancel(applicationContext)
                                LumeLaunchRouter.launchForAutoResume(
                                    context = applicationContext,
                                    overlayEnabled = settings.overlayLaunchEnabled
                                )
                            }
                            PlugInAction.AUTO_LAUNCH_LOCKED -> {
                                ChargingPromptNotifier.cancel(applicationContext)
                                LumeLaunchRouter.launchOverLockScreen(applicationContext)
                            }
                            PlugInAction.SHOW_LOCK_SCREEN_PROMPT -> {
                                ChargingPromptNotifier.show(
                                    context = applicationContext,
                                    preferOverlay = false,
                                    triggerFullScreen = false
                                )
                            }
                            PlugInAction.SHOW_UNLOCKED_PROMPT -> {
                                ChargingPromptNotifier.show(
                                    context = applicationContext,
                                    preferOverlay = settings.overlayLaunchEnabled,
                                    triggerFullScreen = false
                                )
                            }
                            PlugInAction.IGNORE -> Unit
                        }
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    ChargingPromptNotifier.cancel(applicationContext)
                }
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        MediaNotificationBridge.setListenerConnected(true)
        MediaNotificationBridge.setLargeIconProvider { pkg -> findMediaLargeIcon(pkg) }
        MediaNotificationBridge.setMediaTokensProvider { extractMediaSessionTokens() }
        MediaNotificationBridge.setFallbackSnapshotProvider { pkg -> extractFallbackSnapshot(pkg) }
        registerPowerReceiver()
        // Immediately notify any waiting MediaControllerBridge that binder access is live
        MediaNotificationBridge.notifyMediaNotificationUpdated()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (isMediaNotification(sbn)) {
            MediaNotificationBridge.notifyMediaNotificationUpdated()
            return
        }
        publishGlanceableNotification(sbn)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (isMediaNotification(sbn)) {
            MediaNotificationBridge.notifyMediaNotificationUpdated()
        } else {
            NotificationAlertBus.dismiss(sbn.key)
        }
    }

    private fun publishGlanceableNotification(sbn: StatusBarNotification) {
        try {
            val notif = sbn.notification ?: return
            val extras = notif.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val isGroupSummary = (notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            val ranking = Ranking()
            val hasRanking = try {
                currentRanking?.getRanking(sbn.key, ranking) == true
            } catch (_: Exception) {
                false
            }
            val importance = if (hasRanking) ranking.importance else android.app.NotificationManager.IMPORTANCE_DEFAULT
            val shouldShow = NotificationAlertBus.shouldShowBanner(
                packageName = sbn.packageName.orEmpty(),
                ownPackageName = packageName,
                isOngoing = sbn.isOngoing,
                isGroupSummary = isGroupSummary,
                isMediaNotification = false,
                importanceOrPriority = importance,
                hasDisplayText = title.isNotEmpty() || text.isNotEmpty(),
                minImportanceThreshold = android.app.NotificationManager.IMPORTANCE_DEFAULT
            )
            if (!shouldShow) return

            val appName = try {
                val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
                packageManager.getApplicationLabel(appInfo).toString().ifBlank { sbn.packageName }
            } catch (_: Exception) {
                sbn.packageName
            }
            val iconBmp = try {
                notif.getLargeIcon()?.loadDrawable(applicationContext)?.let {
                    MediaNotificationBridge.drawableToBitmap(it)
                } ?: packageManager.getApplicationIcon(sbn.packageName).let {
                    MediaNotificationBridge.drawableToBitmap(it)
                }
            } catch (_: Exception) {
                null
            }
            NotificationAlertBus.post(
                GlanceableNotification(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appName = appName,
                    title = title,
                    text = text,
                    icon = iconBmp,
                    postedAtMillis = System.currentTimeMillis()
                )
            )
        } catch (_: Exception) {
            // Ignore malformed notifications
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        cleanup()
    }

    override fun onDestroy() {
        cleanup()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isMediaNotification(sbn: StatusBarNotification?): Boolean {
        val notif = sbn?.notification ?: return false
        return notif.extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            notif.category == Notification.CATEGORY_TRANSPORT
    }

    private fun extractMediaSessionTokens(): List<MediaSession.Token> {
        return try {
            val notifs = activeNotifications ?: return emptyList()
            val seen = HashSet<MediaSession.Token>()
            val result = ArrayList<MediaSession.Token>()
            for (sbn in notifs) {
                val token = sbn.notification.extras.getParcelable(
                    Notification.EXTRA_MEDIA_SESSION,
                    MediaSession.Token::class.java
                ) ?: continue
                if (seen.add(token)) {
                    result.add(token)
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extractFallbackSnapshot(preferredPackage: String?): MediaNotificationSnapshot? {
        return try {
            val notifs = activeNotifications ?: return null
            val mediaSbn = if (!preferredPackage.isNullOrBlank()) {
                notifs.firstOrNull { it.packageName == preferredPackage && isMediaNotification(it) }
            } else {
                null
            } ?: notifs.firstOrNull {
                it.notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
            } ?: notifs.firstOrNull {
                it.notification.category == Notification.CATEGORY_TRANSPORT
            } ?: return null

            val notif = mediaSbn.notification
            val extras = notif.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return null
            val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()
                ?: ""

            val largeIcon = try {
                notif.getLargeIcon()?.loadDrawable(applicationContext)?.let {
                    MediaNotificationBridge.drawableToBitmap(it)
                }
            } catch (_: Exception) {
                null
            }

            var prevIntent: PendingIntent? = null
            var playPauseIntent: PendingIntent? = null
            var nextIntent: PendingIntent? = null
            var isPlayingHint: Boolean? = null
            val actions = notif.actions.orEmpty()
            for (action in actions) {
                val label = action.title?.toString()?.lowercase(Locale.ROOT).orEmpty()
                val pi = action.actionIntent ?: continue
                when {
                    prevIntent == null && (label.contains("prev") || label.contains("back") || label.contains("rewind")) ->
                        prevIntent = pi
                    nextIntent == null && (label.contains("next") || label.contains("skip") || label.contains("forward")) ->
                        nextIntent = pi
                    playPauseIntent == null && (label.contains("pause")) -> {
                        playPauseIntent = pi
                        isPlayingHint = true
                    }
                    playPauseIntent == null && (label.contains("play") || label.contains("resume")) -> {
                        playPauseIntent = pi
                        isPlayingHint = false
                    }
                }
            }
            // Prefer MediaStyle's EXTRA_COMPACT_ACTIONS indices when icon-only/localized labels don't match
            if (prevIntent == null && playPauseIntent == null && nextIntent == null && actions.isNotEmpty()) {
                val compact = resolveCompactActionIndices(
                    extras.getIntArray(Notification.EXTRA_COMPACT_ACTIONS),
                    actions.size
                )
                if (compact.size >= 3) {
                    prevIntent = actions[compact[0]].actionIntent
                    playPauseIntent = actions[compact[1]].actionIntent
                    nextIntent = actions[compact[2]].actionIntent
                } else if (compact.size == 1) {
                    playPauseIntent = actions[compact[0]].actionIntent
                }
            }

            MediaNotificationSnapshot(
                packageName = mediaSbn.packageName,
                title = title,
                artist = artist,
                largeIcon = largeIcon,
                prevIntent = prevIntent,
                playPauseIntent = playPauseIntent,
                nextIntent = nextIntent,
                isPlayingHint = isPlayingHint
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun findMediaLargeIcon(packageName: String): Bitmap? {
        return try {
            val notifs = activeNotifications ?: return null
            val mediaSbn = notifs.firstOrNull {
                it.packageName == packageName &&
                    it.notification.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
            } ?: notifs.firstOrNull {
                it.packageName == packageName && it.notification.getLargeIcon() != null
            } ?: return null

            val icon = mediaSbn.notification.getLargeIcon() ?: return null
            val drawable = icon.loadDrawable(applicationContext) ?: return null
            MediaNotificationBridge.drawableToBitmap(drawable)
        } catch (_: Exception) {
            null
        }
    }

    private fun registerPowerReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(
            this,
            powerReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun cleanup() {
        MediaNotificationBridge.setListenerConnected(false)
        MediaNotificationBridge.setLargeIconProvider(null)
        MediaNotificationBridge.setMediaTokensProvider(null)
        MediaNotificationBridge.setFallbackSnapshotProvider(null)
        NotificationAlertBus.clear()
        if (receiverRegistered) {
            try {
                unregisterReceiver(powerReceiver)
            } catch (_: Exception) {
                // Already unregistered
            }
            receiverRegistered = false
        }
    }
}
