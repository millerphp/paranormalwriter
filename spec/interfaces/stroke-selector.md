# Contract: StrokeSelector

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 002](../decisions/002-environmental-stroke-selection.md),
> [ADR 004](../decisions/004-activity-driven-timing-and-drawing-boundary.md)

## Purpose

Applies **Stroke Selection** continuously during a Session: at each Generation
Frame it pulls a Stroke Bank index and maps a placement from the current Signal
Snapshot (+ bounded dither), emitting a stream of **Selected Strokes** paced by the
Activity-driven Generation Rate. Depends only on abstractions. Analog of
`../ParanormalVoice`'s Word Selector.

## GLOSSARY terms

Stroke Selection, Stroke Selector, Selected Stroke, Generation Frame, Generation
Rate, Activity Lull, Placement.

## Contract

```kotlin
interface StrokeSelector {
    /**
     * A hot Flow of Selected Strokes, one per Generation Frame, paced by the
     * Generation Rate (Activity-driven, ADR 004). Each carries its bankIndex,
     * placement, drawingIndex, offset, and readings. Under no live Signals, the
     * Entropy Source fallback drives selection (degraded state, ADR 002).
     */
    fun selections(): Flow<SelectedStroke>
}
```

### Pure helpers it composes (must be pure — `:core:selection`, 100% gate)

```kotlin
object Selection {
    /** index = floor(((Σ W[s]·signal[s]) + ditherIdx) mod 1 · bankSize). (ADR 002) */
    fun mapIndex(snapshot: SignalSnapshot, preset: DrawingPreset, bankSize: Int, ditherIdx: Double): Int

    /** placement[p] = clamp(base[p] + Σ M[p,s]·signal[s] + dither_p, min, max). (ADR 002) */
    fun mapPlacement(snapshot: SignalSnapshot, preset: DrawingPreset, dither: (PlacementId) -> Double): Map<PlacementId, Double>
}

object Timing {
    /** interval = clamp(T_max − a·(T_max−T_min), T_min, T_max) + jitter. (ADR 004) */
    fun generationInterval(activity: ActivityLevel, preset: DrawingPreset, jitter: Duration): Duration
}

/**
 * Pure state machine over the Activity Level stream that detects Drawing
 * completion: a sustained sub-A_quiet stretch reaching T_quiet, OR reaching
 * maxStrokesPerDrawing, completes the current Drawing (ADR 004).
 */
class DrawingBoundary(preset: DrawingPreset) {
    /** Feed one frame; returns true iff this frame completes the current Drawing. */
    fun onFrame(activity: ActivityLevel, elapsed: Duration, strokeCount: Int): Boolean
}
```

## Error states

- Empty Stroke Bank (`size == 0`) or invalid Preset → cannot select; fails
  explicitly (F-002).
- No live Signals → fallback selection + surfaced degraded state, not a crash
  (ADR 002).
