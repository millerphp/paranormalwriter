package com.paranormalwriter.core.domain

import kotlin.time.Duration

@JvmInline
value class StrokeId(val value: String)

/**
 * One mark added to the current Drawing (GLOSSARY: Selected Stroke). A Stroke Bank
 * index plus its placement, plus the readings + offset that produced it — the
 * output of one Generation Frame (ADR 002).
 */
data class SelectedStroke(
    val id: StrokeId,
    val offset: Duration,
    val drawingIndex: Int,
    val bankIndex: Int,
    val placement: Map<PlacementId, Double>,
    val signals: Map<SignalId, Double>,
    val activityLevel: ActivityLevel,
) {
    init {
        require(PlacementId.entries.all { it in placement }) { "every PlacementId must be present in placement" }
        require(bankIndex >= 0) { "bankIndex must be non-negative: $bankIndex" }
        require(drawingIndex >= 0) { "drawingIndex must be non-negative: $drawingIndex" }
    }

    /** The mapped value of placement attribute [p] (guaranteed present). */
    fun place(p: PlacementId): Double = placement.getValue(p)
}

/**
 * The ordered Selected Strokes of one picture (GLOSSARY: Drawing), handed to the
 * Canvas Renderer. Delimited by Activity Lulls (ADR 004).
 */
data class Drawing(
    val index: Int,
    val strokes: List<SelectedStroke>, // in selection order
) {
    init { require(index >= 0) { "drawing index must be non-negative: $index" } }
}
