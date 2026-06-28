package com.paranormalwriter.core.domain

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StrokeBankCodecTest {

    private val sample = listOf(
        StrokePrimitive(0, listOf(UnitPoint(0.0, 0.0), UnitPoint(1.0, 1.0))),
        StrokePrimitive(2, listOf(UnitPoint(0.25, 0.5), UnitPoint(0.5, 0.75), UnitPoint(1.0, 0.0))),
    )

    @Test
    fun `round trips primitives within quantization tolerance`() {
        val bytes = StrokeBankCodec.encode(sample, maxPoints = 4)
        assertEquals(2, StrokeBankCodec.count(bytes))
        assertEquals(StrokeBankCodec.Header(2, 4), StrokeBankCodec.header(bytes))

        val p0 = StrokeBankCodec.primitiveAt(bytes, 0)
        assertEquals(0, p0.familyId)
        assertEquals(2, p0.path.size)

        val p1 = StrokeBankCodec.primitiveAt(bytes, 1)
        assertEquals(2, p1.familyId)
        assertEquals(3, p1.path.size)
        // Quantization to 16-bit is well under 1e-3 error.
        assertTrue(kotlin.math.abs(p1.path[0].x - 0.25) < 1e-3)
        assertTrue(kotlin.math.abs(p1.path[1].y - 0.75) < 1e-3)
    }

    @Test
    fun `encode is deterministic`() {
        val a = StrokeBankCodec.encode(sample, 4)
        val b = StrokeBankCodec.encode(sample, 4)
        assertArrayEquals(a, b)
    }

    @Test
    fun `encode rejects too-small maxPoints`() {
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.encode(sample, 1) }
    }

    @Test
    fun `encode rejects a primitive longer than maxPoints`() {
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.encode(sample, 2) }
    }

    @Test
    fun `header rejects undersized buffer`() {
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.header(ByteArray(4)) }
    }

    @Test
    fun `header rejects bad magic`() {
        val bytes = StrokeBankCodec.encode(sample, 4)
        bytes[0] = 0
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.header(bytes) }
    }

    @Test
    fun `header rejects unsupported version`() {
        val bytes = StrokeBankCodec.encode(sample, 4)
        bytes[7] = 99 // low byte of the version int
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.header(bytes) }
    }

    @Test
    fun `header rejects size mismatch`() {
        val bytes = StrokeBankCodec.encode(sample, 4)
        val truncated = bytes.copyOf(bytes.size - 1)
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.header(truncated) }
    }

    @Test
    fun `primitiveAt rejects out-of-range index`() {
        val bytes = StrokeBankCodec.encode(sample, 4)
        assertThrows(IndexOutOfBoundsException::class.java) { StrokeBankCodec.primitiveAt(bytes, -1) }
        assertThrows(IndexOutOfBoundsException::class.java) { StrokeBankCodec.primitiveAt(bytes, 2) }
    }

    @Test
    fun `empty bank encodes and reports zero`() {
        val bytes = StrokeBankCodec.encode(emptyList(), 8)
        assertEquals(0, StrokeBankCodec.count(bytes))
    }

    @Test
    fun `encode handles a primitive that fills maxPoints exactly (no padding)`() {
        val full = StrokePrimitive(1, List(4) { UnitPoint(it / 4.0, it / 4.0) })
        val bytes = StrokeBankCodec.encode(listOf(full), maxPoints = 4)
        assertEquals(4, StrokeBankCodec.primitiveAt(bytes, 0).path.size)
    }

    private fun craftHeader(magic: Int, version: Int, count: Int, maxPoints: Int): ByteArray =
        java.nio.ByteBuffer.allocate(StrokeBankCodec.HEADER_BYTES)
            .order(java.nio.ByteOrder.BIG_ENDIAN)
            .putInt(magic).putInt(version).putInt(count).putInt(maxPoints)
            .array()

    @Test
    fun `header rejects negative count`() {
        val bytes = craftHeader(StrokeBankCodec.MAGIC, StrokeBankCodec.VERSION, -1, 4)
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.header(bytes) }
    }

    @Test
    fun `header rejects bad maxPoints`() {
        val bytes = craftHeader(StrokeBankCodec.MAGIC, StrokeBankCodec.VERSION, 0, 1)
        assertThrows(IllegalArgumentException::class.java) { StrokeBankCodec.header(bytes) }
    }
}
