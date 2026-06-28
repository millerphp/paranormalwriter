package com.paranormalwriter.feature.signals

import kotlin.math.sqrt

/**
 * Pure helper: Euclidean magnitude of a sensor's value vector (e.g. the x/y/z
 * components of the accelerometer or magnetometer). Kept out of the Android
 * adapter so the math is unit-tested and gated.
 */
object SensorMagnitude {

    /** `sqrt(Σ vᵢ²)` of [values]; an empty array has magnitude `0.0`. */
    fun of(values: FloatArray): Double {
        if (values.isEmpty()) return 0.0
        var sumOfSquares = 0.0
        for (value in values) {
            val v = value.toDouble()
            sumOfSquares += v * v
        }
        return sqrt(sumOfSquares)
    }
}
