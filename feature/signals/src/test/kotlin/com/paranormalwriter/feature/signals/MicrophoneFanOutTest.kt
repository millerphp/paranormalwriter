package com.paranormalwriter.feature.signals

import app.cash.turbine.test
import com.paranormalwriter.core.domain.AudioFrame
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.MicrophoneCapture
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * Verifies the ADR 008 fan-out — one shared microphone capture feeding
 * independent consumers — in a pure JVM test using an in-memory shared Flow as
 * the fake [MicrophoneCapture], avoiding the (excluded) Android adapter.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MicrophoneFanOutTest {

    private class FakeSharedCapture(
        private val frames: MutableSharedFlow<AudioFrame>,
        override val isActive: Boolean = true,
    ) : MicrophoneCapture {
        override fun audioFrames(): Flow<AudioFrame> = frames.asSharedFlow()
    }

    private fun frame(vararg pcm: Short) = AudioFrame(pcm, Instant.EPOCH)

    @Test
    fun one_capture_fans_out_to_two_consumers() = runTest {
        val shared = MutableSharedFlow<AudioFrame>()
        val capture = FakeSharedCapture(shared)

        // Consumer A: the Ambient Audio entropy path (feature extraction).
        val entropySignals = mutableListOf<Map<SignalId, Double>>()
        // Consumer B: a second consumer that just counts frames.
        val frameSampleCounts = mutableListOf<Int>()

        val sampleRate = 16_000
        val entropyJob = launch {
            capture.audioFrames()
                .map { AmbientAudioFeatureMapper.toSignals(it.pcm, sampleRate) }
                .collect { entropySignals += it }
        }
        val secondJob = launch {
            capture.audioFrames().collect { frameSampleCounts += it.pcm.size }
        }

        // Let both collectors subscribe before emitting.
        runCurrent()
        shared.emit(frame(10_000, -10_000, 10_000, -10_000))
        shared.emit(frame(0, 0))
        runCurrent()

        // Both consumers received both frames from the single capture.
        assertEquals(2, entropySignals.size)
        assertEquals(2, frameSampleCounts.size)
        assertEquals(listOf(4, 2), frameSampleCounts)
        assertTrue(entropySignals[0].containsKey(SignalId.AUDIO_RMS))
        assertTrue(entropySignals[0].containsKey(SignalId.AUDIO_SPECTRAL_CENTROID))

        entropyJob.cancel()
        secondJob.cancel()
    }

    @Test
    fun ambient_feature_stream_emits_signals_per_frame() = runTest {
        val shared = MutableSharedFlow<AudioFrame>()
        val capture = FakeSharedCapture(shared)
        assertTrue(capture.isActive)

        capture.audioFrames()
            .map { AmbientAudioFeatureMapper.toSignals(it.pcm, 16_000) }
            .test {
                shared.emit(frame(20_000, -20_000, 20_000, -20_000))
                val signals = awaitItem()
                assertTrue(signals.getValue(SignalId.AUDIO_RMS) > 0.0)
                cancelAndIgnoreRemainingEvents()
            }
    }
}
