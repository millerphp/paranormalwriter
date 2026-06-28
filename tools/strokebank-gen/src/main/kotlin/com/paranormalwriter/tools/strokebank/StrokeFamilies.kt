package com.paranormalwriter.tools.strokebank

import com.paranormalwriter.core.domain.StrokePrimitive
import com.paranormalwriter.core.domain.UnitPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Deterministic enumeration of the abstract Stroke Bank (ADR 010/015). Each
 * family is sampled across its shape parameters into normalized paths in `[0,1]²`.
 * Abstract marks only — no letterforms (ADR 005). Same inputs → identical output.
 *
 * Family ids are stable: 0 SEGMENT, 1 ARC, 2 SCURVE, 3 LOOP, 4 ZIGZAG, 5 SPIRAL.
 */
object StrokeFamilies {

    /** Upper bound on points per primitive; pins the packed record stride (ADR 015). */
    const val MAX_POINTS: Int = 16

    const val FAMILY_SEGMENT = 0
    const val FAMILY_ARC = 1
    const val FAMILY_SCURVE = 2
    const val FAMILY_LOOP = 3
    const val FAMILY_ZIGZAG = 4
    const val FAMILY_SPIRAL = 5

    private const val CX = 0.5
    private const val CY = 0.5

    /** The full, ordered Stroke Bank. */
    fun enumerate(): List<StrokePrimitive> {
        val out = ArrayList<StrokePrimitive>()
        segments(out)
        arcs(out)
        sCurves(out)
        loops(out)
        zigzags(out)
        spirals(out)
        return out
    }

    private fun clamp01(v: Double): Double = v.coerceIn(0.0, 1.0)

    private fun sample(familyId: Int, n: Int, f: (Double) -> Pair<Double, Double>): StrokePrimitive {
        val pts = ArrayList<UnitPoint>(n)
        for (i in 0 until n) {
            val t = i.toDouble() / (n - 1)
            val (x, y) = f(t)
            pts.add(UnitPoint(clamp01(x), clamp01(y)))
        }
        return StrokePrimitive(familyId, pts)
    }

    private fun rotate(x: Double, y: Double, deg: Double): Pair<Double, Double> {
        val rad = deg * PI / 180.0
        val dx = x - CX
        val dy = y - CY
        return Pair(CX + dx * cos(rad) - dy * sin(rad), CY + dx * sin(rad) + dy * cos(rad))
    }

    // 0 — straight segments through the centre at evenly spaced angles.
    private fun segments(out: MutableList<StrokePrimitive>) {
        val angles = 36
        for (a in 0 until angles) {
            val th = a * PI / angles
            val dx = cos(th) * 0.45
            val dy = sin(th) * 0.45
            out.add(sample(FAMILY_SEGMENT, 2) { t -> Pair(CX + (t - 0.5) * 2 * dx, CY + (t - 0.5) * 2 * dy) })
        }
    }

    // 1 — bowed arcs (quadratic Béziers) at varying orientation and curvature.
    private fun arcs(out: MutableList<StrokePrimitive>) {
        val curvatures = listOf(-0.32, -0.16, 0.16, 0.32)
        val angles = 24
        for (a in 0 until angles) {
            val th = 2 * PI * a / angles
            val ex = cos(th) * 0.4
            val ey = sin(th) * 0.4
            val px = -sin(th)
            val py = cos(th)
            for (c in curvatures) {
                val cxp = CX + px * c
                val cyp = CY + py * c
                out.add(
                    sample(FAMILY_ARC, 8) { t ->
                        val u = 1 - t
                        val x = u * u * (CX - ex) + 2 * u * t * cxp + t * t * (CX + ex)
                        val y = u * u * (CY - ey) + 2 * u * t * cyp + t * t * (CY + ey)
                        Pair(x, y)
                    },
                )
            }
        }
    }

    // 2 — horizontal sine S-curves at varying amplitude, cycles and rotation.
    private fun sCurves(out: MutableList<StrokePrimitive>) {
        val amps = listOf(0.1, 0.2, 0.3, 0.4)
        val cycles = listOf(1.0, 2.0, 3.0, 4.0)
        val rotations = 8
        for (amp in amps) {
            for (cyc in cycles) {
                for (r in 0 until rotations) {
                    val deg = 360.0 * r / rotations
                    out.add(
                        sample(FAMILY_SCURVE, 12) { t ->
                            val lx = 0.05 + 0.9 * t
                            val ly = CY + amp * sin(2 * PI * cyc * t)
                            rotate(lx, ly, deg)
                        },
                    )
                }
            }
        }
    }

    // 3 — open elliptical loops at varying radius and centre offset.
    private fun loops(out: MutableList<StrokePrimitive>) {
        val radii = listOf(0.15, 0.25, 0.35)
        val centres = listOf(0.35, 0.5, 0.65)
        for (r in radii) {
            for (ox in centres) {
                for (oy in centres) {
                    out.add(
                        sample(FAMILY_LOOP, 14) { t ->
                            val ang = 2 * PI * 0.95 * t
                            Pair(ox + r * cos(ang), oy + r * sin(ang))
                        },
                    )
                }
            }
        }
    }

    // 4 — triangle-wave zigzags at varying count, amplitude and rotation.
    private fun zigzags(out: MutableList<StrokePrimitive>) {
        val counts = listOf(2.0, 3.0, 4.0, 5.0)
        val amps = listOf(0.15, 0.25, 0.35)
        val rotations = 8
        for (zigs in counts) {
            for (amp in amps) {
                for (r in 0 until rotations) {
                    val deg = 360.0 * r / rotations
                    out.add(
                        sample(FAMILY_ZIGZAG, 13) { t ->
                            val phase = zigs * t
                            val tri = 2.0 * abs(2.0 * (phase - floor(phase + 0.5))) - 1.0
                            rotate(0.05 + 0.9 * t, CY + amp * tri, deg)
                        },
                    )
                }
            }
        }
    }

    // 5 — Archimedean spirals at varying turns, tightness, chirality and rotation.
    private fun spirals(out: MutableList<StrokePrimitive>) {
        val turns = listOf(1.5, 2.0, 2.5, 3.0)
        val tightness = listOf(0.30, 0.36, 0.42, 0.48)
        val chiralities = listOf(1.0, -1.0)
        val rotations = 8
        for (tn in turns) {
            for (maxR in tightness) {
                for (chi in chiralities) {
                    for (r in 0 until rotations) {
                        val deg = 360.0 * r / rotations
                        out.add(
                            sample(FAMILY_SPIRAL, 16) { t ->
                                val ang = chi * 2 * PI * tn * t
                                val rad = maxR * t
                                rotate(CX + rad * cos(ang), CY + rad * sin(ang), deg)
                            },
                        )
                    }
                }
            }
        }
    }
}
