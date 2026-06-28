# Contract: CaptureWriter

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 008](../decisions/008-canvas-output-and-capture-encoding.md)

## Purpose

On Drawing completion (ADR 004), rasterizes the completed Drawing (via the
`CanvasRenderer`), encodes the Frame Buffer to a **PNG** file, and assembles a
**Capture** with its readings and time span. The image bytes go to disk; the
`CaptureStore` holds the locator + metadata. Modeled on `../ParanormalImage`'s
capture writer and `../ParanormalVoice`'s recorder patterns (locator/format/decider).

## GLOSSARY terms

Capture Writer, Capture, Drawing, Frame Buffer, Signal Snapshot, Activity Level.

## Contract

```kotlin
interface CaptureWriter {
    /**
     * Renders and encodes [drawing] to an image file and assembles a Capture.
     * [readings]/[activity] are the values at completion; [startOffset]/[endOffset]
     * are the Drawing's time span on the Session time base. Returns Saved(Capture)
     * on success or Absent(reason) on failure — never a partial file (ADR 008).
     */
    suspend fun write(
        sessionId: SessionId,
        drawingIndex: Int,
        drawing: Drawing,
        startOffset: Duration,
        endOffset: Duration,
        readings: SignalSnapshot,
        activity: ActivityLevel,
    ): CaptureResult
}
```

## Notes

- Format is PNG (`"image/png"`) for crisp lossless line art (ADR 008).
- A full deterministic redraw is used for the saved image (F-003 determinism), so
  a Capture can be reproduced from its Stroke Log segment (F-005 fallback).
- A failed write does **not** stop the Session; selection continues (F-004).

## Error states

- `CaptureUnavailable.STORAGE_UNAVAILABLE` — no writable storage / no space.
- `CaptureUnavailable.ENCODER_ERROR` — PNG encode failed.

Both returned as `Absent(reason)` and surfaced; never silent, never partial.
