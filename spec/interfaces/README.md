# Interfaces — Contracts

> Status: **DRAFT** · Last updated: 2026-05-31

Per `CLAUDE.md`, **contracts are specified before implementations** and the domain
depends on abstractions, not concretions (Dependency Inversion). This directory
holds the contracts the features and domain model reference.

Each contract states: purpose, the operations/signatures, inputs/outputs, explicit
error states, and which GLOSSARY terms it deals in. Document the public interface
before any implementing code is written.

Shared value objects and entities the contracts exchange are defined once in
[`data-models.md`](data-models.md).

## Contracts

| Contract | Purpose | Used by |
| --- | --- | --- |
| [`MicrophoneCapture`](microphone-capture.md) | Mic capture feeding the Ambient Audio Input only (Signals; never stored, ADR 008) | F-002 |
| [`SignalInput`](signal-input.md) | Supplies normalized environmental Signals (sensors, audio) | F-002 |
| [`SignalSnapshotProvider`](signal-snapshot-provider.md) | Exposes the current Signal Snapshot + Activity Level | F-002 |
| [`EntropySource`](entropy-source.md) | Supplies bounded dither/jitter, per-Stroke seed, uniform fallback (ADR 002) | F-002 |
| [`StrokeBank`](stroke-bank.md) | O(1) indexed access to abstract Stroke Primitives (ADR 010) | F-002, F-003, F-006 |
| [`DrawingPreset`](drawing-preset.md) | Canvas dims, Ink Palette, Selection/Placement Matrices, ranges, timing, boundary | F-002, F-006 |
| [`StrokeSelector`](stroke-selector.md) | Stroke Selection: Snapshot + Bank + Preset + dither → Selected Stroke; Activity → timing/boundary | F-002 |
| [`CanvasRenderer`](canvas-renderer.md) | Rasterizes a Drawing's Selected Strokes → a Frame Buffer (pure, ADR 005) | F-003 |
| [`CaptureWriter`](capture-writer.md) | Rasterizes + encodes a completed Drawing → image file + readings → a Capture (ADR 008) | F-004 |
| [`StrokeLogStore`](stroke-log-store.md) | Persists/reads the Stroke Log (ordered Selected Strokes + readings) | F-004, F-005 |
| [`CaptureStore`](capture-store.md) | Persists/reads the Capture Log (ordered Drawings as Captures) | F-004, F-005 |
| [`SessionStore`](session-store.md) | Persists/reads Sessions and Marks | F-001, F-005 |

## Dependency direction

```
StrokeSelector ──► SignalSnapshotProvider ──► SignalInput(s) ──► MicrophoneCapture
   │                                           (Sensor / Ambient Audio)
   ├──► EntropySource
   ├──► StrokeBank        (index → Stroke Primitive)
   └──► DrawingPreset

CanvasRenderer ◄── (Session coordinator) ──► CaptureWriter ──► (image file on disk)
(Session coordinator) ──► StrokeLogStore, CaptureStore, SessionStore
```

All arrows point at abstractions; no contract depends on a concrete Android class.
Each contract is narrow (ISP) and single-responsibility (SRP).

> Under the model (ADR 002/004) the `StrokeSelector` reads the *values* in the
> `SignalSnapshot` to pull a Stroke Bank index and to place the stroke, the
> `DrawingPreset` for dims/palette/matrices/ranges/timing/boundary, the
> `StrokeBank` for `size` (and `primitiveAt` at render time), and the
> `EntropySource` for bounded dither, per-Stroke seed material, and the no-signal
> fallback. The `Selection.mapIndex`, `Selection.mapPlacement`,
> `Timing.generationInterval`, and `DrawingBoundary` functions must be pure
> (testable). The `CanvasRenderer.render` function must be pure (ADR 005).
