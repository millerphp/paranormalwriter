package com.paranormalwriter.tools.strokebank

import com.paranormalwriter.core.domain.StrokeBankCodec
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StrokeFamiliesTest {

    private val bank = StrokeFamilies.enumerate()

    @Test
    fun `enumeration is non-trivial and deterministic`() {
        assertTrue(bank.size > 200, "expected a rich bank, got ${bank.size}")
        val again = StrokeFamilies.enumerate()
        // Encoding both must be byte-identical (the determinism contract, ADR 015).
        val a = StrokeBankCodec.encode(bank, StrokeFamilies.MAX_POINTS)
        val b = StrokeBankCodec.encode(again, StrokeFamilies.MAX_POINTS)
        assertArrayEquals(a, b)
    }

    @Test
    fun `every primitive is bounded and within max points`() {
        for (p in bank) {
            assertTrue(p.path.size in 2..StrokeFamilies.MAX_POINTS, "bad point count ${p.path.size}")
            for (pt in p.path) {
                assertTrue(pt.x in 0.0..1.0 && pt.y in 0.0..1.0, "point out of box: $pt")
            }
        }
    }

    @Test
    fun `all six families are represented`() {
        val families = bank.map { it.familyId }.toSet()
        assertEquals(
            setOf(
                StrokeFamilies.FAMILY_SEGMENT,
                StrokeFamilies.FAMILY_ARC,
                StrokeFamilies.FAMILY_SCURVE,
                StrokeFamilies.FAMILY_LOOP,
                StrokeFamilies.FAMILY_ZIGZAG,
                StrokeFamilies.FAMILY_SPIRAL,
            ),
            families,
        )
    }

    @Test
    fun `round trips through the codec by index`() {
        val bytes = StrokeBankCodec.encode(bank, StrokeFamilies.MAX_POINTS)
        assertEquals(bank.size, StrokeBankCodec.count(bytes))
        val last = bank.size - 1
        assertEquals(bank[last].familyId, StrokeBankCodec.primitiveAt(bytes, last).familyId)
        assertEquals(bank[0].path.size, StrokeBankCodec.primitiveAt(bytes, 0).path.size)
    }
}
