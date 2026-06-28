package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId

/**
 * Maps each raw physical sensor reading to the normalized `[0,1)` range required
 * by [com.paranormalwriter.core.domain.SignalSnapshot], clamping out-of-range
 * inputs. Pure and deterministic — all real normalization logic lives here so it
 * is fully unit-tested (the Android adapters merely supply raw values).
 *
 * Per-Signal expected physical ranges are named constants (no magic numbers,
 * ADR 002 / F-002). Ranges chosen for typical handset sensors:
 *
 * - **Accelerometer magnitude:** `0–20 m/s²` (≈ 0–2g of motion energy).
 * - **Magnetometer magnitude:** `0–100 µT` (Earth's field ≈ 25–65 µT; headroom
 *   for nearby ferrous/electrical sources, the "EMF" proxy).
 * - **Light:** `0–1000 lux` (dark room to bright indoor).
 * - **Audio RMS:** `0–1` (already normalized by [AudioFeatures]).
 * - **Audio spectral centroid:** `0–(sampleRate/2)` Hz (the Nyquist limit); the
 *   upper bound is supplied per call since it depends on the capture rate.
 */
object SignalNormalizer {

    /** Lower bound shared by every Signal's physical range. */
    const val RANGE_MIN: Double = 0.0

    /** Largest normalized value that stays strictly within `[0,1)`. */
    const val MAX_NORMALIZED: Double = 0.999999

    /** Upper bound of accelerometer magnitude, in m/s². */
    const val ACCELEROMETER_MAX: Double = 20.0

    /** Upper bound of magnetometer magnitude, in µT (EMF proxy). */
    const val MAGNETOMETER_MAX: Double = 100.0

    /** Upper bound of ambient light, in lux. */
    const val LIGHT_MAX: Double = 1000.0

    /** Upper bound of audio RMS — already normalized to `[0,1]` by features. */
    const val AUDIO_RMS_MAX: Double = 1.0

    /**
     * Normalizes [raw] from `[RANGE_MIN, max]` to `[0,1)`, clamping anything
     * outside the range. [max] must be `> RANGE_MIN`.
     */
    fun normalize(raw: Double, max: Double): Double {
        require(max > RANGE_MIN) { "max must be greater than RANGE_MIN" }
        val fraction = (raw - RANGE_MIN) / (max - RANGE_MIN)
        return fraction.coerceIn(RANGE_MIN, MAX_NORMALIZED)
    }

    /** Normalizes an accelerometer-magnitude reading (m/s²) to `[0,1)`. */
    fun accelerometer(magnitude: Double): Double = normalize(magnitude, ACCELEROMETER_MAX)

    /** Normalizes a magnetometer-magnitude reading (µT) to `[0,1)`. */
    fun magnetometer(magnitude: Double): Double = normalize(magnitude, MAGNETOMETER_MAX)

    /** Normalizes an ambient-light reading (lux) to `[0,1)`. */
    fun light(lux: Double): Double = normalize(lux, LIGHT_MAX)

    /** Clamps an already-normalized audio RMS value into `[0,1)`. */
    fun audioRms(rms: Double): Double = normalize(rms, AUDIO_RMS_MAX)

    /**
     * Normalizes a spectral-centroid estimate (Hz) against the Nyquist limit
     * `sampleRate/2`. [sampleRateHz] must be positive.
     */
    fun audioSpectralCentroid(centroidHz: Double, sampleRateHz: Int): Double {
        require(sampleRateHz > 0) { "sampleRateHz must be positive" }
        return normalize(centroidHz, sampleRateHz / 2.0)
    }

    /** Maps a [SignalId] to its normalized value given the Signal's raw reading. */
    fun forSignal(signal: SignalId, raw: Double, sampleRateHz: Int): Double =
        when (signal) {
            SignalId.ACCELEROMETER_MAGNITUDE -> accelerometer(raw)
            SignalId.MAGNETOMETER_MAGNITUDE -> magnetometer(raw)
            SignalId.LIGHT -> light(raw)
            SignalId.AUDIO_RMS -> audioRms(raw)
            SignalId.AUDIO_SPECTRAL_CENTROID -> audioSpectralCentroid(raw, sampleRateHz)
        }
}
