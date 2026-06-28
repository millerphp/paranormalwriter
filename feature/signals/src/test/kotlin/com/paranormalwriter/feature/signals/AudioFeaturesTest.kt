package com.paranormalwriter.feature.signals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioFeaturesTest {

    @Test
    fun rms_of_empty_buffer_is_zero() {
        assertEquals(0.0, AudioFeatures.rms(shortArrayOf()), TOLERANCE)
    }

    @Test
    fun rms_of_silence_is_zero() {
        assertEquals(0.0, AudioFeatures.rms(ShortArray(8)), TOLERANCE)
    }

    @Test
    fun rms_of_full_scale_constant_is_near_one() {
        val fullScale = ShortArray(8) { Short.MAX_VALUE }
        val rms = AudioFeatures.rms(fullScale)
        // 32767/32768 ≈ 0.99997; squared & rooted stays just under 1.0.
        assertTrue(rms > 0.999 && rms <= 1.0)
    }

    @Test
    fun rms_grows_with_amplitude() {
        val quiet = AudioFeatures.rms(shortArrayOf(100, -100, 100, -100))
        val loud = AudioFeatures.rms(shortArrayOf(10_000, -10_000, 10_000, -10_000))
        assertTrue(loud > quiet)
    }

    @Test
    fun zero_crossing_rate_of_short_buffer_is_zero() {
        assertEquals(0.0, AudioFeatures.zeroCrossingRate(shortArrayOf()), TOLERANCE)
        assertEquals(0.0, AudioFeatures.zeroCrossingRate(shortArrayOf(5)), TOLERANCE)
    }

    @Test
    fun zero_crossing_rate_of_constant_sign_is_zero() {
        assertEquals(0.0, AudioFeatures.zeroCrossingRate(shortArrayOf(1, 2, 3, 4)), TOLERANCE)
    }

    @Test
    fun zero_crossing_rate_of_alternating_is_one() {
        // Every adjacent pair changes sign: 3 crossings over 3 gaps = 1.0.
        assertEquals(1.0, AudioFeatures.zeroCrossingRate(shortArrayOf(1, -1, 1, -1)), TOLERANCE)
    }

    @Test
    fun zero_crossing_treats_zero_as_non_negative() {
        // 0 is non-negative; -1 -> 0 is a sign change, 0 -> 1 is not.
        assertEquals(0.5, AudioFeatures.zeroCrossingRate(shortArrayOf(-1, 0, 1)), TOLERANCE)
    }

    @Test
    fun spectral_centroid_scales_zcr_to_hz() {
        // Alternating ZCR=1.0 → f = (1/2)·16000 = 8000 Hz.
        assertEquals(
            8_000.0,
            AudioFeatures.spectralCentroidHz(shortArrayOf(1, -1, 1, -1), 16_000),
            TOLERANCE,
        )
    }

    @Test
    fun spectral_centroid_rejects_non_positive_rate() {
        assertThrows(IllegalArgumentException::class.java) {
            AudioFeatures.spectralCentroidHz(shortArrayOf(1, -1), -1)
        }
    }

    companion object {
        private const val TOLERANCE = 1e-6
    }
}
