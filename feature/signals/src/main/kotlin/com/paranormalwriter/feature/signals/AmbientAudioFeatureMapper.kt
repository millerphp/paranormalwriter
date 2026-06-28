package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId

/**
 * Pure mapping from a PCM buffer to the Ambient Audio Signal values, so the
 * Android [AmbientAudioInput] adapter carries no logic of its own. Combines
 * [AudioFeatures] (extraction) with [SignalNormalizer] (range mapping).
 */
object AmbientAudioFeatureMapper {

    /**
     * Derives the `AUDIO_RMS` and `AUDIO_SPECTRAL_CENTROID` Signal values from
     * [pcm], both normalized to `[0,1)`. [sampleRateHz] must be positive.
     */
    fun toSignals(pcm: ShortArray, sampleRateHz: Int): Map<SignalId, Double> {
        val rms = SignalNormalizer.audioRms(AudioFeatures.rms(pcm))
        val centroid = SignalNormalizer.audioSpectralCentroid(
            centroidHz = AudioFeatures.spectralCentroidHz(pcm, sampleRateHz),
            sampleRateHz = sampleRateHz,
        )
        return mapOf(
            SignalId.AUDIO_RMS to rms,
            SignalId.AUDIO_SPECTRAL_CENTROID to centroid,
        )
    }
}
