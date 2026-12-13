package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.data.model.LevelOrientation
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Hardware electronic spirit level powered by Android's SensorManager
 * (uses TYPE_ROTATION_VECTOR when available, with automatic TYPE_ACCELEROMETER fallback).
 * Emits low-pass filtered pitch and roll in degrees for portrait camera alignment.
 */
class SpiritLevelSensor(
    context: Context,
    private val onOrientationChanged: (LevelOrientation) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    private var smoothedPitch = 0f
    private var smoothedRoll = 0f
    private var lastEmittedPitch = Float.NaN
    private var lastEmittedRoll = Float.NaN
    private var initialized = false
    private var lastDispatchMs = 0L

    fun start() {
        initialized = false
        lastEmittedPitch = Float.NaN
        lastEmittedRoll = Float.NaN
        val sm = sensorManager ?: return
        val sensor = rotationSensor ?: accelSensor ?: return
        sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastDispatchMs < 40L) return // ~25 Hz max UI cadence

        var rawPitchDeg = 0f
        var rawRollDeg = 0f

        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                // Remap for portrait upright handheld camera (X = right, Z = screen normal)
                SensorManager.remapCoordinateSystem(
                    rotationMatrix,
                    SensorManager.AXIS_X,
                    SensorManager.AXIS_Z,
                    remappedMatrix
                )
                SensorManager.getOrientation(remappedMatrix, orientationAngles)
                rawPitchDeg = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                rawRollDeg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]
                // Portrait upright: gravity is predominantly +Y
                rawRollDeg = Math.toDegrees(atan2(ax.toDouble(), ay.toDouble())).toFloat()
                val horizontal = sqrt((ax * ax + ay * ay).toDouble())
                rawPitchDeg = Math.toDegrees(atan2(az.toDouble(), horizontal)).toFloat()
            }

            else -> return
        }

        if (!initialized) {
            smoothedPitch = rawPitchDeg
            smoothedRoll = rawRollDeg
            initialized = true
        } else {
            val alpha = 0.22f
            smoothedPitch += alpha * (rawPitchDeg - smoothedPitch)
            smoothedRoll += alpha * (rawRollDeg - smoothedRoll)
        }

        val clampedPitch = smoothedPitch.coerceIn(-45f, 45f)
        val clampedRoll = smoothedRoll.coerceIn(-45f, 45f)
        if (!lastEmittedPitch.isNaN() &&
            kotlin.math.abs(clampedPitch - lastEmittedPitch) < 0.35f &&
            kotlin.math.abs(clampedRoll - lastEmittedRoll) < 0.35f
        ) {
            return
        }

        lastDispatchMs = nowMs
        lastEmittedPitch = clampedPitch
        lastEmittedRoll = clampedRoll
        onOrientationChanged(
            LevelOrientation(
                pitchDegrees = clampedPitch,
                rollDegrees = clampedRoll
            )
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
