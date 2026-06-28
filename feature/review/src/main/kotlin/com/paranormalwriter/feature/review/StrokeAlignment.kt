package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.SelectedStroke
import kotlin.time.Duration

/**
 * Aligns a position on the Session **time base** (ADR 008) to a Selected Stroke
 * (F-005 behavior 2/4): which stroke is "active" while scrubbing, and which stroke
 * a Mark falls nearest to. A stroke becomes active at its [SelectedStroke.offset]
 * and stays active until the next stroke's offset.
 *
 * Pure and deterministic over the already-ordered Stroke Log (ascending offset) —
 * no Android dependency, gated to 100%.
 */
object StrokeAlignment {

    /** Index returned when no stroke is active (before the first, or empty). */
    const val NONE: Int = -1

    /**
     * The index into [strokes] that is active at [position], or `null` when none
     * is (the [position] precedes the first stroke, or the list is empty). Strokes
     * are assumed ordered by offset ascending; the active one is the last whose
     * offset is `<= position`.
     */
    fun currentStrokeIndexAt(position: Duration, strokes: List<SelectedStroke>): Int? {
        var active: Int? = null
        for ((index, stroke) in strokes.withIndex()) {
            if (stroke.offset <= position) {
                active = index
            } else {
                break
            }
        }
        return active
    }

    /**
     * Like [currentStrokeIndexAt] but returns [NONE] instead of `null` for the
     * "no active stroke" case — a convenience for callers (e.g. Compose state)
     * that prefer a non-null sentinel.
     */
    fun currentStrokeIndexOrNone(position: Duration, strokes: List<SelectedStroke>): Int =
        currentStrokeIndexAt(position, strokes) ?: NONE

    /**
     * The index into [strokes] of the stroke **nearest** [position] on the time
     * base (F-005: a Mark aligns to the nearest stroke), or `null` when [strokes]
     * is empty. Ties (a position exactly between two strokes) resolve to the
     * **earlier** stroke. Strokes are assumed ordered by offset ascending.
     */
    fun nearestStrokeIndexTo(position: Duration, strokes: List<SelectedStroke>): Int? {
        if (strokes.isEmpty()) return null
        var bestIndex = 0
        var bestDistance = absDistance(position, strokes[0].offset)
        for (index in 1 until strokes.size) {
            val distance = absDistance(position, strokes[index].offset)
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = index
            }
        }
        return bestIndex
    }

    private fun absDistance(a: Duration, b: Duration): Duration = if (a >= b) a - b else b - a
}
