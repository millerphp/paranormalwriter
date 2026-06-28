# Contract: StrokeLogStore

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 003](../decisions/003-session-persistence-model.md),
> [ADR 014](../decisions/014-persistence-engine.md)

## Purpose

Persists and reads the **Stroke Log** — the append-only, ordered sequence of every
Selected Stroke in a Session (the vector source of truth). Enables stroke-by-stroke
Review replay. Analog of `../ParanormalVoice`'s Transcript store
(`RoomTranscriptStore` → `RoomStrokeLogStore`).

## GLOSSARY terms

Stroke Log, Selected Stroke, Drawing, Session.

## Contract

```kotlin
interface StrokeLogStore {
    /** Appends one Selected Stroke (live, append-only, ordered by offset). */
    suspend fun append(session: SessionId, stroke: SelectedStroke)

    /** The full ordered Stroke Log of a Session (ascending offset). */
    suspend fun strokeLogOf(session: SessionId): StrokeLog

    /** The strokes of a single Drawing within a Session, in selection order. */
    suspend fun strokesOf(session: SessionId, drawingIndex: Int): List<SelectedStroke>
}
```

## Notes

- Backed by Room (ADR 014); `Duration` ↔ `Long` nanos conversion at this boundary.
- Stores the readings (Signal Snapshot + Activity Level) per stroke verbatim
  (ADR 003).

## Error states

- Unknown session → empty `StrokeLog` / empty list, not a crash.
