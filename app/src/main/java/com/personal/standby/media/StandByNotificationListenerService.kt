package com.personal.standby.media

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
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

/**
 * Bound by Android once Notification Access is granted.
 * Powers:
 * 1. Instant charger plug-in auto-launch (when locked) & prompt notifications
 * 2. Tier-3 Notification LargeIcon album art fallback & live media notification updates
 * 3. MediaSessionManager.getActiveSessions(...) access for MediaControllerBridge
 */
class StandByNotificationListenerService : NotificationListenerService() {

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
        MediaNotificationBridge.setLargeIconProvider { pkg -> findMediaLargeIcon(pkg) }
        registerPowerReceiver()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn?.notification?.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true) {
            MediaNotificationBridge.notifyMediaNotificationUpdated()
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
        MediaNotificationBridge.setLargeIconProvider(null)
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
