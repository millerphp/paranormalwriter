package com.paranormalwriter.core.composition

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.FrameBuffer
import com.paranormalwriter.core.domain.PaletteStop
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.PlacementRange
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.StrokeBank
import com.paranormalwriter.core.domain.StrokeId
import com.paranormalwriter.core.domain.StrokePrimitive
import com.paranormalwriter.core.domain.UnitPoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class DefaultCanvasRendererTest {

    private class FakeBank(private val primitives: List<StrokePrimitive>) : StrokeBank {
        override val size: Int = primitives.size
        override fun primitiveAt(index: Int): StrokePrimitive = primitives[index]
    }

    private val canvas = CanvasSize(60, 60)
    private val palette = listOf(PaletteStop(0.0, 0xFF7CF7C7.toInt()), PaletteStop(1.0, 0xFFFF0000.toInt()))
    private val horizontal = StrokePrimitive(0, listOf(UnitPoint(0.0, 0.5), UnitPoint(1.0, 0.5)))
    private val dot = StrokePrimitive(0, listOf(UnitPoint(0.5, 0.5), UnitPoint(0.5, 0.5)))

    private fun stroke(hue: Double = 0.0): SelectedStroke {
        val p = mutableMapOf(
            PlacementId.ADVANCE to 0.5, PlacementId.DRIFT to 0.5, PlacementId.SIZE to 0.2,
            PlacementId.LEAN to 0.5, PlacementId.WIDTH to 3.0, PlacementId.OPACITY to 1.0,
            PlacementId.HUE to hue,
        )
        return SelectedStroke(StrokeId("s"), 0.seconds, 0, 0, p, emptyMap(), ActivityLevel(0.0))
    }

    private fun nonZeroBounds(fb: FrameBuffer): IntArray {
        var minX = Int.MAX_VALUE; var maxX = -1; var minY = Int.MAX_VALUE; var maxY = -1
        for (i in fb.pixels.indices) {
            if (fb.pixels[i] != 0) {
                val x = i % fb.size.width; val y = i / fb.size.width
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
            }
        }
        return intArrayOf(minX, maxX, minY, maxY)
    }

    @Test
    fun `rejects a frame buffer of the wrong size`() {
        val r = DefaultCanvasRenderer(FakeBank(listOf(horizontal)), canvas, palette)
        assertThrows(IllegalArgumentException::class.java) {
            r.render(Drawing(0, emptyList()), FrameBuffer(CanvasSize(10, 10)))
        }
    }

    @Test
    fun `empty drawing yields a blank buffer`() {
        val r = DefaultCanvasRenderer(FakeBank(listOf(horizontal)), canvas, palette)
        val fb = FrameBuffer(canvas)
        assertEquals(canvas.width * canvas.height, r.render(Drawing(0, emptyList()), fb))
        assertEquals(0, fb.pixels.count { it != 0 })
    }

    @Test
    fun `is deterministic`() {
        val r = DefaultCanvasRenderer(FakeBank(listOf(horizontal)), canvas, palette)
        val a = FrameBuffer(canvas); val b = FrameBuffer(canvas)
        val drawing = Drawing(0, List(20) { stroke() })
        r.render(drawing, a); r.render(drawing, b)
        assertTrue(a.pixels.any { it != 0 })
        for (i in a.pixels.indices) assertEquals(a.pixels[i], b.pixels[i])
    }

    @Test
    fun `writing fills the page across lines (not stuck in a corner)`() {
        val r = DefaultCanvasRenderer(FakeBank(listOf(horizontal)), canvas, palette)
        val fb = FrameBuffer(canvas)
        r.render(Drawing(0, List(150) { stroke() }), fb) // enough to wrap many lines (and bottom-wrap)
        val (minX, maxX, minY, maxY) = nonZeroBounds(fb).toList()
        assertTrue(maxX - minX > canvas.width / 2, "ink should span the page width, got $minX..$maxX")
        assertTrue(maxY - minY > canvas.height * 2 / 5, "ink should span multiple lines, got $minY..$maxY")
    }

    @Test
    fun `degenerate primitive still paints`() {
        val r = DefaultCanvasRenderer(FakeBank(listOf(dot)), canvas, palette)
        val fb = FrameBuffer(canvas)
        r.render(Drawing(0, listOf(stroke())), fb)
        assertTrue(fb.pixels.any { it != 0 })
    }

    @Test
    fun `constructs from a DrawingPreset`() {
        val preset = object : com.paranormalwriter.core.domain.DrawingPreset {
            override val canvasSize = canvas
            override val inkPalette = palette
            override fun indexWeight(signal: SignalId) = 0.2
            override val indexDither = 0.0
            override fun base(p: PlacementId) = 0.5
            override fun range(p: PlacementId) = PlacementRange(0.0, 1.0)
            override fun placementWeight(p: PlacementId, signal: SignalId) = 0.0
            override val placementDither = 0.0
            override val minInterval = 1.seconds
            override val maxInterval = 1.seconds
            override val rateJitter = kotlin.time.Duration.ZERO
            override val quietThreshold = 0.1
            override val quietDwell = 1.seconds
            override val maxStrokesPerDrawing = 1
            override val activityWindow = 1.seconds
        }
        val r = DefaultCanvasRenderer(FakeBank(listOf(horizontal)), preset)
        val fb = FrameBuffer(canvas)
        r.render(Drawing(0, listOf(stroke())), fb)
        assertTrue(fb.pixels.any { it != 0 })
    }
}
