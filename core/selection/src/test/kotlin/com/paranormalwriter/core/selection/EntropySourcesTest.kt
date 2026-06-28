package com.paranormalwriter.core.selection

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EntropySourcesTest {

    @Test
    fun `seedable source is reproducible`() {
        val a = SeedableEntropySource(42)
        val b = SeedableEntropySource(42)
        repeat(5) { assertEquals(a.nextUnitDouble(), b.nextUnitDouble()) }
    }

    @Test
    fun `seedable values and dither stay in range`() {
        val e = SeedableEntropySource(7)
        repeat(200) {
            assertTrue(e.nextUnitDouble() in 0.0..<1.0)
            val d = e.dither(0.3)
            assertTrue(d in -0.3..0.3, "dither $d out of range")
        }
    }

    @Test
    fun `secure-random source produces bounded values`() {
        val e = SecureRandomEntropySource()
        repeat(50) {
            assertTrue(e.nextUnitDouble() in 0.0..<1.0)
            assertTrue(e.dither(0.5) in -0.5..0.5)
        }
    }
}
