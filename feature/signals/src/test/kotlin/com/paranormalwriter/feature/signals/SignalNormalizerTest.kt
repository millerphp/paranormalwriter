package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalNormalizerTest {

    @Test
    fun normalizes_mid_range_linearly() {
        assertEquals(0.5, SignalNormalizer.normalize(50.0, 100.0), TOLERANCE)
    }

    @Test
    fun clamps_below_range_to_zero() {
        assertEquals(0.0, SignalNormalizer.normalize(-10.0, 100.0), TOLERANCE)
    }

    @Test
    fun clamps_above_range_to_just_under_one() {
        val result = SignalNormalizer.normalize(1_000.0, 100.0)
        assertEquals(SignalNormalizer.MAX_NORMALIZED, result, TOLERANCE)
        assertTrue(result < 1.0)
    }

    @Test
    fun normalize_rejects_non_positive_max() {
        assertThrows(IllegalArgumentException::class.java) {
            SignalNormalizer.normalize(1.0, 0.0)
        }
    }

    @Test
    fun accelerometer_uses_its_range() {
        assertEquals(0.5, SignalNormalizer.accelerometer(10.0), TOLERANCE)
    }

    @Test
    fun magnetometer_uses_its_range() {
        assertEquals(0.25, SignalNormalizer.magnetometer(25.0), TOLERANCE)
    }

    @Test
    fun light_uses_its_range() {
        assertEquals(0.1, SignalNormalizer.light(100.0), TOLERANCE)
    }

    @Test
    fun audio_rms_clamps_into_range() {
        assertEquals(0.5, SignalNormalizer.audioRms(0.5), TOLERANCE)
        assertEquals(SignalNormalizer.MAX_NORMALIZED, SignalNormalizer.audioRms(2.0), TOLERANCE)
    }

    @Test
    fun spectral_centroid_normalizes_against_nyquist() {
        // Nyquist of 16 kHz = 8 kHz; 4 kHz → 0.5.
        assertEquals(0.5, SignalNormalizer.audioSpectralCentroid(4_000.0, 16_000), TOLERANCE)
    }

    @Test
    fun spectral_centroid_rejects_non_positive_rate() {
        assertThrows(IllegalArgumentException::class.java) {
            SignalNormalizer.audioSpectralCentroid(1.0, 0)
        }
    }

    @Test
    fun for_signal_dispatches_each_signal() {
        assertEquals(
            0.5,
            SignalNormalizer.forSignal(SignalId.ACCELEROMETER_MAGNITUDE, 10.0, 16_000),
            TOLERANCE,
        )
        assertEquals(
            0.25,
            SignalNormalizer.forSignal(SignalId.MAGNETOMETER_MAGNITUDE, 25.0, 16_000),
            TOLERANCE,
        )
        assertEquals(
            0.1,
            SignalNormalizer.forSignal(SignalId.LIGHT, 100.0, 16_000),
            TOLERANCE,
        )
        assertEquals(
            0.5,
            SignalNormalizer.forSignal(SignalId.AUDIO_RMS, 0.5, 16_000),
            TOLERANCE,
        )
        assertEquals(
            0.5,
            SignalNormalizer.forSignal(SignalId.AUDIO_SPECTRAL_CENTROID, 4_000.0, 16_000),
            TOLERANCE,
        )
    }

    companion object {
        private const val TOLERANCE = 1e-6
    }
}
