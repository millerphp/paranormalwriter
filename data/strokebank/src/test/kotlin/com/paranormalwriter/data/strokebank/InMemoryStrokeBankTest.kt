package com.paranormalwriter.data.strokebank

import com.paranormalwriter.core.domain.StrokeBankCodec
import com.paranormalwriter.core.domain.StrokePrimitive
import com.paranormalwriter.core.domain.UnitPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class InMemoryStrokeBankTest {

    private val bytes = StrokeBankCodec.encode(
        listOf(
            StrokePrimitive(0, listOf(UnitPoint(0.0, 0.0), UnitPoint(1.0, 1.0))),
            StrokePrimitive(5, listOf(UnitPoint(0.5, 0.5), UnitPoint(0.25, 0.75), UnitPoint(0.9, 0.1))),
        ),
        maxPoints = 8,
    )

    @Test
    fun `reports size from the asset header`() {
        assertEquals(2, InMemoryStrokeBank(bytes).size)
    }

    @Test
    fun `decodes primitives by index`() {
        val bank = InMemoryStrokeBank(bytes)
        assertEquals(0, bank.primitiveAt(0).familyId)
        assertEquals(5, bank.primitiveAt(1).familyId)
        assertEquals(3, bank.primitiveAt(1).path.size)
    }

    @Test
    fun `rejects out-of-range index`() {
        val bank = InMemoryStrokeBank(bytes)
        assertThrows(IndexOutOfBoundsException::class.java) { bank.primitiveAt(2) }
    }
}
