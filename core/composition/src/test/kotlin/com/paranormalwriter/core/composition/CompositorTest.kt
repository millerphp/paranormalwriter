package com.paranormalwriter.core.composition

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.PaletteStop
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.StrokeId
import com.paranormalwriter.core.domain.StrokePrimitive
import com.paranormalwriter.core.domain.UnitPoint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.time.Duration.Companion.seconds

class CompositorTest {

    private val palette = listOf(PaletteStop(0.0, 0xFF7CF7C7.toInt()), PaletteStop(1.0, 0xFFFFFFFF.toInt()))
    private val horizontal = StrokePrimitive(0, listOf(UnitPoint(0.0, 0.5), UnitPoint(1.0, 0.5)))

    private fun stroke(vararg place: Pair<PlacementId, Double>): SelectedStroke {
        val base = PlacementId.entries.associateWith { 0.5 }.toMutableMap()
        place.forEach { base[it.first] = it.second }
        return SelectedStroke(StrokeId("t"), 0.seconds, 0, 0, base, emptyMap(), ActivityLevel(0.0))
    }

    @Test
    fun `local points anchor the first point at the origin and scale`() {
        val pts = Compositor.localPoints(horizontal, sizePx = 100.0, leanRadians = 0.0)
        assertEquals(0.0, pts.first().x, 1e-9)
        assertEquals(0.0, pts.first().y, 1e-9)
        assertEquals(100.0, pts.last().x, 1e-6) // (1.0 - 0.0) * 100
        assertEquals(0.0, pts.last().y, 1e-6)
    }

    @Test
    fun `lean rotates the local shape about the anchor`() {
        val pts = Compositor.localPoints(horizontal, sizePx = 100.0, leanRadians = PI / 2)
        // A quarter turn sends the +x extent to +y.
        assertEquals(0.0, pts.last().x, 1e-6)
        assertEquals(100.0, pts.last().y, 1e-6)
    }

    @Test
    fun `ink resolves palette by hue, scales alpha by opacity, and returns width`() {
        val (color, width) = Compositor.ink(
            stroke(PlacementId.HUE to 0.0, PlacementId.OPACITY to 1.0, PlacementId.WIDTH to 4.0),
            palette,
        )
        assertEquals(0xFF, ColorMath.alpha(color)) // opacity 1.0
        assertEquals(4.0, width)

        val (faint, _) = Compositor.ink(stroke(PlacementId.OPACITY to 0.5, PlacementId.HUE to 0.0), palette)
        assertTrue(ColorMath.alpha(faint) in 0x70..0x90)
    }
}
