# 008 — Canvas Output via Compose; Captures = Rendered Drawings (PNG)

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

The accumulating Drawing must be shown live, and each completed Drawing must be
saved as an image with its readings (ADR 003). The rendering core is pure and
produces a `FrameBuffer` (ADR 005); this ADR decides how that buffer reaches the
screen and disk, and the saved format.

## Decision

- **Display.** A thin **presentation adapter** converts a `FrameBuffer` (ARGB
  `IntArray`) into an Android `Bitmap` / Compose `ImageBitmap` for the live view.
  The pure core never references `Bitmap`. The live view may update incrementally
  as strokes are added.
- **Capture.** On Drawing completion (ADR 004), the **Capture Writer** asks the
  Canvas Renderer for a full deterministic redraw of the Drawing into a
  `FrameBuffer`, encodes it to a **PNG** file via `Bitmap.compress`, and assembles
  a **Capture** (image-file locator + time span + readings + composed stroke
  range). **PNG** is chosen for crisp lossless line art (strokes are hard-edged
  marks, not photographs).
- **Outcome is explicit.** The writer returns `Saved(Capture)` or
  `Absent(reason)` — `STORAGE_UNAVAILABLE` or `ENCODER_ERROR` — and never writes a
  partial file. A failed Capture surfaces the reason and **does not stop the
  Session**: stroke selection continues and the next Drawing is attempted.
- **Microphone is never stored.** The mic is a Signal source only (Ambient Audio
  Input); no audio is written to any Capture or log (consistent with the suite).
- **Storage.** Image files live in app-private storage; the `CaptureStore` (Room,
  ADR 014) holds locators + metadata. Export/share is via `FileProvider` (F-005).

## Consequences

- Only the presentation adapter and the encode step are framework-bound and need
  instrumented tests; the renderer stays pure at the 100% gate.
- PNG keeps abstract line art crisp; per-Drawing footprint is bounded by
  `CANVAS_WIDTH × CANVAS_HEIGHT` and PNG compression (F-006), and the number of
  Drawings is bounded by the Activity-Lull cadence (ADR 004).
- All capture failure modes are explicit (no silent failures), satisfying the
  CLAUDE.md error-state rule.

## Supersedes / Superseded by

None. Rendering: ADR 005. Persistence model: ADR 003. Engine: ADR 014.
