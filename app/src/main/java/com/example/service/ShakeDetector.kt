package com.example.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.domain.model.ShakeSensitivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

@Singleton
class ShakeDetector @Inject constructor(
    @ApplicationContext private val context: Context
) : SensorEventListener {

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var onShake: (() -> Unit)? = null
    private var thresholdG: Float = ShakeSensitivity.MEDIUM.thresholdG
    private var lastShakeTimeMs: Long = 0L
    private var isRegistered: Boolean = false

    fun start(sensitivity: ShakeSensitivity, onShakeDetected: () -> Unit) {
        thresholdG = sensitivity.thresholdG
        onShake = onShakeDetected
        if (!isRegistered && accelerometer != null) {
            sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            isRegistered = true
        }
    }

    fun updateSensitivity(sensitivity: ShakeSensitivity) {
        thresholdG = sensitivity.thresholdG
    }

    fun stop() {
        if (isRegistered) {
            sensorManager?.unregisterListener(this)
            isRegistered = false
        }
        onShake = null
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val gForce = sqrt((x * x + y * y + z * z).toDouble()).toFloat() / SensorManager.GRAVITY_EARTH
        if (gForce > thresholdG) {
            val now = System.currentTimeMillis()
            if (now - lastShakeTimeMs > 1200L) {
                lastShakeTimeMs = now
                onShake?.invoke()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
