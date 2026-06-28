package com.paranormalwriter.core.domain

/**
 * The raw grid of pixels the Canvas Renderer produces (GLOSSARY: Frame Buffer).
 * [pixels] is row-major ARGB, length == `size.width * size.height`. Reused across
 * renders (allocation-free hot path, ADR 005).
 */
class FrameBuffer(val size: CanvasSize) {
    val pixels: IntArray = IntArray(size.width * size.height)

    /** Sets every pixel to [argb]. */
    fun fill(argb: Int) {
        pixels.fill(argb)
    }

    operator fun get(x: Int, y: Int): Int = pixels[y * size.width + x]

    operator fun set(x: Int, y: Int, argb: Int) {
        pixels[y * size.width + x] = argb
    }
}
