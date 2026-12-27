package com.personal.standby.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class ChargingSample(
    val timestampMillis: Long,
    val watts: Float,
    val percent: Int,
    val tempC: Float
)

data class BatteryTelemetry(
    val percent: Int = 0,
    val pluggedType: Int = 0,
    val chargingLabel: String = "Unplugged",
    val watts: Float = 0f,
    val voltageVolts: Float = 0f,
    val currentMa: Float = 0f,
    val tempC: Float = 25f,
    val timeToFullMillis: Long = -1L,
    val isOverheating: Boolean = false,
    val sessionHistory: List<ChargingSample> = emptyList()
)

class BatteryMonitor(private val context: Context) {

    companion object {
        const val OVERHEAT_TRIGGER_C = 45.0f
        const val OVERHEAT_CLEAR_C = 42.0f

        /**
         * Pure JVM thermal-safety classifier with hysteresis so normal 40–42 °C charging
         * (common on fast-charging phones and warm climates) does not silently throttle
         * clocks to 1 Hz, dim brightness, or disable ambient glow.
         */
        fun computeOverheating(tempC: Float, wasOverheating: Boolean): Boolean {
            if (!tempC.isFinite() || tempC < -20f || tempC > 100f) return false
            return if (wasOverheating) {
                tempC > OVERHEAT_CLEAR_C
            } else {
                tempC >= OVERHEAT_TRIGGER_C
            }
        }
    }

    private val batteryManager =
        context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    private val _telemetry = MutableStateFlow(BatteryTelemetry())
    val telemetry: StateFlow<BatteryTelemetry> = _telemetry.asStateFlow()

    private val history = ArrayDeque<ChargingSample>()

    fun refresh(intent: Intent? = null): BatteryTelemetry {
        val batteryIntent = intent ?: context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) ?: 250
        val tempC = tempTenths / 10f
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val voltageV = voltageMv / 1000f

        val rawCurrent = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // Android devices report microamps (or occasionally milliamps on older kernels)
        val currentMa = if (abs(rawCurrent) > 10_000) rawCurrent / 1000f else rawCurrent.toFloat()
        val watts = (abs(currentMa) / 1000f) * voltageV

        val timeToFull = try {
            batteryManager.computeChargeTimeRemaining()
        } catch (_: Exception) {
            -1L
        }

        val label = when {
            (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> "Wireless"
            (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> "Wired AC"
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> "Wired USB"
            (plugged and BatteryManager.BATTERY_PLUGGED_DOCK) != 0 -> "Dock"
            else -> "Unplugged"
        }

        val now = System.currentTimeMillis()
        val last = history.lastOrNull()
        if (last == null || now - last.timestampMillis >= 15_000L) {
            history.addLast(ChargingSample(now, watts, percent, tempC))
            while (history.size > 120) history.removeFirst()
        }

        val snapshot = BatteryTelemetry(
            percent = percent,
            pluggedType = plugged,
            chargingLabel = label,
            watts = watts,
            voltageVolts = voltageV,
            currentMa = abs(currentMa),
            tempC = tempC,
            timeToFullMillis = timeToFull,
            isOverheating = computeOverheating(tempC, _telemetry.value.isOverheating),
            sessionHistory = history.toList()
        )
        _telemetry.value = snapshot
        return snapshot
    }
}
