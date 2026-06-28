package com.paranormalwriter.feature.signals

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalInput
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Thin Android adapter over [SensorManager]: accelerometer, magnetometer and
 * ambient-light sensors → normalized Signals via the pure [SignalNormalizer] and
 * [SensorMagnitude]. EXCLUDED from the JaCoCo gate (Robolectric bypasses the
 * agent; the math is gated). Exercised by instrumented tests on device, which
 * tolerate absent sensors.
 *
 * [isAvailable] is `false` when none of the desired sensors exist on the device.
 */
class AndroidSensorInput(
    private val sensorManager: SensorManager,
    private val samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_NORMAL,
) : SignalInput {

    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    private val light: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

    override val provides: Set<SignalId> = buildSet {
        if (accelerometer != null) add(SignalId.ACCELEROMETER_MAGNITUDE)
        if (magnetometer != null) add(SignalId.MAGNETOMETER_MAGNITUDE)
        if (light != null) add(SignalId.LIGHT)
    }

    override val isAvailable: Boolean
        get() = provides.isNotEmpty()

    override fun readings(): Flow<Map<SignalId, Double>> = callbackFlow {
        if (provides.isEmpty()) {
            close()
            return@callbackFlow
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val reading = mapEvent(event) ?: return
                trySend(mapOf(reading))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                // Accuracy changes do not affect the normalized reading.
            }
        }
        accelerometer?.let { sensorManager.registerListener(listener, it, samplingPeriodUs) }
        magnetometer?.let { sensorManager.registerListener(listener, it, samplingPeriodUs) }
        light?.let { sensorManager.registerListener(listener, it, samplingPeriodUs) }
        awaitClose { sensorManager.unregisterListener(listener) }
    }

    private fun mapEvent(event: SensorEvent): Pair<SignalId, Double>? =
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> SignalId.ACCELEROMETER_MAGNITUDE to
                SignalNormalizer.accelerometer(SensorMagnitude.of(event.values))
            Sensor.TYPE_MAGNETIC_FIELD -> SignalId.MAGNETOMETER_MAGNITUDE to
                SignalNormalizer.magnetometer(SensorMagnitude.of(event.values))
            Sensor.TYPE_LIGHT -> SignalId.LIGHT to
                SignalNormalizer.light(event.values.firstOrNull()?.toDouble() ?: 0.0)
            else -> null
        }
}
