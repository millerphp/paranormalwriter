package com.paranormalwriter.feature.signals

import kotlin.math.sqrt

/**
 * Pure, deterministic feature extraction over a buffer of 16-bit PCM samples for
 * the Ambient Audio Input (ADR 008). No Android types — the
 * [com.paranormalwriter.core.domain.MicrophoneCapture] adapter supplies the raw
 * samples and this object derives the entropy features.
 *
 * Two features are computed:
 *
 * - **RMS energy**, normalized to `[0,1]` against the full 16-bit scale.
 * - **Spectral centroid estimate** via the zero-crossing rate (ZCR) proxy. A
 *   true centroid needs an FFT; the ZCR is a cheap, monotone-in-brightness proxy
 *   (more high-frequency content → more sign changes) that is fully
 *   deterministic. The result is expressed in Hz as `(ZCR / 2) · sampleRate`,
 *   which the [SignalNormalizer] then scales against the Nyquist limit.
 */
object AudioFeatures {

    /** Full-scale magnitude of a signed 16-bit PCM sample (`2^15`). */
    const val PCM_16_BIT_FULL_SCALE: Double = 32768.0

    /**
     * Root-mean-square energy of [samples] normalized to `[0,1]`. An empty
     * buffer has no energy → `0.0`.
     */
    fun rms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sumOfSquares = 0.0
        for (sample in samples) {
            val normalized = sample / PCM_16_BIT_FULL_SCALE
            sumOfSquares += normalized * normalized
        }
        return sqrt(sumOfSquares / samples.size).coerceIn(0.0, 1.0)
    }

    /**
     * Zero-crossing rate of [samples] in `[0,1]`: the fraction of adjacent sample
     * pairs whose sign changes. Fewer than two samples → `0.0`.
     */
    fun zeroCrossingRate(samples: ShortArray): Double {
        if (samples.size < 2) return 0.0
        var crossings = 0
        for (i in 1 until samples.size) {
            val previousNonNegative = samples[i - 1] >= 0
            val currentNonNegative = samples[i] >= 0
            if (previousNonNegative != currentNonNegative) crossings++
        }
        return crossings.toDouble() / (samples.size - 1)
    }

    /**
     * Spectral-centroid estimate in Hz from the zero-crossing rate. For a
     * sinusoid the ZCR relates to frequency as `f = (ZCR / 2) · sampleRate`, so
     * we reuse that mapping as a cheap brightness proxy. [sampleRateHz] must be
     * positive.
     */
    fun spectralCentroidHz(samples: ShortArray, sampleRateHz: Int): Double {
        require(sampleRateHz > 0) { "sampleRateHz must be positive" }
        return zeroCrossingRate(samples) / 2.0 * sampleRateHz
    }
}
