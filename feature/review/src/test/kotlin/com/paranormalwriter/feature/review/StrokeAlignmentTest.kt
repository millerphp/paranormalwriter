package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.SelectedStroke
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Pure tests for position→stroke alignment by offset (F-005). Gated to 100%. */
class StrokeAlignmentTest {

    private fun stroke(at: Duration, index: Int): SelectedStroke =
        selectedStroke("u-$index", at, drawingIndex = 0, bankIndex = index)

    private val strokes = listOf(
        stroke(0.seconds, 0),
        stroke(5.seconds, 1),
        stroke(10.seconds, 2),
    )

    @Test
    fun `null before the first stroke`() {
        assertNull(StrokeAlignment.currentStrokeIndexAt(0.seconds, emptyList()))
    }

    @Test
    fun `at exactly the first offset is active`() {
        assertEquals(0, StrokeAlignment.currentStrokeIndexAt(0.seconds, strokes))
    }

    @Test
    fun `between offsets keeps the earlier stroke active`() {
        assertEquals(0, StrokeAlignment.currentStrokeIndexAt(4.seconds, strokes))
        assertEquals(1, StrokeAlignment.currentStrokeIndexAt(7.seconds, strokes))
    }

    @Test
    fun `at a boundary the new stroke becomes active`() {
        assertEquals(1, StrokeAlignment.currentStrokeIndexAt(5.seconds, strokes))
        assertEquals(2, StrokeAlignment.currentStrokeIndexAt(10.seconds, strokes))
    }

    @Test
    fun `after the last stroke stays on the last`() {
        assertEquals(2, StrokeAlignment.currentStrokeIndexAt(60.seconds, strokes))
    }

    @Test
    fun `position before the first offset is null even with a later first stroke`() {
        val late = listOf(stroke(5.seconds, 0))
        assertNull(StrokeAlignment.currentStrokeIndexAt(2.seconds, late))
    }

    @Test
    fun `or-none returns the sentinel before the first`() {
        assertEquals(
            StrokeAlignment.NONE,
            StrokeAlignment.currentStrokeIndexOrNone(0.seconds, emptyList()),
        )
    }

    @Test
    fun `or-none returns the active index when present`() {
        assertEquals(1, StrokeAlignment.currentStrokeIndexOrNone(6.seconds, strokes))
    }

    @Test
    fun `nearest is null for an empty list`() {
        assertNull(StrokeAlignment.nearestStrokeIndexTo(3.seconds, emptyList()))
    }

    @Test
    fun `nearest picks the closest by absolute distance on either side`() {
        assertEquals(0, StrokeAlignment.nearestStrokeIndexTo(1.seconds, strokes))
        assertEquals(1, StrokeAlignment.nearestStrokeIndexTo(6.seconds, strokes))
        assertEquals(2, StrokeAlignment.nearestStrokeIndexTo(100.seconds, strokes))
    }

    @Test
    fun `nearest resolves a tie to the earlier stroke`() {
        // 2.5s is equidistant from 0s and 5s — earlier (index 0) wins.
        assertEquals(0, StrokeAlignment.nearestStrokeIndexTo(2500.milliseconds, strokes))
    }
}
