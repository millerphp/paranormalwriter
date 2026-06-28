# Feature: F-003 Stroke Composition & Canvas Rendering

> Status: **DRAFT** · Owner: _TBD_ · Last updated: 2026-05-31
>
> Governed by [ADR 005](../decisions/005-stroke-composition-and-rendering.md) and
> [ADR 010](../decisions/010-stroke-bank-as-reference-data.md).

## Summary

Turns Selected Strokes into a visible, accumulating **Drawing**. The **Compositor**
expands each Selected Stroke (Stroke Primitive + placement) into canvas-space
geometry; the **Canvas Renderer** rasterizes the ordered strokes of the current
Drawing into a **Frame Buffer** for the live view and for capture. Pure
computation; abstract marks only — no letterforms.

## Domain Terms Used

Stroke Primitive, Stroke Bank, Selected Stroke, Placement, Compositor, Canvas
Renderer, Canvas, Canvas Width, Canvas Height, Frame Buffer, Drawing, Ink Palette,
Drawing Preset.

## Behavior

1. The **Compositor** resolves a Selected Stroke's `bankIndex` to a Stroke
   Primitive (normalized path in `[0,1]²`, ADR 010) and applies its placement:
   scale, rotate, then translate into Canvas space, producing concrete points; it
   carries the ink (width, opacity, hue from the Ink Palette).
2. The **Canvas Renderer** draws a Drawing's Selected Strokes onto a reused Frame
   Buffer (`CANVAS_WIDTH × CANVAS_HEIGHT` ARGB Pixels) **in selection order**,
   each as an anti-aliased poly-line of its width/ink over the prior strokes.
3. `CanvasRenderer.render(drawing, out)` is **pure and deterministic** given its
   inputs; it references no Android graphics class.
4. **Live view:** as strokes are selected (F-002), the accumulating Drawing is
   rendered and shown via the presentation adapter (ADR 008); it may update
   incrementally (latest stroke over the prior buffer).
5. **Capture render:** on Drawing completion (F-002 boundary), a full deterministic
   redraw of all the Drawing's strokes produces the Frame Buffer encoded into a
   Capture (F-004).
6. Strokes are **abstract** (lines/arcs/loops/curves); the engine never attempts
   letterforms (ADR 005). Visual styling is Preset data (F-006).
7. Output is always valid: every Pixel channel is clamped to `0..255`; a degenerate
   primitive or empty Drawing yields a valid (blank) buffer; never NaN/garbage.

## Interfaces Touched

`StrokeBank` (`primitiveAt`), `CanvasRenderer`, `DrawingPreset` (dimensions,
palette). `Compositor` geometry and `CanvasRenderer.render` must be **pure**.
A thin Bitmap presentation adapter (ADR 008) is the only framework-bound piece.

## Error States

- Out-of-range `bankIndex` → fail explicitly (selection guarantees valid indices,
  F-002; the renderer asserts rather than drawing garbage).
- None at the pure-contract level otherwise; the renderer is total.

## Testable Properties (per ADR 005)

1. **Bounded output** — all Pixel channels in `0..255` for any placement values.
2. **No NaN/garbage** — degenerate primitive / empty Drawing → valid buffer.
3. **Determinism** — same Drawing (strokes + placements) → byte-identical buffer.
4. **Order sensitivity** — strokes paint in selection order (later over earlier),
   asserted positionally.
5. **Ink presence** — rendered Pixels draw from the Preset's Ink Palette.
6. **Placement correctness** — a stroke's composited points land at the expected
   Canvas positions for a given placement (translate/scale/rotate check).

## Out of Scope

- Choosing which stroke / placement (F-002). Encoding/saving the buffer (F-004,
  ADR 008). Stroke Bank generation (ADR 015). Concrete look (F-006).

## Open Questions

- [ ] **Incremental vs full live redraw** performance trade-off as a Drawing grows
      toward `MAX_STROKES_PER_DRAWING`; validate on device at M3.
