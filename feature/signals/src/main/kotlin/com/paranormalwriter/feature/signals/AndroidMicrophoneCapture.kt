package com.paranormalwriter.feature.signals

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.paranormalwriter.core.domain.AudioFrame
import com.paranormalwriter.core.domain.MicrophoneCapture
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import java.time.Instant

/**
 * Thin Android adapter: a single shared [AudioRecord] capture, fanned out to
 * multiple collectors via [shareIn] (ADR 008). EXCLUDED from the JaCoCo gate —
 * Robolectric's classloader bypasses the JaCoCo agent so framework adapters earn
 * no coverage credit; the real feature logic lives in [AudioFeatures] which IS
 * gated. Exercised by instrumented tests on device.
 *
 * @param scope the Session-scoped coroutine scope the shared capture lives in.
 */
class AndroidMicrophoneCapture(
    private val context: Context,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.systemUTC(),
    val sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
) : MicrophoneCapture {

    override val isActive: Boolean
        get() = hasPermission()

    private val shared: Flow<AudioFrame> by lazy {
        if (!hasPermission()) {
            emptyFlow()
        } else {
            rawFrames()
                .flowOn(Dispatchers.IO)
                .shareIn(scope, SharingStarted.WhileSubscribed(), replay = 0)
        }
    }

    override fun audioFrames(): Flow<AudioFrame> = shared

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun rawFrames(): Flow<AudioFrame> = callbackFlow {
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = if (minBuffer > 0) minBuffer else DEFAULT_BUFFER_BYTES
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRateHz,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize,
        )
        val frameSamples = bufferSize / Short.SIZE_BYTES
        record.startRecording()
        try {
            while (!isClosedForSend) {
                val buffer = ShortArray(frameSamples)
                val read = record.read(buffer, 0, frameSamples)
                if (read > 0) {
                    val frame = AudioFrame(
                        pcm = buffer.copyOf(read),
                        capturedAt = Instant.now(clock),
                    )
                    trySend(frame)
                }
            }
        } finally {
            record.stop()
            record.release()
        }
        awaitClose { }
    }

    companion object {
        /** Capture rate in Hz (16 kHz is ample for ambient features). */
        const val DEFAULT_SAMPLE_RATE_HZ: Int = 16_000

        /** Fallback buffer size in bytes when the platform reports an error. */
        const val DEFAULT_BUFFER_BYTES: Int = 4_096
    }
}
