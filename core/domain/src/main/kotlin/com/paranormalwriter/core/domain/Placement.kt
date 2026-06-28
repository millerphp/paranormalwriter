package com.paranormalwriter.core.domain

/**
 * The mappable attributes of a Selected Stroke (GLOSSARY: Placement). These
 * modulate the **pen's shape and flow**, not an absolute position — the Canvas
 * Renderer links strokes into a writing path (ADR 018).
 */
enum class PlacementId {
    ADVANCE, // 0..1 → extra kerning gap after the stroke (pen step)
    DRIFT, // 0..1 → vertical wobble around the baseline (0.5 = on baseline)
    SIZE, // fraction of the canvas min-dimension the stroke spans
    LEAN, // 0..1 → handwriting slant (0.5 = upright)
    WIDTH, // stroke width in px
    OPACITY, // 0..1
    HUE, // 0..1 → indexes the Ink Palette
}

/** A colour stop in the Ink Palette (GLOSSARY: Ink Palette). */
data class PaletteStop(val position: Double, val argb: Int) {
    init { require(position in 0.0..1.0) { "palette stop position must be in [0,1]: $position" } }
}

/** Inclusive-min / inclusive-max range for one placement attribute (named config). */
data class PlacementRange(val min: Double, val max: Double) {
    init { require(min <= max) { "PlacementRange min must be <= max: $min > $max" } }
}

/** The fixed pixel dimensions of the Canvas (GLOSSARY: Canvas Width / Height). */
data class CanvasSize(val width: Int, val height: Int) {
    init { require(width > 0 && height > 0) { "canvas dimensions must be positive: ${width}x$height" } }
}
