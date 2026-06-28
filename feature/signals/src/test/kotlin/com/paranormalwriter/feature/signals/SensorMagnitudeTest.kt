package com.paranormalwriter.feature.signals

import org.junit.Assert.assertEquals
import org.junit.Test

class SensorMagnitudeTest {

    @Test
    fun empty_array_has_zero_magnitude() {
        assertEquals(0.0, SensorMagnitude.of(floatArrayOf()), TOLERANCE)
    }

    @Test
    fun computes_euclidean_norm_of_vector() {
        // 3-4-5 right triangle.
        assertEquals(5.0, SensorMagnitude.of(floatArrayOf(3f, 4f)), TOLERANCE)
    }

    @Test
    fun computes_norm_of_three_axis_vector() {
        // sqrt(1+4+4) = 3.
        assertEquals(3.0, SensorMagnitude.of(floatArrayOf(1f, 2f, 2f)), TOLERANCE)
    }

    @Test
    fun handles_negative_components() {
        assertEquals(5.0, SensorMagnitude.of(floatArrayOf(-3f, -4f)), TOLERANCE)
    }

    companion object {
        private const val TOLERANCE = 1e-6
    }
}
