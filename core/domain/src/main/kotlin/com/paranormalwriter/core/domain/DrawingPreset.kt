package com.paranormalwriter.core.domain

import kotlin.time.Duration

/**
 * A named, complete, validated configuration of the output (GLOSSARY: Drawing
 * Preset; ADR 006): Canvas dimensions, Ink Palette, the Selection Matrix
 * (index-pull weighting), per-placement bases/ranges and the Placement Matrix,
 * Generation Rate bounds, and the Drawing Boundary constants. v1 ships exactly one
 * read-only Default Preset.
 */
interface DrawingPreset {
    val canvasSize: CanvasSize
    val inkPalette: List<PaletteStop> // non-empty, ascending position

    /** Per-Signal weight on the Stroke Bank index pull (Selection Matrix W, ADR 002). */
    fun indexWeight(signal: SignalId): Double
    val indexDither: Double // ε_idx ≥ 0

    /** Placement config per attribute (ADR 002). */
    fun base(p: PlacementId): Double
    fun range(p: PlacementId): PlacementRange
    fun placementWeight(p: PlacementId, signal: SignalId): Double // Placement Matrix M[p,s]
    val placementDither: Double // ε_place ≥ 0

    /** Generation Rate bounds and jitter (ADR 004). */
    val minInterval: Duration // T_min > 0
    val maxInterval: Duration // T_max ≥ T_min
    val rateJitter: Duration // ≥ 0

    /** Drawing Boundary (Activity Lull) constants (ADR 004). */
    val quietThreshold: Double // A_quiet in [0,1)
    val quietDwell: Duration // T_quiet > 0
    val maxStrokesPerDrawing: Int // ≥ 1

    /** Activity Level smoothing window. */
    val activityWindow: Duration // > 0
}

/**
 * Validates [preset] against the F-006 invariants. Throws [IllegalArgumentException]
 * on any violation (ADR 006: malformed config never runs).
 */
fun DrawingPreset.validate() {
    require(inkPalette.isNotEmpty()) { "ink palette must be non-empty" }
    for (p in PlacementId.entries) {
        val r = range(p)
        require(base(p) in r.min..r.max) { "base($p)=${base(p)} must be within [${r.min}, ${r.max}]" }
    }
    require(indexDither >= 0.0) { "indexDither must be >= 0" }
    require(placementDither >= 0.0) { "placementDither must be >= 0" }
    require(minInterval.isPositive()) { "minInterval must be > 0" }
    require(maxInterval >= minInterval) { "maxInterval must be >= minInterval" }
    require(!rateJitter.isNegative()) { "rateJitter must be >= 0" }
    require(quietThreshold in 0.0..<1.0) { "quietThreshold must be in [0,1)" }
    require(quietDwell.isPositive()) { "quietDwell must be > 0" }
    require(maxStrokesPerDrawing >= 1) { "maxStrokesPerDrawing must be >= 1" }
    require(activityWindow.isPositive()) { "activityWindow must be > 0" }
}
