package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.StrokeLog

/**
 * Pure replay helpers over a Session's Stroke Log (F-005 behavior 2): regroup the
 * flat, ordered Stroke Log into per-Drawing [Drawing]s and slice a Drawing's
 * strokes for stroke-by-stroke scrubbing. The actual re-render is the Canvas
 * Renderer (F-003); these helpers only decide *which* strokes feed it, so they are
 * fully unit-testable and gated to 100%. No Android dependency.
 */
object StrokeReplay {

    /**
     * The Stroke Log's strokes grouped into [Drawing]s by [SelectedStroke.drawingIndex],
     * ordered by drawing index ascending; within each Drawing the strokes keep the
     * Stroke Log's (ascending-offset) selection order. Drawing indices that never
     * occur produce no [Drawing] (gaps are not invented). An empty log yields an
     * empty list.
     */
    fun drawings(log: StrokeLog): List<Drawing> =
        log.strokes
            .groupBy { it.drawingIndex }
            .toSortedMap()
            .map { (index, strokes) -> Drawing(index, strokes) }

    /**
     * The strokes of [drawing] up to and including index [count] - 1 — i.e. the
     * first [count] strokes (F-005 scrub). [count] is clamped to `[0, size]`:
     * a non-positive [count] yields an empty [Drawing] (a valid blank canvas,
     * F-005 empty Session); a [count] past the end yields the whole Drawing.
     */
    fun strokesUpTo(drawing: Drawing, count: Int): Drawing {
        val clamped = count.coerceIn(0, drawing.strokes.size)
        return Drawing(drawing.index, drawing.strokes.subList(0, clamped).toList())
    }

    /**
     * The [Drawing] for [drawingIndex] reconstructed from [log], or `null` when no
     * stroke in the log carries that index. Convenience over [drawings] for the
     * gallery→replay path (select a Capture, replay its Drawing's strokes).
     */
    fun drawingAt(log: StrokeLog, drawingIndex: Int): Drawing? {
        val strokes: List<SelectedStroke> = log.strokes.filter { it.drawingIndex == drawingIndex }
        if (strokes.isEmpty()) return null
        return Drawing(drawingIndex, strokes)
    }
}
