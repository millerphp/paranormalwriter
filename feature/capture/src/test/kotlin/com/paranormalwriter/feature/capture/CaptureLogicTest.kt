package com.paranormalwriter.feature.capture

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalSnapshot
import com.paranormalwriter.core.domain.StrokeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class CaptureLogicTest {

    private fun stroke(offsetMs: Long, drawingIndex: Int, bankIndex: Int): SelectedStroke =
        SelectedStroke(
            id = StrokeId("s-$offsetMs"),
            offset = offsetMs.milliseconds,
            drawingIndex = drawingIndex,
            bankIndex = bankIndex,
            placement = PlacementId.entries.associateWith { 0.5 },
            signals = mapOf(SignalId.LIGHT to 0.4),
            activityLevel = ActivityLevel(0.2),
        )

    private fun drawing(index: Int, strokeCount: Int): Drawing =
        Drawing(
            index = index,
            strokes = (0 until strokeCount).map { stroke(it * 100L, index, it) },
        )

    // --- CaptureLocator ---

    @Test
    fun `locator exposes png mime and extension`() {
        assertEquals("image/png", CaptureLocator.MIME)
        assertEquals("png", CaptureLocator.EXTENSION)
    }

    @Test
    fun `locator directory is namespaced by session`() {
        assertEquals("captures/abc", CaptureLocator.directory(SessionId("abc")))
    }

    @Test
    fun `locator file name combines drawing index and end offset`() {
        assertEquals("3-1500.png", CaptureLocator.fileName(3, 1_500.milliseconds))
    }

    @Test
    fun `locator relative path joins directory and file name`() {
        assertEquals(
            "captures/abc/3-1500.png",
            CaptureLocator.relativePath(SessionId("abc"), 3, 1_500.milliseconds),
        )
    }

    // --- CaptureAssembly ---

    @Test
    fun `capture id is deterministic from session and drawing index`() {
        val sid = SessionId("s1")
        assertEquals("s1-2", CaptureAssembly.captureId(sid, 2).value)
        assertEquals(
            CaptureAssembly.captureId(sid, 2),
            CaptureAssembly.captureId(sid, 2),
        )
        assertNotEquals(
            CaptureAssembly.captureId(sid, 2),
            CaptureAssembly.captureId(sid, 3),
        )
    }

    @Test
    fun `assembler builds a capture from inputs and a written locator`() {
        val readings = SignalSnapshot(
            capturedAt = Instant.EPOCH,
            signals = mapOf(SignalId.LIGHT to 0.3, SignalId.MAGNETOMETER_MAGNITUDE to 0.6),
        )
        val drawing = drawing(index = 2, strokeCount = 4)
        val capture = CaptureAssembly.assemble(
            sessionId = SessionId("s1"),
            drawingIndex = 2,
            drawing = drawing,
            startOffset = 1_000.milliseconds,
            endOffset = 5_000.milliseconds,
            location = "/data/captures/s1/2-5000.png",
            size = CanvasSize(640, 480),
            readings = readings,
            activity = ActivityLevel(0.25),
        )

        assertEquals("s1-2", capture.id.value)
        assertEquals(2, capture.drawingIndex)
        assertEquals(1_000.milliseconds, capture.startOffset)
        assertEquals(5_000.milliseconds, capture.endOffset)
        assertEquals("/data/captures/s1/2-5000.png", capture.imageLocation)
        assertEquals("image/png", capture.format)
        assertEquals(CanvasSize(640, 480), capture.size)
        assertEquals(0.3, capture.signals[SignalId.LIGHT])
        assertEquals(0.6, capture.signals[SignalId.MAGNETOMETER_MAGNITUDE])
        assertEquals(ActivityLevel(0.25), capture.activityLevel)
        assertEquals(4, capture.strokeCount)
    }

    @Test
    fun `assembler reports zero stroke count for an empty drawing`() {
        val capture = CaptureAssembly.assemble(
            sessionId = SessionId("s2"),
            drawingIndex = 0,
            drawing = Drawing(index = 0, strokes = emptyList()),
            startOffset = Duration.ZERO,
            endOffset = Duration.ZERO,
            location = "/data/captures/s2/0-0.png",
            size = CanvasSize(10, 10),
            readings = SignalSnapshot(Instant.EPOCH, emptyMap()),
            activity = ActivityLevel(0.0),
        )
        assertEquals(0, capture.strokeCount)
        assertEquals(emptyMap<SignalId, Double>(), capture.signals)
    }
}
