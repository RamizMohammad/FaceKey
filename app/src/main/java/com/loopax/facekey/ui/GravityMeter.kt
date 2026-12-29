package com.loopax.facekey.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Which way is down for the phone, so a scan can tell a turned phone from a turned head. */
class GravityMeter(context: Context) : SensorEventListener {

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? =
        sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** Latest reading, or null when the phone has no such sensor. */
    @Volatile
    var gravity: FloatArray? = null
        private set

    fun start() {
        sensor?.let { sensors?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    fun stop() {
        sensors?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val old = gravity
        // Light smoothing: a plain accelerometer also picks up hand shake.
        gravity = FloatArray(3) { i -> if (old == null) event.values[i] else old[i] + (event.values[i] - old[i]) * 0.3f }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
