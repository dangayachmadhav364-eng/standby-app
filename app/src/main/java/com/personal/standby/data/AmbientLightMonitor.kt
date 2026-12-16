package com.personal.standby.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AmbientLightMonitor(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    private val _lux = MutableStateFlow(50f)
    val lux: StateFlow<Float> = _lux.asStateFlow()

    private val _isDark = MutableStateFlow(false)
    val isDark: StateFlow<Boolean> = _isDark.asStateFlow()

    private var thresholdLux = 5f
    private var started = false

    fun updateThreshold(threshold: Float) {
        thresholdLux = threshold.coerceAtLeast(1f)
        evaluate(_lux.value)
    }

    fun start() {
        if (started || lightSensor == null) return
        sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        started = true
    }

    fun stop() {
        if (!started) return
        sensorManager.unregisterListener(this)
        started = false
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val value = event?.values?.firstOrNull() ?: return
        _lux.value = value
        evaluate(value)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun evaluate(value: Float) {
        val currentlyDark = _isDark.value
        _isDark.value = if (currentlyDark) {
            value < thresholdLux * 1.6f // hysteresis prevents flicker
        } else {
            value <= thresholdLux
        }
    }
}
