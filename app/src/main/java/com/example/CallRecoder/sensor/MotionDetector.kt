package com.example.CallRecoder.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.sqrt

class MotionDetector(
    context: Context,
    private val onFlipDetected: () -> Unit,
    private val onRotationDetected: () -> Unit,
    private val onShakeDetected: () -> Unit
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var lastFlipTrigger = 0L
    private var lastRotationTrigger = 0L
    private var lastShakeTrigger = 0L
    private var wasUpsideDown = false
    private var lastZ = 0f

    private val triggerCooldownMs = 3000L
    private val upsideDownThreshold = -7.5f
    private val rotationThreshold = 6.5f
    private val shakeThreshold = 15f

    fun start() {
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val now = System.currentTimeMillis()

        val isUpsideDown = z < upsideDownThreshold
        if (isUpsideDown && !wasUpsideDown && now - lastFlipTrigger > triggerCooldownMs) {
            lastFlipTrigger = now
            onFlipDetected()
        }
        wasUpsideDown = isUpsideDown

        val rotationMagnitude = abs(x) + abs(y)
        if (rotationMagnitude > rotationThreshold &&
            abs(z - lastZ) > 3f &&
            now - lastRotationTrigger > triggerCooldownMs
        ) {
            lastRotationTrigger = now
            onRotationDetected()
        }
        lastZ = z

        val gForce = sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH
        if (abs(gForce) > shakeThreshold && now - lastShakeTrigger > triggerCooldownMs) {
            lastShakeTrigger = now
            onShakeDetected()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
