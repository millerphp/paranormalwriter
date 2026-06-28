# Contract: CaptureStore

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 003](../decisions/003-session-persistence-model.md),
> [ADR 014](../decisions/014-persistence-engine.md)

## Purpose

Persists and reads the **Capture Log** — the ordered Captures (completed Drawings)
of a Session — holding each Capture's image-file locator, readings, time span, and
metadata (not the pixels). Analog of `../ParanormalImage`'s capture store.

## GLOSSARY terms

Capture, Capture Log, Drawing, Session.

## Contract

```kotlin
interface CaptureStore {
    /** Records a Capture (after the image file is written, F-004). */
    suspend fun add(session: SessionId, capture: Capture)

    /** The full ordered Capture Log of a Session (ascending startOffset). */
    suspend fun captureLogOf(session: SessionId): CaptureLog

    /** A single Capture by id, or null if unknown. */
    suspend fun capture(session: SessionId, capture: CaptureId): Capture?

    /** Deletes a Session's Captures and their backing image files (cascade). */
    suspend fun deleteForSession(session: SessionId)
}
```

## Notes

- Backed by Room (ADR 014); image **bytes** live on disk at `imageLocation`
  (ADR 008). Deleting Captures also removes their image files.
- `Duration` ↔ `Long` nanos conversion happens at this boundary only.

## Error states

- Unknown session/capture → empty log / `null`, not a crash.
- A missing image file at read time is surfaced by Review (F-005), which can
  re-render from the Stroke Log; the store returns the metadata regardless.
