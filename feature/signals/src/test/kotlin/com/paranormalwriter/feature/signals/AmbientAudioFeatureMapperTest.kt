package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientAudioFeatureMapperTest {

    @Test
    fun maps_silence_to_both_audio_signals() {
        val signals = AmbientAudioFeatureMapper.toSignals(ShortArray(8), 16_000)
        assertTrue(signals.containsKey(SignalId.AUDIO_RMS))
        assertTrue(signals.containsKey(SignalId.AUDIO_SPECTRAL_CENTROID))
        assertEquals(0.0, signals.getValue(SignalId.AUDIO_RMS), TOLERANCE)
        assertEquals(0.0, signals.getValue(SignalId.AUDIO_SPECTRAL_CENTROID), TOLERANCE)
    }

    @Test
    fun maps_alternating_tone_to_normalized_values() {
        val signals = AmbientAudioFeatureMapper.toSignals(
            shortArrayOf(20_000, -20_000, 20_000, -20_000),
            16_000,
        )
        // Loud → positive RMS; full ZCR → centroid at the Nyquist limit, clamped.
        assertTrue(signals.getValue(SignalId.AUDIO_RMS) > 0.0)
        assertEquals(
            SignalNormalizer.MAX_NORMALIZED,
            signals.getValue(SignalId.AUDIO_SPECTRAL_CENTROID),
            TOLERANCE,
        )
    }

    companion object {
        private const val TOLERANCE = 1e-6
    }
}
