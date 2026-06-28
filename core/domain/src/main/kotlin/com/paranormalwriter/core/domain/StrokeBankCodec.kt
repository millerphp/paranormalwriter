package com.paranormalwriter.core.domain

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure encode/decode for the packed Stroke Bank asset (ADR 015). Shared by the
 * build-time generator (`:tools:strokebank-gen`) and the runtime loader
 * (`:data:strokebank`) so the format has one source of truth.
 *
 * Layout (big-endian, fixed stride per record → O(1) random access by index):
 * ```
 * header: MAGIC(int32) VERSION(int32) count(int32) maxPoints(int32)   // 16 bytes
 * record[i]: familyId(int16) pointCount(int16) point[maxPoints]        // stride bytes
 *   point: x(uint16) y(uint16)                                         // 0..65535 ↔ [0,1]
 * ```
 * Coordinates are quantized to 16-bit fixed point; unused trailing points in a
 * record (pointCount < maxPoints) are present but ignored on decode.
 */
object StrokeBankCodec {
    /** "PWSB" — Paranormal Writer Stroke Bank. */
    const val MAGIC: Int = 0x50575342
    const val VERSION: Int = 1
    const val HEADER_BYTES: Int = 16
    private const val RECORD_PREFIX_BYTES: Int = 4 // familyId(2) + pointCount(2)
    private const val BYTES_PER_POINT: Int = 4 // x(2) + y(2)
    private const val COORD_SCALE: Double = 65535.0

    private fun strideBytes(maxPoints: Int): Int = RECORD_PREFIX_BYTES + maxPoints * BYTES_PER_POINT

    private fun quantize(v: Double): Int = Math.round(v.coerceIn(0.0, 1.0) * COORD_SCALE).toInt()
    private fun dequantize(q: Int): Double = (q and 0xFFFF) / COORD_SCALE

    /**
     * Encodes [primitives] into the packed asset bytes. [maxPoints] must be at
     * least the longest primitive's point count; each primitive must have
     * `2..maxPoints` points. Deterministic: equal input → byte-identical output.
     */
    fun encode(primitives: List<StrokePrimitive>, maxPoints: Int): ByteArray {
        require(maxPoints >= 2) { "maxPoints must be >= 2: $maxPoints" }
        // StrokePrimitive already guarantees path.size >= 2; only the upper bound
        // is open to violation here.
        require(primitives.all { it.path.size <= maxPoints }) {
            "every primitive must have at most $maxPoints points"
        }
        val stride = strideBytes(maxPoints)
        val buf = ByteBuffer.allocate(HEADER_BYTES + primitives.size * stride).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(MAGIC)
        buf.putInt(VERSION)
        buf.putInt(primitives.size)
        buf.putInt(maxPoints)
        for (p in primitives) {
            buf.putShort(p.familyId.toShort())
            buf.putShort(p.path.size.toShort())
            for (pt in p.path) {
                buf.putShort(quantize(pt.x).toShort())
                buf.putShort(quantize(pt.y).toShort())
            }
            // Pad unused trailing point slots so the record stride is fixed.
            repeat(maxPoints - p.path.size) {
                buf.putShort(0)
                buf.putShort(0)
            }
        }
        return buf.array()
    }

    /** The primitive count declared in [bytes]'s header (after validation). */
    fun count(bytes: ByteArray): Int = header(bytes).count

    /** Validates the header and returns its fields. Fails loudly on mismatch (ADR 015). */
    fun header(bytes: ByteArray): Header {
        require(bytes.size >= HEADER_BYTES) { "asset too small for a header: ${bytes.size}" }
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val magic = buf.int
        require(magic == MAGIC) { "bad magic: 0x${magic.toString(16)}" }
        val version = buf.int
        require(version == VERSION) { "unsupported stroke bank version: $version (expected $VERSION)" }
        val count = buf.int
        val maxPoints = buf.int
        require(count >= 0) { "negative count: $count" }
        require(maxPoints >= 2) { "bad maxPoints: $maxPoints" }
        val expected = HEADER_BYTES + count * strideBytes(maxPoints)
        require(bytes.size == expected) { "asset size ${bytes.size} != expected $expected" }
        return Header(count, maxPoints)
    }

    /** Decodes the primitive at [index] in O(1). [index] must be in `[0, count)`. */
    fun primitiveAt(bytes: ByteArray, index: Int): StrokePrimitive {
        val h = header(bytes)
        if (index !in 0 until h.count) {
            throw IndexOutOfBoundsException("index $index out of bounds [0, ${h.count})")
        }
        val stride = strideBytes(h.maxPoints)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        buf.position(HEADER_BYTES + index * stride)
        val familyId = buf.short.toInt() and 0xFFFF
        val pointCount = buf.short.toInt() and 0xFFFF
        val points = ArrayList<UnitPoint>(pointCount)
        for (i in 0 until pointCount) {
            val x = dequantize(buf.short.toInt())
            val y = dequantize(buf.short.toInt())
            points.add(UnitPoint(x, y))
        }
        return StrokePrimitive(familyId, points)
    }

    data class Header(val count: Int, val maxPoints: Int)
}
