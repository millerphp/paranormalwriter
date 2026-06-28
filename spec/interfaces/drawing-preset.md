# Contract: DrawingPreset

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 006](../decisions/006-single-default-drawing-preset.md)

## Purpose

A named, complete, validated configuration of the output: Canvas dimensions, Ink
Palette, the Selection Matrix (index-pull weighting), per-placement bases/ranges
and the Placement Matrix, Generation Rate bounds, and the Drawing Boundary
constants. v1 ships exactly one read-only **Default Preset**. Analog of the
sibling apps' Render/Synthesis Preset.

## GLOSSARY terms

Drawing Preset, Ink Palette, Selection Matrix, Placement Matrix, Canvas Width,
Canvas Height, Generation Rate, Activity Lull.

## Contract

```kotlin
interface DrawingPreset {
    val canvasSize: CanvasSize
    val inkPalette: List<PaletteStop>                       // non-empty, ordered by position

    /** Per-Signal weight on the Stroke Bank index pull (Selection Matrix W, ADR 002). */
    fun indexWeight(signal: SignalId): Double
    val indexDither: Double                                 // ε_idx ≥ 0

    /** Placement config per attribute. */
    fun base(p: PlacementId): Double
    fun range(p: PlacementId): PlacementRange
    fun placementWeight(p: PlacementId, signal: SignalId): Double   // Placement Matrix M[p,s]
    val placementDither: Double                             // ε_place ≥ 0

    /** Generation Rate bounds and jitter (ADR 004). */
    val minInterval: Duration                               // T_min > 0
    val maxInterval: Duration                               // T_max >= T_min
    val rateJitter: Duration                                // >= 0

    /** Drawing Boundary (Activity Lull) constants (ADR 004). */
    val quietThreshold: Double                              // A_quiet in [0,1)
    val quietDwell: Duration                                // T_quiet > 0
    val maxStrokesPerDrawing: Int                           // >= 1

    /** Activity Level smoothing window. */
    val activityWindow: Duration                            // > 0
}
```

## Invariants (F-006; tested at the 100% gate)

- `canvasSize` positive; `inkPalette` non-empty.
- For every `PlacementId`: `range.min <= base <= range.max`.
- `indexDither >= 0`, `placementDither >= 0`.
- `0 < minInterval <= maxInterval`; `rateJitter >= 0`.
- `0 <= quietThreshold < 1`; `quietDwell > 0`; `maxStrokesPerDrawing >= 1`;
  `activityWindow > 0`.

## Error states

- A Preset violating any invariant is **rejected at load** (explicit failure,
  ADR 006); the app does not run with malformed config.
