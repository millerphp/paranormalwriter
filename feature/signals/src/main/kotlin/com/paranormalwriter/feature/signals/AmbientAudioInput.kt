package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.MicrophoneCapture
import com.paranormalwriter.core.domain.SignalInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Thin adapter: consumes the shared [MicrophoneCapture] frames (ADR 008) and
 * maps each to the `AUDIO_RMS` and `AUDIO_SPECTRAL_CENTROID` Signals via the pure
 * [AudioFeatures] + [SignalNormalizer]. EXCLUDED from the JaCoCo gate
 * (Robolectric bypasses the agent; the math is gated in the pure classes).
 *
 * One shared capture is fanned to entropy (this input) — the fan-out is verified
 * in pure/JVM tests against a fake [MicrophoneCapture].
 */
class AmbientAudioInput(
    private val capture: MicrophoneCapture,
    private val sampleRateHz: Int,
) : SignalInput {

    override val provides: Set<SignalId> =
        setOf(SignalId.AUDIO_RMS, SignalId.AUDIO_SPECTRAL_CENTROID)

    override val isAvailable: Boolean
        get() = capture.isActive

    override fun readings(): Flow<Map<SignalId, Double>> =
        capture.audioFrames().map { frame ->
            AmbientAudioFeatureMapper.toSignals(frame.pcm, sampleRateHz)
        }
}
