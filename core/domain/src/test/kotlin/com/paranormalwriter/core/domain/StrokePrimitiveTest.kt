package com.paranormalwriter.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class StrokePrimitiveTest {

    @Test
    fun `unit point accepts boundary values`() {
        assertEquals(0.0, UnitPoint(0.0, 1.0).x)
        assertEquals(1.0, UnitPoint(0.0, 1.0).y)
    }

    @Test
    fun `unit point rejects x out of range`() {
        assertThrows(IllegalArgumentException::class.java) { UnitPoint(-0.01, 0.5) }
        assertThrows(IllegalArgumentException::class.java) { UnitPoint(1.01, 0.5) }
    }

    @Test
    fun `unit point rejects y out of range`() {
        assertThrows(IllegalArgumentException::class.java) { UnitPoint(0.5, -0.01) }
        assertThrows(IllegalArgumentException::class.java) { UnitPoint(0.5, 1.01) }
    }

    @Test
    fun `stroke primitive holds family and path`() {
        val p = StrokePrimitive(3, listOf(UnitPoint(0.0, 0.0), UnitPoint(1.0, 1.0)))
        assertEquals(3, p.familyId)
        assertEquals(2, p.path.size)
    }

    @Test
    fun `stroke primitive rejects negative family`() {
        assertThrows(IllegalArgumentException::class.java) {
            StrokePrimitive(-1, listOf(UnitPoint(0.0, 0.0), UnitPoint(1.0, 1.0)))
        }
    }

    @Test
    fun `stroke primitive rejects too few points`() {
        assertThrows(IllegalArgumentException::class.java) {
            StrokePrimitive(0, listOf(UnitPoint(0.0, 0.0)))
        }
    }
}
