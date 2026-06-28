# 014 — Persistence Engine: Room

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

ADR 003 defines *what* persists (Sessions, the Stroke Log, the Capture Log of
Drawings, Marks). This ADR decides the storage engine. The data is relational
(Sessions own ordered Strokes and Captures, plus Marks), queried by Session and
ordered by time-base offset, and must survive process death. The suite uses Room.

## Decision

- **Room** (`2.6.1`, KSP) is the persistence engine, in `:data:persistence`.
- **Entities** (shapes in `/spec/interfaces/data-models.md`):
  - `SessionEntity` — id, `startedAtEpochMillis`, `endedAtEpochMillis?`,
    `drawingCount`.
  - `StrokeEntity` — id, sessionId (FK), `drawingIndex`, `bankIndex`, placement
    columns (`x, y, scale, rotation, width, opacity, hue`), `offsetNanos`, and
    the readings (serialized Signal Snapshot + Activity Level).
  - `CaptureEntity` — id, sessionId (FK), `drawingIndex`, `imageLocation`,
    `format`, `startOffsetNanos`, `endOffsetNanos`, readings, and composed stroke
    range.
  - `MarkEntity` — id, sessionId (FK), `offsetNanos`, `note?`.
- The **image bytes are not** in the DB — only `imageLocation` locators (ADR 008).
- `RoomSessionStore`, `RoomStrokeLogStore`, `RoomCaptureStore` implement the
  `:core:domain` store contracts; `java.time` ↔ `Long` conversions happen only at
  this boundary (ADR 011). Deleting a Session cascades to its Strokes, Captures
  (and their image files), and Marks.
- **♻️ Reuse:** ported from `../ParanormalVoice`'s `:data:persistence` — Session/
  Mark tables and time conversions reuse verbatim; `RoomTranscriptStore` →
  `RoomStrokeLogStore` (Stroke rows), plus a new `RoomCaptureStore` modeled on
  _Paranormal Image_'s capture store.

## Consequences

- Type-safe queries, migrations, and ordered reads by offset; instrumented DB
  round-trip tests on device, store **logic** tested at the 100% gate via fakes.
- Schema changes are gated (CLAUDE.md "Out of Scope") and require an ADR/F-spec
  update.

## Supersedes / Superseded by

None. What persists: ADR 003. Entity shapes: `/spec/interfaces/data-models.md`.
