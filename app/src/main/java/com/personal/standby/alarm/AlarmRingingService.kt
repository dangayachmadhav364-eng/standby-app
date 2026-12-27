package com.personal.standby.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.IBinder
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.app.NotificationCompat

/**
 * Foreground service that rings alarms and timers reliably even when StandBy is closed.
 * Intentionally avoids fullScreenIntent Activity to uphold the zero-Activity rule.
 */
class AlarmRingingService : Service() {

    companion object {
        private const val CHANNEL_ID = "standby_alarm_channel"
        private const val NOTIFICATION_ID = 4011
    }

    private var mediaPlayer: MediaPlayer? = null
    private var vibratorManager: VibratorManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val id = intent?.getIntExtra(AlarmReceiver.EXTRA_ID, 0) ?: 0
        val label = intent?.getStringExtra(AlarmReceiver.EXTRA_LABEL) ?: "Lume Alarm"
        val isTimer = intent?.getBooleanExtra(AlarmReceiver.EXTRA_IS_TIMER, false) ?: false
        val snoozeMin = intent?.getIntExtra(AlarmReceiver.EXTRA_SNOOZE_MIN, 9) ?: 9

        ensureChannel()
        val notification = buildNotification(id, label, isTimer, snoozeMin)
        startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )

        AlarmStateBus.setRinging(RingingAlert(id, label, isTimer, snoozeMin))
        startAlarmAudioAndVibration()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopAlarmAudioAndVibration()
        AlarmStateBus.setRinging(null)
        super.onDestroy()
    }

    private fun startAlarmAudioAndVibration() {
        stopAlarmAudioAndVibration()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (_: Exception) {}
        try {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager = vm
            vm.defaultVibrator.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 600, 400), 0)
            )
        } catch (_: Exception) {}
    }

    private fun stopAlarmAudioAndVibration() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        try { vibratorManager?.defaultVibrator?.cancel() } catch (_: Exception) {}
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Lume Alarms & Timers",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Active ringing alarms and timers"
            setSound(null, null) // Sound played on USAGE_ALARM via MediaPlayer
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(
        id: Int,
        label: String,
        isTimer: Boolean,
        snoozeMin: Int
    ): Notification {
        val stopIntent = PendingIntent.getBroadcast(
            this,
            id + 70_000,
            Intent(this, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_STOP
                putExtra(AlarmReceiver.EXTRA_ID, id)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozeIntent = PendingIntent.getBroadcast(
            this,
            id + 80_000,
            Intent(this, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_SNOOZE
                putExtra(AlarmReceiver.EXTRA_ID, id)
                putExtra(AlarmReceiver.EXTRA_LABEL, label)
                putExtra(AlarmReceiver.EXTRA_SNOOZE_MIN, snoozeMin)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (isTimer) "Timer Finished" else "Alarm")
            .setContentText(label)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .addAction(0, "Stop", stopIntent)

        if (!isTimer) {
            builder.addAction(0, "Snooze (${snoozeMin}m)", snoozeIntent)
        }
        return builder.build()
    }
}
