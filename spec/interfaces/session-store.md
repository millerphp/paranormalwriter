# Contract: SessionStore

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 003](../decisions/003-session-persistence-model.md),
> [ADR 014](../decisions/014-persistence-engine.md)

## Purpose

Persists and reads **Sessions** and their **Marks**. Owns the Session lifecycle
records and the time-base origin; cascades deletion to a Session's Strokes,
Captures (and image files), and Marks. Ported near-verbatim from
`../ParanormalVoice` (Session + Mark tables reuse).

## GLOSSARY terms

Session, Mark, Investigator.

## Contract

```kotlin
interface SessionStore {
    /** Creates an active Session with the time-base origin [startedAt]. */
    suspend fun create(startedAt: Instant): Session

    /** Finalizes a Session: records [endedAt] and the final [drawingCount]. */
    suspend fun finalize(session: SessionId, endedAt: Instant, drawingCount: Int)

    /** All Sessions, most-recent first (for the session list). */
    suspend fun list(): List<Session>

    /** Deletes a Session and cascades to its Strokes, Captures (+ files), Marks. */
    suspend fun delete(session: SessionId)

    // Marks (F-005)
    suspend fun addMark(session: SessionId, mark: Mark)
    suspend fun marksOf(session: SessionId): List<Mark>
    suspend fun deleteMark(session: SessionId, mark: MarkId)
}
```

## Notes

- Backed by Room (ADR 014); `Instant`/`Duration` ↔ `Long` conversion at this
  boundary. Cascade delete coordinates with `CaptureStore`/`StrokeLogStore`.

## Error states

- Unknown session → empty/`null` results; finalize/delete on unknown id is a no-op,
  not a crash.
