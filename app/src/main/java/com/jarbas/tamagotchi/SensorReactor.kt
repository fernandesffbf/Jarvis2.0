package com.jarbas.tamagotchi

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

class SensorReactor(
    context: Context,
    private val onEvent: (String) -> Unit
) : SensorEventListener {
    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var lastTriggerMs = 0L

    fun start() {
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            sm.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() = sm.unregisterListener(this)

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = event.values
        val g = sqrt((x * x + y * y + z * z).toDouble()) / 9.81
        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < 1500L) return

        when {
            g < 0.25 -> { lastTriggerMs = now; onEvent("FREE_FALL_DROP") }
            g > 3.6 -> { lastTriggerMs = now; onEvent("IMPACT") }
            g > 2.2 -> { lastTriggerMs = now; onEvent("SHAKE") }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
