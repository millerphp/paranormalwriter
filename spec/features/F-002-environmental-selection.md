# Feature: F-002 Environmental Stroke Selection, Placement & Timing

> Status: **DRAFT** · Owner: _TBD_ · Last updated: 2026-05-31
>
> Governed by [ADR 002](../decisions/002-environmental-stroke-selection.md) and
> [ADR 004](../decisions/004-activity-driven-timing-and-drawing-boundary.md).

## Summary

The core ITC behavior: the room **selects** and **places** each Stroke. The Signal
Snapshot drives an **index pull** into the Stroke Bank (which abstract stroke —
Voice-style) and a continuous **placement** mapping (where/how — Image-style); the
**Activity Level** sets the **Generation Rate** (how often) and, via the **Activity
Lull**, the **Drawing Boundary** (when a picture ends).

## Domain Terms Used

Signal, Signal Snapshot, Activity Level, Signal Input, Sensor Input, Ambient Audio
Input, Entropy Source, Stroke Bank, Drawing Preset, Stroke Selection, Stroke
Selector, Selected Stroke, Placement, Generation Frame, Generation Rate, Activity
Lull, Drawing.

## Behavior

1. While a Session is active, each Signal Input contributes one or more Signals,
   each normalized to `[0,1)`; together they form the current Signal Snapshot.
2. **Index pull (which stroke):**
   `index = floor(((Σ_s W[s]·signal[s]) + dither_idx) mod 1 · bankSize)`, where
   `W` is the Preset's Selection Matrix and `dither_idx ≤ ε_idx` from the Entropy
   Source (ADR 002). The resulting index resolves to a Stroke Primitive.
3. **Placement (shape & flow, not absolute position — ADR 018):** for each
   attribute `p ∈ {ADVANCE, DRIFT, SIZE, LEAN, WIDTH, OPACITY, HUE}`,
   `value = clamp(base[p] + Σ_s M[p,s]·signal[s] + dither_p, min[p], max[p])` —
   bases/ranges/`M` from the Preset; `dither_p ≤ ε_place` (ADR 002). Always clamped.
   These modulate how the **Pen** writes each mark; the Canvas position is decided
   by the Pen's writing-path layout (links strokes, advances along a baseline,
   wraps lines — ADR 018), so the writing never gets stuck in one place.
4. The Selected Stroke (primitive index + placement) is appended to the current
   Drawing and the Stroke Log (F-004).
5. **Timing (how often):** the Activity Level `a` sets the Generation Rate —
   `generationInterval = clamp(T_max − a·(T_max − T_min), T_min, T_max) + jitter`
   (ADR 004). `T_min` floors Stroke Log growth.
6. **Drawing Boundary (when a picture ends):** an **Activity Lull** — `a` below
   `A_quiet` continuously for `T_quiet` — completes the current non-empty Drawing
   (saved per F-004) and starts a blank one. A safety cap
   `MAX_STROKES_PER_DRAWING` force-completes a never-quiet Drawing. Empty Drawings
   are never saved (ADR 004).
7. The Stroke Selector depends only on `SignalSnapshotProvider`, `EntropySource`,
   `StrokeBank` (its `size`), and `DrawingPreset` — never on concrete sensors or
   graphics classes.
8. **No-signal fallback:** with no Signal Inputs available, index and placement
   are driven by the Entropy Source's bounded uniform fallback, and the degraded
   "no environmental input" state is surfaced explicitly (ADR 002).

## Interfaces Touched

`SignalSnapshotProvider`, `SignalInput`, `MicrophoneCapture`, `EntropySource`,
`StrokeBank`, `DrawingPreset`, `StrokeSelector`. The `Selection.mapIndex`,
`Selection.mapPlacement`, `Timing.generationInterval`, and `DrawingBoundary` (lull
state machine) functions must be **pure** for testability.

## Error States

- Microphone/sensor permission denied → fall back per behavior #8 and surface the
  degraded state; never silently pretend the room is driving.
- Invalid/empty Drawing Preset or empty Stroke Bank → selection cannot proceed;
  fail explicitly.

## Testable Properties (per ADR 002/004)

1. **Determinism** — same `(snapshot, preset, bankSize, dither, seed)` → same
   Selected Stroke and same interval.
2. **Index coverage** — across the full Signal range, the pulled index spans
   `[0, bankSize)`.
3. **Monotonic placement** — increasing a Signal with a positive Placement Matrix
   weight moves the targeted attribute monotonically.
4. **Bounded placement** — every attribute is always within `[min,max]`.
5. **No-lock** — under a constant Snapshot, dither keeps index/placement varying
   within a bounded neighbourhood.
6. **Timing monotonicity** — higher `a` → shorter-or-equal `generationInterval`,
   within bounds.
7. **Lull detection** — a sustained sub-`A_quiet` stretch reaching `T_quiet`
   triggers exactly one Drawing completion; activity returning resets the dwell.
8. **Cap enforcement** — a never-quiet room completes a Drawing at
   `MAX_STROKES_PER_DRAWING`.

## Out of Scope

- Expanding/rendering the selected strokes into pixels (F-003); persistence
  (F-004). Concrete tuning constants live in F-006.

## Open Questions

- [ ] **Tuning values:** the Selection Matrix `W`, Placement Matrix `M`, ranges,
      `ε_idx`/`ε_place`, `T_min`/`T_max`, jitter, `A_quiet`, `T_quiet`,
      `MAX_STROKES_PER_DRAWING`, and the Activity window/smoothing. Algorithm is
      fixed (ADR 002/004); concrete named constants pinned here and in F-006 at M2.
