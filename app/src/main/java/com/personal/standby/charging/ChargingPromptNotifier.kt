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
    private const val NOTIF_ID = 1001

    fun hasNotificationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun ensureChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Charging Activation Prompt",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            description = "Asks whether to launch Lume when plugged in"
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission")
    fun show(context: Context, preferOverlay: Boolean = false): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val launchPending = LumeLaunchRouter.buildLaunchPendingIntent(
            context = context,
            requestCode = 10,
            overlayEnabled = preferOverlay,
            fromChargingPrompt = true
        )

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
            launchPending
        ).setAuthenticationRequired(false).build()

        val dismissAction = NotificationCompat.Action.Builder(
            0,
            "Not now",
            dismissPending
        ).setAuthenticationRequired(false).build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lume_mono)
            .setContentTitle("Charging detected")
            .setContentText("Tap Activate to launch Lume")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setTimeoutAfter(30_000L)
            .setContentIntent(launchPending)
            .addAction(activateAction)
            .addAction(dismissAction)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID)
    }
}
