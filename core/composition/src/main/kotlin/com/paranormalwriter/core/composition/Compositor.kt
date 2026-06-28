package com.paranormalwriter.core.composition

import com.paranormalwriter.core.domain.PaletteStop
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.StrokePrimitive
import kotlin.math.cos
import kotlin.math.sin

/** A point in Canvas pixel space. */
data class PxPoint(val x: Double, val y: Double)

/**
 * Resolves a Selected Stroke's primitive into a **local** pen shape and its ink
 * (GLOSSARY: Compositor; ADR 005/018). The shape is anchored so its **first point
 * is at the origin** — the Pen places it by translating that origin to the current
 * pen position, so consecutive strokes link (ADR 018). Pure; no Android graphics.
 */
object Compositor {

    /** The shape's first point is at (0,0); scaled by [sizePx] and slanted by [leanRadians]. */
    fun localPoints(primitive: StrokePrimitive, sizePx: Double, leanRadians: Double): List<PxPoint> {
        val first = primitive.path.first()
        val cosL = cos(leanRadians)
        val sinL = sin(leanRadians)
        return primitive.path.map { p ->
            val lx = (p.x - first.x) * sizePx
            val ly = (p.y - first.y) * sizePx
            PxPoint(lx * cosL - ly * sinL, lx * sinL + ly * cosL)
        }
    }

    /** The stroke's ink colour (palette by HUE, scaled by OPACITY) and its width in px. */
    fun ink(stroke: SelectedStroke, palette: List<PaletteStop>): Pair<Int, Double> {
        val base = ColorMath.paletteColor(palette, stroke.place(PlacementId.HUE))
        val color = ColorMath.scaleAlpha(base, stroke.place(PlacementId.OPACITY))
        return color to stroke.place(PlacementId.WIDTH)
    }
}
