package com.paranormalwriter.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

class SessionEntitiesTest {

    private fun capture() = Capture(
        id = CaptureId("c1"),
        drawingIndex = 0,
        startOffset = 0.seconds,
        endOffset = 5.seconds,
        imageLocation = "file://x.png",
        format = "image/png",
        size = CanvasSize(720, 720),
        signals = mapOf(SignalId.LIGHT to 0.2),
        activityLevel = ActivityLevel(0.3),
        strokeCount = 12,
    )

    @Test
    fun `capture holds metadata and validates`() {
        val c = capture()
        assertEquals(CaptureId("c1"), c.id)
        assertEquals(0, c.drawingIndex)
        assertEquals(0.seconds, c.startOffset)
        assertEquals(5.seconds, c.endOffset)
        assertEquals("file://x.png", c.imageLocation)
        assertEquals("image/png", c.format)
        assertEquals(CanvasSize(720, 720), c.size)
        assertEquals(0.2, c.signals[SignalId.LIGHT])
        assertEquals(ActivityLevel(0.3), c.activityLevel)
        assertEquals(12, c.strokeCount)
        c.copy()
        assertThrows(IllegalArgumentException::class.java) { c.copy(drawingIndex = -1) }
        assertThrows(IllegalArgumentException::class.java) { c.copy(strokeCount = -1) }
    }

    @Test
    fun `mark holds offset and optional note`() {
        val m = Mark(MarkId("m1"), 3.seconds, "hit")
        assertEquals(MarkId("m1"), m.id)
        assertEquals(3.seconds, m.offset)
        assertEquals("hit", m.note)
        m.copy()
    }

    @Test
    fun `logs carry their session and ordered contents`() {
        val sl = StrokeLog(SessionId("s"), emptyList())
        assertEquals(SessionId("s"), sl.sessionId)
        assertTrue(sl.strokes.isEmpty())
        sl.copy()
        val cl = CaptureLog(SessionId("s"), listOf(capture()))
        assertEquals(1, cl.captures.size)
        assertEquals(SessionId("s"), cl.sessionId)
        cl.copy()
    }

    @Test
    fun `session active state and validation`() {
        val active = Session(SessionId("s"), Instant.EPOCH, null, 0)
        assertTrue(active.isActive)
        assertEquals(SessionId("s"), active.id)
        assertEquals(Instant.EPOCH, active.startedAt)
        assertEquals(null, active.endedAt)
        assertEquals(0, active.drawingCount)
        active.copy()
        val ended = active.copy(endedAt = Instant.EPOCH.plusSeconds(10), drawingCount = 3)
        assertFalse(ended.isActive)
        assertEquals(Instant.EPOCH.plusSeconds(10), ended.endedAt)
        assertEquals(3, ended.drawingCount)
        assertThrows(IllegalArgumentException::class.java) { active.copy(drawingCount = -1) }
    }

    @Test
    fun `capture result variants`() {
        val saved = CaptureResult.Saved(capture())
        assertEquals(0, saved.capture.drawingIndex)
        saved.copy()
        val absent = CaptureResult.Absent(CaptureUnavailable.STORAGE_UNAVAILABLE)
        assertEquals(CaptureUnavailable.STORAGE_UNAVAILABLE, absent.reason)
        absent.copy()
        assertEquals(2, CaptureUnavailable.entries.size)
        assertEquals(CaptureUnavailable.ENCODER_ERROR, CaptureUnavailable.valueOf("ENCODER_ERROR"))
    }

    @Test
    fun `value-class id getters via reflection`() {
        assertEquals("s", SessionId::class.java.getDeclaredMethod("getValue").invoke(SessionId("s")))
        assertEquals("c", CaptureId::class.java.getDeclaredMethod("getValue").invoke(CaptureId("c")))
        assertEquals("m", MarkId::class.java.getDeclaredMethod("getValue").invoke(MarkId("m")))
    }
}
