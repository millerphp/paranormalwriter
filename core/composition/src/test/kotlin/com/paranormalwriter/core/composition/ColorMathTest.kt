package com.paranormalwriter.core.composition

import com.paranormalwriter.core.domain.PaletteStop
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ColorMathTest {

    @Test
    fun `channel extraction and packing round trip`() {
        val c = ColorMath.argb(0x12, 0x34, 0x56, 0x78)
        assertEquals(0x12, ColorMath.alpha(c))
        assertEquals(0x34, ColorMath.red(c))
        assertEquals(0x56, ColorMath.green(c))
        assertEquals(0x78, ColorMath.blue(c))
    }

    @Test
    fun `lerp endpoints, midpoint, and clamps t`() {
        val a = 0xFF000000.toInt()
        val b = 0xFFFFFFFF.toInt()
        assertEquals(a, ColorMath.lerp(a, b, 0.0))
        assertEquals(b, ColorMath.lerp(a, b, 1.0))
        assertEquals(0x80, ColorMath.red(ColorMath.lerp(a, b, 0.5)))
        assertEquals(a, ColorMath.lerp(a, b, -1.0)) // clamped
        assertEquals(b, ColorMath.lerp(a, b, 2.0)) // clamped
    }

    @Test
    fun `palette resolves below-first, midpoint, and above-last`() {
        val p = listOf(
            PaletteStop(0.2, 0xFF000000.toInt()),
            PaletteStop(0.6, 0xFFFFFFFF.toInt()),
        )
        // hue below the first stop → clamps to first colour.
        assertEquals(0xFF000000.toInt(), ColorMath.paletteColor(p, 0.0))
        // midpoint between stops → grey.
        assertEquals(0x80, ColorMath.red(ColorMath.paletteColor(p, 0.4)))
    }

    @Test
    fun `palette span-zero branch when hue is beyond the last stop`() {
        val p = listOf(
            PaletteStop(0.0, 0xFF101010.toInt()),
            PaletteStop(0.5, 0xFF202020.toInt()), // last stop < 1.0 → forces the lo==hi case
        )
        assertEquals(0xFF202020.toInt(), ColorMath.paletteColor(p, 1.0))
    }

    @Test
    fun `scaleAlpha scales alpha and clamps factor`() {
        val c = 0xFFFFFFFF.toInt()
        assertEquals(0x80, ColorMath.alpha(ColorMath.scaleAlpha(c, 0.5)))
        assertEquals(0xFF, ColorMath.alpha(ColorMath.scaleAlpha(c, 2.0)))
        assertEquals(0x00, ColorMath.alpha(ColorMath.scaleAlpha(c, -1.0)))
    }

    @Test
    fun `srcOver composites and handles fully transparent result`() {
        val opaqueWhite = 0xFFFFFFFF.toInt()
        val opaqueBlack = 0xFF000000.toInt()
        // Opaque source fully replaces destination.
        assertEquals(opaqueWhite, ColorMath.srcOver(opaqueWhite, opaqueBlack))
        // Transparent over transparent → transparent (outA == 0 branch).
        assertEquals(0, ColorMath.srcOver(0x00FFFFFF, 0x00000000))
        // Half-alpha white over opaque black → mid grey, opaque.
        val blended = ColorMath.srcOver(0x80FFFFFF.toInt(), opaqueBlack)
        assertEquals(0xFF, ColorMath.alpha(blended))
        assertEquals(true, ColorMath.red(blended) in 0x70..0x90)
    }
}
