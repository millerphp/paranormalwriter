# 003 — Session Persistence: Stroke Log + Capture Log of Drawings

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

A Session must be reviewable after it ends, and the Investigator wants both
**stroke-by-stroke replay** and the **saved pictures**. The Session produces a
stream of Selected Strokes (like Voice's Transcript of Words) *and* a series of
completed Drawings saved as images (like Image's Captures). So persistence mirrors
**both** siblings: a vector log plus saved raster images.

## Decision

A Session persists, all sharing the Session **time base** (offsets from
`Session.startedAt`):

1. **Stroke Log** — an ordered, timestamped sequence of every **Selected Stroke**.
   Each entry holds the **Stroke Bank index**, the **placement** (x, y, scale,
   rotation, width, opacity, hue), the **Drawing index** it belongs to, its
   **offset** on the time base, and the **readings** (Signal Snapshot + Activity
   Level) that produced it. This is the vector source of truth and enables
   stroke-by-stroke Review replay. (Analog of Voice's Transcript.)
2. **Capture Log** — an ordered, timestamped sequence of **Captures**, one per
   **completed Drawing**. Each **Capture** is the **saved rendered Drawing image**
   (a PNG on disk; format per ADR 008), its **time span** (start/end offsets), the
   **readings** at completion, and the range of Stroke Log entries it composed.
   (Analog of Image's Capture.)
3. **Marks** — investigator annotations at moments on the time base.

**Every Selected Stroke is logged and every completed (non-empty) Drawing is
saved — the app never thins, samples, drops, or overwrites history** (ADR 004
bounds only *how often* a stroke is selected and *how large* one Drawing grows).
Image **bytes** live on disk; the `CaptureStore` (Room, ADR 014) holds Capture
metadata, readings, and the image-file locator — not the pixels. The `StrokeLogStore`
(Room) holds the vector Stroke rows.

## Consequences

- Review offers two views over one Session: a **gallery** of saved Drawings
  (Captures) and a **replay** of the Stroke Log; Marks render on the shared
  timeline (F-005).
- Because each Capture and each Stroke row stores its own readings, every artifact
  is independently interpretable.
- Storage grows monotonically with Session length, Generation Rate, and the number
  of Drawings. This is an accepted product property; footprint levers are the
  Generation Rate floor `T_min` (ADR 004) and the per-image encoding/dimensions
  (ADR 008, F-006). Long Sessions are the footprint reality and are surfaced to the
  Investigator (M8), never silently mitigated by dropping history.
- The persistence engine and schema are decided in ADR 014; the entity shapes are
  defined in `/spec/interfaces/data-models.md`.

## Supersedes / Superseded by

None. Image encoding/capture: ADR 008. Engine: ADR 014. Drawing boundary: ADR 004.
