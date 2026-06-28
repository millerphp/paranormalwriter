package com.paranormalwriter.data.persistence

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.StrokeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class PersistenceMappersTest {

    private val start = Instant.ofEpochMilli(1_000)
    private val end = Instant.ofEpochMilli(61_000)

    private fun placementOf(base: Double): Map<PlacementId, Double> =
        PlacementId.entries.associateWith { base }

    // --- Session ---------------------------------------------------------

    @Test
    fun `finalized session round-trips domain to row to domain`() {
        val session = Session(SessionId("s-1"), start, end, drawingCount = 7)
        val row = PersistenceMappers.sessionToRow(session)
        assertEquals("s-1", row.id)
        assertEquals(1_000L, row.startedAtEpochMillis)
        assertEquals(61_000L, row.endedAtEpochMillis)
        assertEquals(7, row.drawingCount)
        assertEquals(session, PersistenceMappers.rowToSession(row))
    }

    @Test
    fun `active session maps null endedAt`() {
        val session = Session(SessionId("s-1"), start, endedAt = null, drawingCount = 0)
        val row = PersistenceMappers.sessionToRow(session)
        assertNull(row.endedAtEpochMillis)
        assertEquals(session, PersistenceMappers.rowToSession(row))
    }

    // --- Selected Stroke -------------------------------------------------

    @Test
    fun `stroke round-trips domain to row to domain`() {
        val stroke = SelectedStroke(
            id = StrokeId("k-1"),
            offset = 1_500.milliseconds,
            drawingIndex = 2,
            bankIndex = 42,
            placement = placementOf(0.3),
            signals = mapOf(SignalId.LIGHT to 0.4, SignalId.AUDIO_RMS to 0.1),
            activityLevel = ActivityLevel(0.6),
        )
        val row = PersistenceMappers.strokeToRow(SessionId("s-1"), stroke)
        assertEquals("k-1", row.id)
        assertEquals("s-1", row.sessionId)
        assertEquals(2, row.drawingIndex)
        assertEquals(42, row.bankIndex)
        assertEquals(1_500_000_000L, row.offsetNanos)
        assertEquals(0.6, row.activityLevel, 0.0)
        assertEquals(stroke, PersistenceMappers.rowToStroke(row))
    }

    @Test
    fun `stroke with empty signals round-trips`() {
        val stroke = SelectedStroke(
            id = StrokeId("k-2"),
            offset = 0.seconds,
            drawingIndex = 0,
            bankIndex = 0,
            placement = placementOf(0.0),
            signals = emptyMap(),
            activityLevel = ActivityLevel(0.0),
        )
        val row = PersistenceMappers.strokeToRow(SessionId("s-1"), stroke)
        assertEquals("", row.signalsEncoded)
        assertEquals(stroke, PersistenceMappers.rowToStroke(row))
    }

    // --- Capture ---------------------------------------------------------

    @Test
    fun `capture round-trips domain to row to domain`() {
        val capture = Capture(
            id = CaptureId("c-1"),
            drawingIndex = 3,
            startOffset = 1.seconds,
            endOffset = 9.seconds,
            imageLocation = "/data/drawings/c-1.png",
            format = "image/png",
            size = CanvasSize(640, 480),
            signals = mapOf(SignalId.MAGNETOMETER_MAGNITUDE to 0.2),
            activityLevel = ActivityLevel(0.15),
            strokeCount = 12,
        )
        val row = PersistenceMappers.captureToRow(SessionId("s-1"), capture)
        assertEquals("c-1", row.id)
        assertEquals("s-1", row.sessionId)
        assertEquals(3, row.drawingIndex)
        assertEquals(1_000_000_000L, row.startOffsetNanos)
        assertEquals(9_000_000_000L, row.endOffsetNanos)
        assertEquals("/data/drawings/c-1.png", row.imageLocation)
        assertEquals("image/png", row.format)
        assertEquals(640, row.width)
        assertEquals(480, row.height)
        assertEquals(0.15, row.activityLevel, 0.0)
        assertEquals(12, row.strokeCount)
        assertEquals(capture, PersistenceMappers.rowToCapture(row))
    }

    // --- Mark ------------------------------------------------------------

    @Test
    fun `mark round-trips domain to row to domain`() {
        val mark = Mark(MarkId("m-1"), 5.seconds, "anomaly")
        val row = PersistenceMappers.markToRow(SessionId("s-1"), mark)
        assertEquals("m-1", row.id)
        assertEquals("s-1", row.sessionId)
        assertEquals(5_000_000_000L, row.offsetNanos)
        assertEquals("anomaly", row.note)
        assertEquals(mark, PersistenceMappers.rowToMark(row))
    }

    @Test
    fun `mark with null note round-trips`() {
        val mark = Mark(MarkId("m-1"), 5.seconds, null)
        val row = PersistenceMappers.markToRow(SessionId("s-1"), mark)
        assertNull(row.note)
        assertEquals(mark, PersistenceMappers.rowToMark(row))
    }

    // --- Aggregates ------------------------------------------------------

    @Test
    fun `stroke log orders strokes ascending by offset regardless of input order`() {
        val rows = listOf(
            strokeRow("k-3", drawingIndex = 0, offset = 3.seconds),
            strokeRow("k-1", drawingIndex = 0, offset = 1.seconds),
            strokeRow("k-2", drawingIndex = 1, offset = 2.seconds),
        )
        val log = PersistenceMappers.rowsToStrokeLog(SessionId("s-1"), rows)
        assertEquals(SessionId("s-1"), log.sessionId)
        assertEquals(listOf("k-1", "k-2", "k-3"), log.strokes.map { it.id.value })
    }

    @Test
    fun `empty stroke rows yield empty stroke log`() {
        val log = PersistenceMappers.rowsToStrokeLog(SessionId("s-1"), emptyList())
        assertEquals(emptyList<SelectedStroke>(), log.strokes)
    }

    @Test
    fun `strokes of drawing filters by index and orders by offset`() {
        val rows = listOf(
            strokeRow("k-3", drawingIndex = 1, offset = 3.seconds),
            strokeRow("k-1", drawingIndex = 0, offset = 5.seconds),
            strokeRow("k-2", drawingIndex = 1, offset = 1.seconds),
        )
        val strokes = PersistenceMappers.rowsToStrokesOfDrawing(rows, drawingIndex = 1)
        assertEquals(listOf("k-2", "k-3"), strokes.map { it.id.value })
    }

    @Test
    fun `capture log orders captures ascending by start offset`() {
        val rows = listOf(
            captureRow("c-2", startOffset = 5.seconds),
            captureRow("c-1", startOffset = 1.seconds),
        )
        val log = PersistenceMappers.rowsToCaptureLog(SessionId("s-1"), rows)
        assertEquals(SessionId("s-1"), log.sessionId)
        assertEquals(listOf("c-1", "c-2"), log.captures.map { it.id.value })
    }

    @Test
    fun `marks ordered ascending by offset`() {
        val rows = listOf(
            MarkRow("m-2", "s-1", 2.seconds.inWholeNanoseconds, "b"),
            MarkRow("m-1", "s-1", 1.seconds.inWholeNanoseconds, "a"),
        )
        val marks = PersistenceMappers.rowsToMarks(rows)
        assertEquals(listOf("a", "b"), marks.map { it.note })
    }

    @Test
    fun `sessions ordered newest started first`() {
        val rows = listOf(
            SessionRow("old", 1_000, null, 0),
            SessionRow("new", 9_000, null, 3),
        )
        val sessions = PersistenceMappers.rowsToSessions(rows)
        assertEquals(listOf("new", "old"), sessions.map { it.id.value })
    }

    private fun strokeRow(id: String, drawingIndex: Int, offset: kotlin.time.Duration) = StrokeRow(
        id = id,
        sessionId = "s-1",
        drawingIndex = drawingIndex,
        bankIndex = 1,
        offsetNanos = offset.inWholeNanoseconds,
        placementEncoded = MapCodec.encode(PlacementId.entries.associateWith { 0.5 }),
        signalsEncoded = "",
        activityLevel = 0.0,
    )

    private fun captureRow(id: String, startOffset: kotlin.time.Duration) = CaptureRow(
        id = id,
        sessionId = "s-1",
        drawingIndex = 0,
        startOffsetNanos = startOffset.inWholeNanoseconds,
        endOffsetNanos = (startOffset + 1.seconds).inWholeNanoseconds,
        imageLocation = "/p/$id.png",
        format = "image/png",
        width = 10,
        height = 10,
        signalsEncoded = "",
        activityLevel = 0.0,
        strokeCount = 1,
    )
}
