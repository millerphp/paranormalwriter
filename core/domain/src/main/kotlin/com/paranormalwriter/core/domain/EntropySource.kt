package com.paranormalwriter.core.domain

/**
 * Supplies the small non-deterministic terms the model needs (GLOSSARY: Entropy
 * Source; ADR 002): bounded dither on the index pull and placement, jitter on the
 * Generation Rate, per-Stroke seed material, and the uniform no-signal fallback.
 * Knows nothing about geometry or Signals.
 */
interface EntropySource {
    /** A uniform double in `[0,1)`. Source of jitter, seed material, and fallback values. */
    fun nextUnitDouble(): Double

    /** A bounded dither in `[-magnitude, +magnitude]`. */
    fun dither(magnitude: Double): Double
}
