# Feature: F-005 Session Review

> Status: **DRAFT** · Owner: _TBD_ · Last updated: 2026-05-31
>
> Governed by [ADR 003](../decisions/003-session-persistence-model.md).

## Summary

Inspect a finalized Session: browse its saved **Drawings** (Captures) as a gallery,
**replay** the Stroke Log stroke-by-stroke, view each Drawing's readings and time
span, create/browse/delete **Marks**, and export the Session.

## Domain Terms Used

Review, Session, Capture, Capture Log, Drawing, Stroke Log, Selected Stroke, Mark,
Signal Snapshot, Activity Level.

## Behavior

1. **Gallery:** list the Session's Captures (completed Drawings) in time order,
   each showing its saved image, time span, and readings at completion.
2. **Replay:** for a selected Drawing, replay its Stroke Log segment
   stroke-by-stroke (using the Canvas Renderer, F-003), so the Investigator sees
   how the picture built up; scrub forward/back over the Drawing's strokes.
3. **Readings:** selecting a Drawing or a stroke shows the Signal Snapshot +
   Activity Level that produced it, and its offset on the Session time base.
4. **Marks:** create a Mark at the current moment; browse and delete Marks. Marks
   align to the nearest stroke/Drawing on the shared time base.
5. **Missing/corrupt image:** if a Capture's image file is missing or undecodable,
   surface it explicitly and keep the rest reviewable; the Drawing can still be
   re-rendered from its Stroke Log segment as a fallback.
6. **Export/share (resolved format):** export a Session via `FileProvider` as a
   bundle containing: (a) the **Drawing PNGs** (one per Capture); (b) a **JSON** of
   the Stroke Log — per stroke its `bankIndex`, placement, `drawingIndex`, offset,
   and readings (Signal Snapshot + Activity Level) — plus the Capture metadata and
   the Marks; and (c) a human-readable **text summary** (session start/stop,
   duration, drawing count, mark list). The JSON is complete enough to re-render
   and replay the Session later. Shareable to other apps (including, incidentally,
   suite siblings, but with no runtime coupling — ADR 017). Mirrors the siblings'
   text+JSON+media export.

## Interfaces Touched

`SessionStore` (list, marks), `CaptureStore` (list/read Captures),
`StrokeLogStore` (read for replay), `CanvasRenderer` (replay/fallback render), a
Review state assembler + Mark manager, an exporter + share launcher. Review
**logic** (ordering, alignment, mark ops, export assembly, missing-image states)
is testable at the 100% gate; UI via Compose/instrumented tests.

## Error States

- Missing/corrupt image file → surfaced; re-render fallback from Stroke Log;
  rest of the Session remains reviewable.
- Empty Session (no Drawings) → a valid empty Review, not a crash.
- Export I/O failure → surfaced explicitly.

## Testable Properties

0. **Export contents** — the bundle contains the Drawing PNGs, the Stroke-Log+Marks
   JSON, and the text summary (behavior #6).
1. **Ordering** — Captures and strokes present in time-base order.
2. **Alignment** — a Mark aligns to the correct nearest stroke/Drawing.
3. **Mark ops** — create/list/delete behave; deletes persist.
4. **Replay fidelity** — replaying a Drawing's strokes reproduces its Capture
   image deterministically (F-003 determinism).
5. **Missing-image** — a missing file is reported and the fallback renders.
6. **Export assembly** — the export bundle contains the agreed artifacts.

## Out of Scope

- Producing strokes/Captures (F-002/F-003/F-004). Editing a finalized Session
  beyond adding/removing Marks.

## Open Questions

- [x] **Export format** — _resolved:_ Drawing PNGs + Stroke-Log/Marks JSON +
      text summary (behavior #6). To be implemented at M8.
