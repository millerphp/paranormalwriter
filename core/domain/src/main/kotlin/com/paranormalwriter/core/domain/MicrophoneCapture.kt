package com.paranormalwriter.core.domain

import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * One buffer of PCM audio from the shared microphone capture (ADR 008).
 *
 * Holds raw 16-bit PCM samples and the instant the buffer was captured (on the
 * Session time base). [pcm] is a mutable array, so structural equality compares
 * its contents element-wise rather than by reference.
 *
 * See `/spec/interfaces/microphone-capture.md`.
 */
class AudioFrame(val pcm: ShortArray, val capturedAt: Instant) {

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioFrame) return false
        if (!pcm.contentEquals(other.pcm)) return false
        if (capturedAt != other.capturedAt) return false
        return true
    }

    override fun hashCode(): Int {
        var result = pcm.contentHashCode()
        result = 31 * result + capturedAt.hashCode()
        return result
    }

    override fun toString(): String =
        "AudioFrame(pcm=${pcm.size} samples, capturedAt=$capturedAt)"
}

/**
 * A **single** shared microphone capture per Session (ADR 008). Its audio frames
 * feed the Ambient Audio [SignalInput] (feature extraction for Signals only). The
 * mic is a Signal source; its audio is **never stored** in any Capture or Stroke
 * Log entry.
 *
 * See `/spec/interfaces/microphone-capture.md`.
 */
interface MicrophoneCapture {

    /** True while a capture is running and the mic permission is granted. */
    val isActive: Boolean

    /**
     * Shared stream of audio frames for the active Session. Cold per Session;
     * multiple collectors receive the same frames. Completes when the Session
     * stops. Emits nothing (and [isActive] is false) when mic permission is
     * absent — callers fall back explicitly; the stream never throws for the
     * ordinary "no permission" case.
     */
    fun audioFrames(): Flow<AudioFrame>
}
