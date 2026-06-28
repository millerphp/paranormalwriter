# Contract: SignalInput

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 002](../decisions/002-environmental-stroke-selection.md),
> [ADR 016](../decisions/016-terminology-stroke-and-signal.md)

## Purpose

A source of raw environmental data that contributes one or more normalized
**Signals** to the Signal Snapshot. v1 implementations: Sensor Input
(accelerometer, magnetometer, light) and Ambient Audio Input (RMS, spectral
centroid). Each raw reading is mapped to `[0,1)` by a named per-Signal range and
clamped. Ported near-verbatim from `../ParanormalVoice` (Channel→Signal rename).

## GLOSSARY terms

Signal, Signal Input, Sensor Input, Ambient Audio Input, Signal Snapshot.

## Contract

```kotlin
interface SignalInput {
    /** The SignalIds this input can contribute. */
    val provides: Set<SignalId>

    /** True if this input is currently available (sensor present, permission granted). */
    val isAvailable: Boolean

    /**
     * A Flow of normalized Signal readings. Each emission maps one or more
     * SignalIds to values in [0,1) (already range-mapped and clamped). Emits nothing
     * while [isAvailable] is false.
     */
    fun readings(): Flow<Map<SignalId, Double>>
}
```

## Notes

- Normalization ranges are named constants (F-002); raw→[0,1) mapping is the
  implementation's job, behind this contract.
- The Ambient Audio Input derives its Signals from `MicrophoneCapture`; it does
  **not** store audio (ADR 008).

## Error states

- Unavailable input → `isAvailable == false`, empty stream. Never throws for
  ordinary absence; the `SignalSnapshotProvider` and `StrokeSelector` decide the
  fallback and surface the degraded state.
