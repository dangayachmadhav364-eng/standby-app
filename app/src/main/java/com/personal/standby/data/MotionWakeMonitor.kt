package com.personal.standby.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.personal.standby.prefs.DisplaySleepMode
import kotlin.math.sqrt

/**
 * Pure JVM sleep policy matching iPhone StandBy's Display Sleep options
 * (*Never*, *After 20 Seconds*, *Automatically in Dark Room*).
 */
object DisplaySleepPolicy {
    const val SLEEP_IDLE_MS = 20_000L

    fun shouldSleep(
        mode: DisplaySleepMode,
        nightModeActive: Boolean,
        hasActiveOverlay: Boolean,
        hasRingingAlert: Boolean,
        hasNotificationBanner: Boolean,
        idleDurationMs: Long
    ): Boolean {
        if (hasActiveOverlay || hasRingingAlert || hasNotificationBanner) return false
        if (idleDurationMs < SLEEP_IDLE_MS) return false
        return when (mode) {
            DisplaySleepMode.NEVER -> false
            DisplaySleepMode.AFTER_20S -> true
            DisplaySleepMode.AUTO_DARK -> nightModeActive
        }
    }
}

/**
 * Lightweight linear-acceleration nudge detector active ONLY while StandBy display is asleep.
 * Lets users wake the clock by gently nudging their nightstand/phone without touching the screen.
 */
class MotionWakeMonitor(
    context: Context,
    private val onWakeNudge: () -> Unit
) : SensorEventListener {

    companion object {
        const val DEFAULT_NUDGE_THRESHOLD_MS2 = 0.85f
        private const val COOLDOWN_MS = 1_200L

        /**
         * Pure JVM magnitude threshold check over linear acceleration (gravity already removed).
         */
        fun isWakeNudge(
            ax: Float,
            ay: Float,
            az: Float,
            thresholdMs2: Float = DEFAULT_NUDGE_THRESHOLD_MS2
        ): Boolean {
            if (!ax.isFinite() || !ay.isFinite() || !az.isFinite()) return false
            val mag = sqrt(ax * ax + ay * ay + az * az)
            return mag >= thresholdMs2
        }
    }

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val linearAccel: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private var registered = false
    private var lastTriggerMs = 0L

    fun start() {
        if (registered || linearAccel == null) return
        try {
            sensorManager.registerListener(this, linearAccel, SensorManager.SENSOR_DELAY_NORMAL)
            registered = true
        } catch (_: Exception) {
            registered = false
        }
    }

    fun stop() {
        if (!registered) return
        try {
            sensorManager.unregisterListener(this)
        } catch (_: Exception) {}
        registered = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 3) return
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < COOLDOWN_MS) return
        if (isWakeNudge(values[0], values[1], values[2])) {
            lastTriggerMs = now
            onWakeNudge()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
