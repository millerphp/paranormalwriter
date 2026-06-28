package com.paranormalwriter.core.domain

/**
 * A point on a normalized Stroke Primitive path, in the unit box `[0,1]²`
 * (GLOSSARY: Stroke Primitive). Resolved to Canvas space by the Compositor (M2).
 */
data class UnitPoint(val x: Double, val y: Double) {
    init {
        require(x in 0.0..1.0 && y in 0.0..1.0) { "primitive points must be in [0,1]: ($x, $y)" }
    }
}

/**
 * One abstract mark in the Stroke Bank (GLOSSARY: Stroke Primitive). A normalized
 * ordered path; carries no ink or placement (those come from a Selected Stroke).
 * Abstract marks only — never letterforms (ADR 005/010).
 */
data class StrokePrimitive(
    val familyId: Int,
    val path: List<UnitPoint>,
) {
    init {
        require(familyId >= 0) { "familyId must be non-negative: $familyId" }
        require(path.size >= 2) { "a stroke primitive needs at least 2 points: ${path.size}" }
    }
}
