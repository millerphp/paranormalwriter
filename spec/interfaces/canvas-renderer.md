# Contract: CanvasRenderer

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 005](../decisions/005-stroke-composition-and-rendering.md)

## Purpose

Rasterizes a **Drawing** — its ordered Selected Strokes — into a **Frame Buffer**.
Pure computation: resolves each stroke's primitive (via the `StrokeBank`),
composites it (scale/rotate/translate by its placement), and paints it as an
anti-aliased poly-line of its width/ink, in selection order. Depends on no Android
graphics class. Analog of `../ParanormalImage`'s Pixel-gram Renderer.

## GLOSSARY terms

Canvas Renderer, Compositor, Drawing, Selected Stroke, Stroke Primitive, Frame
Buffer, Canvas Width, Canvas Height, Ink Palette.

## Contract

```kotlin
interface CanvasRenderer {
    /** The Canvas dimensions this renderer fills (from the Drawing Preset). */
    val canvasSize: CanvasSize

    /**
     * Fills [out] with the rasterized [drawing]. Each Selected Stroke is resolved
     * via the StrokeBank, composited by its placement, and painted in selection
     * order over the prior strokes. Pixel channels are clamped to 0..255; never
     * NaN/garbage. No allocation in the hot path ([out] is reused). Returns the
     * number of Pixels written (== canvasSize.width * canvasSize.height).
     */
    fun render(drawing: Drawing, out: FrameBuffer): Int
}
```

## Required behaviour (testable; ADR 005)

- **Bounded output** — every Pixel's channels in `0..255`, any placement values.
- **No NaN/garbage** — a degenerate primitive or an empty Drawing yields a valid
  buffer (blank for empty).
- **Determinism** — same `drawing` → byte-identical Frame Buffer.
- **Order sensitivity** — later strokes paint over earlier ones (asserted
  positionally).
- **Ink presence** — produced Pixels draw from the Preset's Ink Palette.
- **Placement correctness** — a stroke's composited points land at the expected
  Canvas positions for its placement (translate/scale/rotate check).

## Out of scope

- Choosing which stroke / placement — that is the `StrokeSelector`.
- Building a `Bitmap` / displaying — the presentation adapter (ADR 008).
- Encoding/saving — the `CaptureWriter`.

## Error states

- Out-of-range `bankIndex` → asserts (selection guarantees valid indices, F-002);
  otherwise pure and total.
