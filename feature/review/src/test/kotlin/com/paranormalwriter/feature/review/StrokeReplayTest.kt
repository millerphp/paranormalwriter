package com.paranormalwriter.feature.review

import com.paranormalwriter.core.composition.DefaultCanvasRenderer
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.FrameBuffer
import com.paranormalwriter.core.domain.PaletteStop
import com.paranormalwriter.core.domain.StrokeBank
import com.paranormalwriter.core.domain.StrokeLog
import com.paranormalwriter.core.domain.StrokePrimitive
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.UnitPoint
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

/** Pure tests for Stroke-Log replay grouping + scrub + render fidelity (F-005). 100%. */
class StrokeReplayTest {

    /** A tiny deterministic Stroke Bank for replay rendering. */
    private class FakeBank : StrokeBank {
        private val primitives = listOf(
            StrokePrimitive(0, listOf(UnitPoint(0.0, 0.0), UnitPoint(1.0, 1.0))),
            StrokePrimitive(1, listOf(UnitPoint(0.0, 1.0), UnitPoint(1.0, 0.0), UnitPoint(1.0, 1.0))),
        )
        override val size: Int get() = primitives.size
        override fun primitiveAt(index: Int): StrokePrimitive = primitives[index]
    }

    private val session = SessionId("s-1")
    private val canvas = CanvasSize(24, 24)
    private val palette = listOf(PaletteStop(0.0, 0xFFFFFFFF.toInt()))

    private fun renderer() = DefaultCanvasRenderer(FakeBank(), canvas, palette)

    private fun log(): StrokeLog = StrokeLog(
        session,
        listOf(
            selectedStroke("a", 1.seconds, drawingIndex = 0, bankIndex = 0),
            selectedStroke("b", 2.seconds, drawingIndex = 0, bankIndex = 1),
            selectedStroke("c", 3.seconds, drawingIndex = 1, bankIndex = 0),
            selectedStroke("d", 4.seconds, drawingIndex = 1, bankIndex = 1),
            selectedStroke("e", 5.seconds, drawingIndex = 1, bankIndex = 0),
        ),
    )

    @Test
    fun `groups strokes into drawings by index in order`() {
        val drawings = StrokeReplay.drawings(log())
        assertEquals(listOf(0, 1), drawings.map { it.index })
        assertEquals(listOf("a", "b"), drawings[0].strokes.map { it.id.value })
        assertEquals(listOf("c", "d", "e"), drawings[1].strokes.map { it.id.value })
    }

    @Test
    fun `empty log yields no drawings`() {
        assertTrue(StrokeReplay.drawings(StrokeLog(session, emptyList())).isEmpty())
    }

    @Test
    fun `drawingAt reconstructs a single drawing and null for an absent index`() {
        val drawing = StrokeReplay.drawingAt(log(), 1)
        assertEquals(listOf("c", "d", "e"), drawing!!.strokes.map { it.id.value })
        assertNull(StrokeReplay.drawingAt(log(), 9))
    }

    @Test
    fun `strokesUpTo clamps below zero to an empty drawing`() {
        val drawing = StrokeReplay.drawingAt(log(), 1)!!
        val scrub = StrokeReplay.strokesUpTo(drawing, -3)
        assertTrue(scrub.strokes.isEmpty())
        assertEquals(1, scrub.index)
    }

    @Test
    fun `strokesUpTo takes the first count strokes`() {
        val drawing = StrokeReplay.drawingAt(log(), 1)!!
        val scrub = StrokeReplay.strokesUpTo(drawing, 2)
        assertEquals(listOf("c", "d"), scrub.strokes.map { it.id.value })
    }

    @Test
    fun `strokesUpTo past the end yields the whole drawing`() {
        val drawing = StrokeReplay.drawingAt(log(), 1)!!
        val scrub = StrokeReplay.strokesUpTo(drawing, 99)
        assertEquals(3, scrub.strokes.size)
    }

    @Test
    fun `replay reproduces a Capture deterministically`() {
        // Re-rendering the same Drawing twice yields byte-identical buffers (F-003
        // determinism) — the basis for the missing-image fallback (F-005 behavior 5).
        val drawing: Drawing = StrokeReplay.drawingAt(log(), 1)!!
        val first = FrameBuffer(canvas)
        val second = FrameBuffer(canvas)
        renderer().render(drawing, first)
        renderer().render(drawing, second)
        assertArrayEquals(first.pixels, second.pixels)
        // A non-empty Drawing paints ink (not a blank transparent canvas).
        assertTrue(first.pixels.any { it != DefaultCanvasRenderer.BACKGROUND_ARGB })
    }

    @Test
    fun `scrubbing forward is a prefix of the full render's stroke set`() {
        // The scrub at full count equals the whole Drawing — the final scrub frame
        // matches the saved Capture's stroke set.
        val drawing = StrokeReplay.drawingAt(log(), 0)!!
        val full = StrokeReplay.strokesUpTo(drawing, drawing.strokes.size)
        assertEquals(drawing.strokes, full.strokes)
    }
}
