# 005 — Stroke Composition & Canvas Rendering (Pure, Abstract Strokes)

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

Selected Strokes (ADR 002) must be combined into a **Drawing** and shown/saved as
an image. The marks must be **abstract** — the Investigator decided strokes are
automatic/spirit-drawing marks, **not letterforms** — and the rendering must be
generated purely (no bundled artwork, no touch input), cheaply, and continuously.
As with the sibling apps, the geometry/rasterization is pushed into pure Kotlin so
it reaches the 100% coverage gate; only the on-screen `Bitmap` adapter is
framework-bound (ADR 008).

## Decision

### Two pure components (single responsibility each)

1. **Compositor** — expands one **Selected Stroke** into canvas-space geometry: it
   takes the Stroke Primitive (a normalized path in `[0,1]²` from the Stroke Bank,
   ADR 010) and applies the Selected Stroke's **placement** (translate by
   `(x, y)`, scale, rotate) to produce concrete Canvas points, plus its ink
   (width, opacity, hue).
2. **Canvas Renderer** — rasterizes a Drawing: it draws the **ordered** list of
   composited Strokes onto a reused **Frame Buffer** (`Canvas Width × Canvas
   Height` ARGB Pixels), each stroke as an anti-aliased poly-line of its width and
   ink, painted in selection order over the prior strokes. Pure, deterministic,
   allocation-free in the hot path; depends on no Android graphics class.

`CanvasRenderer.render(drawing, out)` is deterministic given its inputs.

### Abstract strokes only

Stroke Primitives are abstract paths (lines, arcs, S-curves, loops, zigzags,
spirals). There is **no glyph/alphabet bank** and **no attempt to form
letters** — the "writing" is emergent and interpreted by the Investigator
(automatic-drawing pareidolia).

### Canvas format

The Frame Buffer is `Canvas Width × Canvas Height` 32-bit ARGB Pixels at named
dimensions (`CANVAS_WIDTH`, `CANVAS_HEIGHT` — pinned in F-006), chosen to render
in real time on `minSdk 26` hardware as strokes accumulate.

### Pure core, thin presentation adapter

The composition + rasterization math is pure Kotlin in `:core:composition`,
unit-testable on the JVM (bounded channel values, expected ink presence,
determinism, positional checks, no NaN). A thin **presentation adapter** (ADR 008)
turns a `FrameBuffer` into an Android `Bitmap`/Compose `ImageBitmap`; the pure
core never references `Bitmap`.

## Consequences

- Engine is testable as pure functions; only the `Bitmap` adapter needs
  instrumented tests.
- Real-time constraint: rendering the accumulated Drawing must stay cheap as
  stroke count grows toward `MAX_STROKES_PER_DRAWING` (ADR 004). The live view may
  render incrementally (last stroke over the prior buffer); the Capture render is
  a full deterministic redraw. A performance check is part of M3/M8.
- Visual quality (stroke styling, anti-aliasing, ink) is a tuning concern in the
  Default Preset (F-006); the engine is fixed, the look is data.
- Per-channel clamping in the ink/raster stage guarantees valid colour output
  regardless of placement values (pairs with ADR 002's clamping).

## Supersedes / Superseded by

None. Stroke source: ADR 010. Output/encoding: ADR 008. Look data: ADR 006/F-006.
