package com.paranormalwriter.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

class DrawingModelsTest {

    private fun fullPlacement(): Map<PlacementId, Double> =
        PlacementId.entries.associateWith { 0.5 }

    @Test
    fun `signal snapshot accepts normalized values and rejects out of range`() {
        SignalSnapshot(Instant.EPOCH, mapOf(SignalId.LIGHT to 0.0, SignalId.AUDIO_RMS to 0.99))
        SignalSnapshot(Instant.EPOCH, emptyMap())
        assertThrows(IllegalArgumentException::class.java) {
            SignalSnapshot(Instant.EPOCH, mapOf(SignalId.LIGHT to 1.0))
        }
    }

    @Test
    fun `activity level bounds`() {
        assertEquals(0.0, ActivityLevel(0.0).value)
        assertThrows(IllegalArgumentException::class.java) { ActivityLevel(1.0) }
        assertThrows(IllegalArgumentException::class.java) { ActivityLevel(-0.1) }
    }

    @Test
    fun `canvas size must be positive`() {
        assertEquals(720, CanvasSize(720, 720).width)
        assertThrows(IllegalArgumentException::class.java) { CanvasSize(0, 10) }
        assertThrows(IllegalArgumentException::class.java) { CanvasSize(10, -1) }
    }

    @Test
    fun `palette stop position bounds`() {
        assertEquals(0xFF00FF00.toInt(), PaletteStop(0.5, 0xFF00FF00.toInt()).argb)
        assertThrows(IllegalArgumentException::class.java) { PaletteStop(1.5, 0) } // above
        assertThrows(IllegalArgumentException::class.java) { PaletteStop(-0.1, 0) } // below
    }

    @Test
    fun `exercises generated accessors for full coverage`() {
        val snap = SignalSnapshot(Instant.EPOCH, mapOf(SignalId.LIGHT to 0.1))
        assertEquals(Instant.EPOCH, snap.capturedAt)
        assertTrue(snap.signals.isNotEmpty())
        assertEquals(0.3, PaletteStop(0.3, 0xFF010203.toInt()).position)
        assertEquals(0.0, PlacementRange(0.0, 1.0).min)
        val s = SelectedStroke(
            StrokeId("z"), 2.seconds, 1, 4, fullPlacement(),
            mapOf(SignalId.LIGHT to 0.2), ActivityLevel(0.1),
        )
        // Direct property reads invoke each (non-inlined) data-class getter.
        assertEquals(StrokeId("z"), s.id)
        assertEquals(2.seconds, s.offset)
        assertEquals(1, s.drawingIndex)
        assertEquals(4, s.bankIndex)
        assertTrue(s.placement.isNotEmpty())
        assertTrue(s.signals.isNotEmpty())
        assertEquals(ActivityLevel(0.1), s.activityLevel)
        assertEquals(1, Drawing(0, listOf(s)).strokes.size)
        FrameBuffer(CanvasSize(2, 2)).size
        assertTrue(SignalId.entries.isNotEmpty())
        // Kotlin inlines `.value` on value classes, so reach the synthetic boxed
        // getters via reflection (the approach used across the suite).
        val al = ActivityLevel::class.java.getDeclaredMethod("getValue").invoke(ActivityLevel(0.4))
        assertEquals(0.4, al as Double, 0.0)
        assertEquals("a", StrokeId::class.java.getDeclaredMethod("getValue").invoke(StrokeId("a")))
    }

    @Test
    fun `placement range ordering`() {
        assertEquals(1.0, PlacementRange(0.0, 1.0).max)
        assertThrows(IllegalArgumentException::class.java) { PlacementRange(1.0, 0.0) }
    }

    @Test
    fun `selected stroke requires full placement and non-negative indices`() {
        val s = SelectedStroke(
            id = StrokeId("s1"),
            offset = 1.seconds,
            drawingIndex = 0,
            bankIndex = 3,
            placement = fullPlacement(),
            signals = mapOf(SignalId.LIGHT to 0.2),
            activityLevel = ActivityLevel(0.3),
        )
        assertEquals(0.5, s.place(PlacementId.SIZE))

        assertThrows(IllegalArgumentException::class.java) {
            s.copy(placement = fullPlacement() - PlacementId.HUE)
        }
        assertThrows(IllegalArgumentException::class.java) { s.copy(bankIndex = -1) }
        assertThrows(IllegalArgumentException::class.java) { s.copy(drawingIndex = -1) }
    }

    @Test
    fun `drawing index non-negative`() {
        assertEquals(2, Drawing(2, emptyList()).index)
        assertThrows(IllegalArgumentException::class.java) { Drawing(-1, emptyList()) }
    }

    @Test
    fun `frame buffer fills and indexes row-major`() {
        val fb = FrameBuffer(CanvasSize(3, 2))
        assertEquals(6, fb.pixels.size)
        fb.fill(0xFFFFFFFF.toInt())
        assertEquals(0xFFFFFFFF.toInt(), fb[2, 1])
        fb[1, 0] = 0xFF112233.toInt()
        assertEquals(0xFF112233.toInt(), fb.pixels[1])
    }
}
