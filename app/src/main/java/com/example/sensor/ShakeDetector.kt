package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Uses Android's real [SensorManager] ([Sensor.TYPE_ACCELEROMETER]) to detect physical shakes
 * for accelerating instant Polaroid chemical development.
 */
class ShakeDetector(
    context: Context,
    private val gThreshold: Float = 1.65f,
    private val minIntervalMs: Long = 240L,
    private val onShakeDetected: (intensity: Float) -> Unit
) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var isRegistered = false
    private var lastShakeTimestampMs = 0L

    fun start() {
        if (isRegistered || accelerometer == null) return
        sensorManager?.registerListener(
            this,
            accelerometer,
            SensorManager.SENSOR_DELAY_GAME
        )
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        sensorManager?.unregisterListener(this)
        isRegistered = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val gX = event.values[0] / SensorManager.GRAVITY_EARTH
        val gY = event.values[1] / SensorManager.GRAVITY_EARTH
        val gZ = event.values[2] / SensorManager.GRAVITY_EARTH

        val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)
        val deltaG = kotlin.math.abs(gForce - 1f)

        val now = System.currentTimeMillis()
        if (deltaG >= (gThreshold - 1f) && (now - lastShakeTimestampMs) >= minIntervalMs) {
            lastShakeTimestampMs = now
            val normalizedIntensity = (deltaG / 1.5f).coerceIn(0.4f, 1.5f)
            onShakeDetected(normalizedIntensity)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
