package com.paranormalwriter.core.composition

import com.paranormalwriter.core.domain.PaletteStop
import kotlin.math.roundToInt

/**
 * Pure ARGB colour helpers for the Canvas Renderer (ADR 005): Ink Palette
 * resolution, alpha scaling, and src-over compositing. No Android graphics.
 * Colour ints are `0xAARRGGBB`.
 */
internal object ColorMath {

    fun alpha(argb: Int): Int = (argb ushr 24) and 0xFF
    fun red(argb: Int): Int = (argb ushr 16) and 0xFF
    fun green(argb: Int): Int = (argb ushr 8) and 0xFF
    fun blue(argb: Int): Int = argb and 0xFF

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a and 0xFF) shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

    /** Linear interpolation between two ARGB colours, `t` in [0,1]. */
    fun lerp(c0: Int, c1: Int, t: Double): Int {
        val u = t.coerceIn(0.0, 1.0)
        fun mix(a: Int, b: Int) = (a + (b - a) * u).roundToInt()
        return argb(
            mix(alpha(c0), alpha(c1)),
            mix(red(c0), red(c1)),
            mix(green(c0), green(c1)),
            mix(blue(c0), blue(c1)),
        )
    }

    /** Resolves a hue in [0,1] to a colour along the (ascending) Ink Palette. */
    fun paletteColor(palette: List<PaletteStop>, hue: Double): Int {
        val h = hue.coerceIn(0.0, 1.0)
        var i = 0
        while (i < palette.size - 1 && h > palette[i + 1].position) i++
        val lo = palette[i]
        val hi = palette[minOf(i + 1, palette.size - 1)]
        val span = hi.position - lo.position
        val t = if (span <= 0.0) 0.0 else (h - lo.position) / span
        return lerp(lo.argb, hi.argb, t)
    }

    /** Scales a colour's alpha by [factor] in [0,1] (keeps RGB). */
    fun scaleAlpha(argb: Int, factor: Double): Int {
        val a = (alpha(argb) * factor.coerceIn(0.0, 1.0)).roundToInt().coerceIn(0, 255)
        return argb(a, red(argb), green(argb), blue(argb))
    }

    /** Standard src-over alpha compositing of [src] over [dst]. */
    fun srcOver(src: Int, dst: Int): Int {
        val sa = alpha(src)
        val da = alpha(dst)
        val outA = sa + da * (255 - sa) / 255
        if (outA == 0) return 0
        fun ch(sc: Int, dc: Int): Int = (sc * sa + dc * da * (255 - sa) / 255) / outA
        return argb(outA, ch(red(src), red(dst)), ch(green(src), green(dst)), ch(blue(src), blue(dst)))
    }
}
