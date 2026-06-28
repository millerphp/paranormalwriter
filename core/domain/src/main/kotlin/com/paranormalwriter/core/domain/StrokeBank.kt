package com.paranormalwriter.core.domain

/**
 * The bundled, read-only, indexed set of abstract Stroke Primitives that the
 * Signal index pull selects from (GLOSSARY: Stroke Bank; ADR 010). The direct
 * analog of `../ParanormalVoice`'s Word Bank. Provides O(1) lookup by index.
 */
interface StrokeBank {
    /** Number of Stroke Primitives in the Bank (== STROKE_BANK_SIZE, F-006). */
    val size: Int

    /**
     * The Stroke Primitive at [index] in O(1). [index] must be in `[0, size)`.
     * The returned path is normalized within `[0,1]²` (ADR 010).
     */
    fun primitiveAt(index: Int): StrokePrimitive
}
