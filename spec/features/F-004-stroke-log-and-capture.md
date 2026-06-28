# Feature: F-004 Stroke Log & Capture of Drawings

> Status: **DRAFT** · Owner: _TBD_ · Last updated: 2026-05-31
>
> Governed by [ADR 003](../decisions/003-session-persistence-model.md) and
> [ADR 008](../decisions/008-canvas-output-and-capture-encoding.md).

## Summary

Persists what the Session produced: a **Stroke Log** of every Selected Stroke
(vector source of truth, for replay) and a **Capture Log** of every completed
**Drawing** saved as a PNG image with its readings. Both share the Session time
base. Nothing is thinned or dropped.

## Domain Terms Used

Stroke Log, Selected Stroke, Drawing, Capture, Capture Log, Capture Writer, Frame
Buffer, Signal Snapshot, Activity Level, Mark, Session.

## Behavior

1. **Stroke Log:** each Selected Stroke (F-002) is appended live with its
   `bankIndex`, placement, `drawingIndex`, offset on the time base, and readings
   (Signal Snapshot + Activity Level). Append-only; ordered by offset (ADR 003).
2. **Capture on completion:** when a Drawing completes (F-002 boundary, or Session
   stop), the **Capture Writer** asks the Canvas Renderer for a full redraw
   (F-003), encodes the Frame Buffer to a **PNG** file (ADR 008), and assembles a
   **Capture**: image-file locator, format, `startOffset`/`endOffset` (the
   Drawing's time span), readings at completion, and the composed stroke range.
3. The Capture is appended to the Capture Log; `Session.drawingCount` increments.
4. **Every** completed non-empty Drawing is saved and **every** Selected Stroke is
   logged — the app never thins, samples, drops, or overwrites history (ADR 003).
   Empty Drawings produce no Capture.
5. Image **bytes** live in app-private storage; the stores hold locators +
   metadata (ADR 014). Deleting a Session cascades to its Strokes, Captures (and
   image files), and Marks.
6. **Outcome is explicit:** the Capture Writer returns `Saved(Capture)` or
   `Absent(STORAGE_UNAVAILABLE | ENCODER_ERROR)`; no partial files. An `Absent`
   does **not** stop the Session — selection continues and the next Drawing is
   attempted; the failure is surfaced (ADR 008).
7. All offsets are on the Session time base (`java.time`, ADR 011); conversion to
   `Long` happens only at the Room boundary (ADR 014).

## Interfaces Touched

`StrokeLogStore` (append, read by session/drawing), `CaptureWriter` (encode +
assemble), `CaptureStore` (persist/list/delete Captures), `SessionStore`
(finalize, cascade). Store **logic** is testable via fakes at the 100% gate;
real Room + file I/O via instrumented tests.

## Error States

- `STORAGE_UNAVAILABLE` (no space / no writable dir) → `Absent`; surfaced; Session
  continues.
- `ENCODER_ERROR` (PNG encode failed) → `Absent`; surfaced; Session continues.
- Unknown session/drawing on read → explicit empty/`null` result, not a crash.

## Testable Properties

1. **Append ordering** — Stroke Log and Capture Log read back in offset order.
2. **Grouping** — Strokes carry the correct `drawingIndex`; a Capture's composed
   stroke range matches its Drawing's strokes.
3. **No empty Captures** — a zero-stroke Drawing yields no Capture.
4. **Readings round-trip** — Signal Snapshot + Activity Level persist and reload
   verbatim.
5. **Cascade delete** — deleting a Session removes its Strokes, Captures, image
   files, and Marks.
6. **Failure isolation** — an `Absent` Capture leaves the Stroke Log intact and
   the Session running.

## Out of Scope

- Selecting/placing strokes (F-002); rendering (F-003); reviewing/exporting
  (F-005). Capture cadence is governed by the Drawing Boundary (F-002/ADR 004).

## Open Questions

- [ ] **Footprint surfacing:** long Sessions grow storage monotonically (ADR 003);
      how is cumulative usage shown to the Investigator (M8)? PNG dimensions
      (`CANVAS_WIDTH/HEIGHT`) and compression are the only per-image levers (F-006).
