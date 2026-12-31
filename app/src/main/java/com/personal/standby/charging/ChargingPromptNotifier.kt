package com.personal.standby.charging

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personal.standby.R
import com.personal.standby.overlay.LumeLaunchRouter

object ChargingPromptNotifier {
    private const val CHANNEL_ID = "lume_charging_prompt_v1"
    private const val LOCKSCREEN_CHANNEL_ID = "lume_lockscreen_launch_v1"
    private const val NOTIF_ID = 1001

    fun hasNotificationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val promptChannel = NotificationChannel(
            CHANNEL_ID,
            "Charging Activation Prompt",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            description = "Asks whether to launch Lume when plugged in"
        }
        nm.createNotificationChannel(promptChannel)

        val lockChannel = NotificationChannel(
            LOCKSCREEN_CHANNEL_ID,
            "Lock-Screen Bedside Launch",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            description = "Wakes and displays Lume directly over the lock screen when plugged in"
        }
        nm.createNotificationChannel(lockChannel)
    }

    @SuppressLint("MissingPermission")
    fun show(
        context: Context,
        preferOverlay: Boolean = false,
        triggerFullScreen: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val locked = LumeLaunchRouter.isDeviceLocked(context)
        val launchTrigger = if (triggerFullScreen) {
            com.personal.standby.diagnostics.SessionTrigger.AUTO_LAUNCH_LOCKED
        } else {
            com.personal.standby.diagnostics.SessionTrigger.CHARGING_PROMPT
        }
        val launchPending = LumeLaunchRouter.buildLaunchPendingIntent(
            context = context,
            requestCode = 10,
            overlayEnabled = preferOverlay,
            fromChargingPrompt = true,
            trigger = launchTrigger
        )

        // On lock screen, backing the "Activate" button with an internal BroadcastReceiver
        // + setAuthenticationRequired(false) avoids forcing PIN/biometric unlock on tap.
        val activatePending = if (locked) {
            val receiverIntent = Intent(context, LockScreenActivateReceiver::class.java)
            PendingIntent.getBroadcast(
                context,
                12,
                receiverIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            launchPending
        }

        val dismissIntent = Intent(context, DismissReceiver::class.java)
        val dismissPending = PendingIntent.getBroadcast(
            context,
            11,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val activateAction = NotificationCompat.Action.Builder(
            0,
            "Activate",
            activatePending
        ).setAuthenticationRequired(false).build()

        val dismissAction = NotificationCompat.Action.Builder(
            0,
            "Not now",
            dismissPending
        ).setAuthenticationRequired(false).build()

        val useFsi = triggerFullScreen && LumeLaunchRouter.canUseFullScreenIntent(context)
        val channelId = if (useFsi) LOCKSCREEN_CHANNEL_ID else CHANNEL_ID

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_lume_mono)
            .setContentTitle(if (locked) "Lume Bedside Ready" else "Charging detected")
            .setContentText(if (locked) "Tap Activate to open over lock screen" else "Tap Activate to launch Lume")
            .setPriority(if (useFsi) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (useFsi) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(30_000L)
            .setContentIntent(launchPending)
            .addAction(activateAction)
            .addAction(dismissAction)

        if (useFsi) {
            val fsiPending = LumeLaunchRouter.buildLockScreenActivityPendingIntent(
                context = context,
                requestCode = 13,
                fromChargingPrompt = true
            )
            builder.setFullScreenIntent(fsiPending, true)
        }

        return try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
    }
}
