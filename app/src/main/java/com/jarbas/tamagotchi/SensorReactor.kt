package com.jarbas.tamagotchi

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.sqrt

class SensorReactor(
    context: Context,
    private val onEvent: (String) -> Unit
) : SensorEventListener {
    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private var filteredG = 1.0
    private var lastTriggerMs = 0L
    private var lowGCount = 0
    private var shakeCount = 0

    // Se ainda disparar fácil, aumente estes números
    private val freeFallThresholdG = 0.14
    private val shakeThresholdG = 3.2
    private val impactThresholdG = 5.4
    private val cooldownMs = 12_000L

    fun start() {
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() = sm.unregisterListener(this)

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val rawG = sqrt((x * x + y * y + z * z).toDouble()) / 9.81

        filteredG = filteredG * 0.65 + rawG * 0.35

        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < cooldownMs) return

        if (rawG < freeFallThresholdG && filteredG < 0.45) {
            lowGCount++
            shakeCount = 0
            if (lowGCount >= 3) {
                lowGCount = 0
                lastTriggerMs = now
                onEvent("FREE_FALL_DROP")
            }
            return
        } else {
            lowGCount = 0
        }

        if (rawG >= impactThresholdG) {
            shakeCount = 0
            lastTriggerMs = now
            onEvent("IMPACT")
            return
        }

        if (abs(rawG - 1.0) > (shakeThresholdG - 1.0)) {
            shakeCount++
            if (shakeCount >= 4) {
                shakeCount = 0
                lastTriggerMs = now
                onEvent("SHAKE")
            }
        } else {
            shakeCount = (shakeCount - 1).coerceAtLeast(0)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
