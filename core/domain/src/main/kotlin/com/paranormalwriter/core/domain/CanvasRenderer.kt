package com.paranormalwriter.core.domain

/**
 * Rasterizes a [Drawing] — its ordered Selected Strokes — into a [FrameBuffer]
 * (GLOSSARY: Canvas Renderer; ADR 005). Pure, deterministic; depends on no Android
 * graphics class. Analog of `../ParanormalImage`'s Pixel-gram Renderer.
 */
interface CanvasRenderer {
    /** The Canvas dimensions this renderer fills (from the Drawing Preset). */
    val canvasSize: CanvasSize

    /**
     * Fills [out] with the rasterized [drawing]: each Selected Stroke resolved via
     * the Stroke Bank, composited by its placement, painted in selection order over
     * the prior strokes. Channels clamped to 0..255; never NaN/garbage. Returns the
     * number of Pixels written (== `canvasSize.width * canvasSize.height`).
     */
    fun render(drawing: Drawing, out: FrameBuffer): Int
}
