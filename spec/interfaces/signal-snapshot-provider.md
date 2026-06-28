# Contract: SignalSnapshotProvider

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 002](../decisions/002-environmental-stroke-selection.md),
> [ADR 004](../decisions/004-activity-driven-timing-and-drawing-boundary.md)

## Purpose

Aggregates all active `SignalInput`s into the current **Signal Snapshot** and a
smoothed **Activity Level**. The single source the `StrokeSelector` reads from for
both selection/placement (Snapshot) and timing/boundary (Activity Level). Ported
near-verbatim from `../ParanormalVoice`.

## GLOSSARY terms

Signal Snapshot, Activity Level, Signal Input.

## Contract

```kotlin
interface SignalSnapshotProvider {
    /** The current normalized Signal Snapshot (the "state of the room"). */
    fun currentSnapshot(): SignalSnapshot

    /** The current smoothed Activity Level in [0,1) over the configured window. */
    fun activityLevel(): ActivityLevel

    /** True if at least one Signal Input is available and contributing. */
    val hasLiveSignals: Boolean
}
```

## Notes

- The Activity Level window/smoothing is a named constant (F-002/F-006); the
  Activity calculation is pure and testable.
- When `hasLiveSignals` is false, `currentSnapshot()` returns an empty/near-empty
  map and `activityLevel()` ≈ 0; the `StrokeSelector` then uses the Entropy Source
  fallback and surfaces the degraded state (F-002).

## Error states

- No live Signals → degraded state exposed via `hasLiveSignals == false`; never
  throws.
