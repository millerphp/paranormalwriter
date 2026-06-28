# Contract: MicrophoneCapture

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 008](../decisions/008-canvas-output-and-capture-encoding.md)

## Purpose

Captures raw microphone audio frames that feed the **Ambient Audio Input** only.
The mic is a **Signal source**; its audio is **never stored** in any Capture or
Stroke Log entry (ADR 008). Ported near-verbatim from `../ParanormalVoice`.

## GLOSSARY terms

Ambient Audio Input, Signal.

## Contract

```kotlin
/** A block of PCM samples with a capture timestamp on the Session time base. */
data class AudioFrame(val pcm: ShortArray, val capturedAt: Instant)

interface MicrophoneCapture {
    /** True while capture is active (started + RECORD_AUDIO granted). */
    val isActive: Boolean

    /**
     * A Flow of PCM AudioFrames for feature extraction (RMS, spectral centroid).
     * Emits nothing if RECORD_AUDIO is not granted. The single shared capture is
     * fanned to the Ambient Audio Input; audio is consumed for Signals only and
     * never written to disk (ADR 008).
     */
    fun audioFrames(): Flow<AudioFrame>
}
```

## Notes

- Single shared capture per Session, shared to feature extraction (mirrors the
  sibling apps' shared-mic pattern). There is no recording leg in Writer.
- Sample rate and frame size are named constants in `:feature:signals`.

## Error states

- `RECORD_AUDIO` not granted → `isActive == false`, empty stream; the Ambient
  Audio Input simply contributes no Signals; the degraded state is surfaced by the
  `SignalSnapshotProvider`/`StrokeSelector` (F-002), never silently faked.
