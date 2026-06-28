package com.paranormalwriter.core.composition

import com.paranormalwriter.core.domain.CanvasRenderer
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.DrawingPreset
import com.paranormalwriter.core.domain.FrameBuffer
import com.paranormalwriter.core.domain.PaletteStop
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.StrokeBank
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Default [CanvasRenderer] (ADR 005/018): lays out a Drawing as a **writing path**.
 * A Pen walks left-to-right along a baseline; each Selected Stroke is resolved
 * (Compositor), placed so its first point links to the Pen, painted as an
 * anti-aliased poly-line, then the Pen advances and wraps to the next line at the
 * right margin. Pure; no Android graphics.
 */
class DefaultCanvasRenderer(
    private val bank: StrokeBank,
    override val canvasSize: CanvasSize,
    private val palette: List<PaletteStop>,
) : CanvasRenderer {

    constructor(bank: StrokeBank, preset: DrawingPreset) :
        this(bank, preset.canvasSize, preset.inkPalette)

    override fun render(drawing: Drawing, out: FrameBuffer): Int {
        require(out.size == canvasSize) { "frame buffer ${out.size} != renderer $canvasSize" }
        out.fill(BACKGROUND_ARGB)

        val w = canvasSize.width.toDouble()
        val h = canvasSize.height.toDouble()
        val minDim = min(w, h)
        val margin = MARGIN_FRACTION * minDim
        val lineHeight = LINE_HEIGHT_FRACTION * h
        val maxGap = MAX_ADVANCE_GAP_FRACTION * minDim
        val maxDrift = DRIFT_FRACTION * lineHeight

        var penX = margin
        var baseline = margin + lineHeight
        var penY = baseline

        for (stroke in drawing.strokes) {
            val sizePx = stroke.place(PlacementId.SIZE) * minDim
            val lean = (stroke.place(PlacementId.LEAN) - 0.5) * 2.0 * MAX_LEAN_RADIANS
            val local = Compositor.localPoints(bank.primitiveAt(stroke.bankIndex), sizePx, lean)
            val placed = local.map { PxPoint(penX + it.x, penY + it.y) }
            val (color, width) = Compositor.ink(stroke, palette)
            paint(placed, max(width / 2.0, MIN_HALF_WIDTH), color, out)

            val end = placed.last()
            penX = end.x + stroke.place(PlacementId.ADVANCE) * maxGap
            penY = baseline + (stroke.place(PlacementId.DRIFT) - 0.5) * 2.0 * maxDrift
            if (penX > w - margin) {
                baseline += lineHeight
                if (baseline > h - margin) baseline = margin + lineHeight
                penX = margin
                penY = baseline
            }
        }
        return out.pixels.size
    }

    private fun paint(points: List<PxPoint>, half: Double, color: Int, out: FrameBuffer) {
        for (i in 0 until points.size - 1) {
            stamp(out, points[i], points[i + 1], half, color)
        }
    }

    private fun stamp(out: FrameBuffer, a: PxPoint, b: PxPoint, half: Double, color: Int) {
        val w = canvasSize.width
        val h = canvasSize.height
        val pad = half + 1.0
        val minX = floor(minOf(a.x, b.x) - pad).toInt().coerceIn(0, w - 1)
        val maxX = floor(maxOf(a.x, b.x) + pad).toInt().coerceIn(0, w - 1)
        val minY = floor(minOf(a.y, b.y) - pad).toInt().coerceIn(0, h - 1)
        val maxY = floor(maxOf(a.y, b.y) + pad).toInt().coerceIn(0, h - 1)
        for (py in minY..maxY) {
            for (px in minX..maxX) {
                val dist = distanceToSegment(px + 0.5, py + 0.5, a, b)
                val coverage = (half + 0.5 - dist).coerceIn(0.0, 1.0)
                if (coverage > 0.0) {
                    out[px, py] = ColorMath.srcOver(ColorMath.scaleAlpha(color, coverage), out[px, py])
                }
            }
        }
    }

    private fun distanceToSegment(px: Double, py: Double, a: PxPoint, b: PxPoint): Double {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len2 = dx * dx + dy * dy
        val t = if (len2 <= 0.0) 0.0 else (((px - a.x) * dx + (py - a.y) * dy) / len2).coerceIn(0.0, 1.0)
        return hypot(px - (a.x + t * dx), py - (a.y + t * dy))
    }

    companion object {
        /** Transparent ground; the saved PNG keeps alpha, the live view composites over the UI. */
        const val BACKGROUND_ARGB: Int = 0x00000000
        private const val MIN_HALF_WIDTH: Double = 0.5

        // Writing-path geometry (ADR 018) — named layout constants, not magic numbers.
        private const val MARGIN_FRACTION: Double = 0.08
        private const val LINE_HEIGHT_FRACTION: Double = 0.16
        private const val MAX_LEAN_RADIANS: Double = 0.45
        private const val MAX_ADVANCE_GAP_FRACTION: Double = 0.05
        private const val DRIFT_FRACTION: Double = 0.35
    }
}
