package com.paranormalwriter.data.persistence

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.StrokeId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * On-device Room round-trip for the persistence adapters (ADR 014). Uses an
 * in-memory database. Excluded from the JaCoCo gate; proves the excluded Room
 * adapters wire correctly to the gated mappers — append/read ordering, grouping by
 * drawingIndex, capture round-trip, and FK cascade delete.
 */
@RunWith(AndroidJUnit4::class)
class RoomStoresInstrumentedTest {

    private lateinit var db: SessionDatabase
    private lateinit var sessions: RoomSessionStore
    private lateinit var strokes: RoomStrokeLogStore
    private lateinit var captures: RoomCaptureStore
    private val ids = AtomicInteger(0)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SessionDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        sessions = RoomSessionStore(db.sessionDao()) {
            SessionId("s-" + ids.incrementAndGet())
        }
        strokes = RoomStrokeLogStore(db.sessionDao())
        captures = RoomCaptureStore(db.sessionDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun placement(base: Double): Map<PlacementId, Double> =
        PlacementId.entries.associateWith { base }

    private fun stroke(id: String, drawingIndex: Int, offset: Duration) = SelectedStroke(
        id = StrokeId(id),
        offset = offset,
        drawingIndex = drawingIndex,
        bankIndex = 1,
        placement = placement(0.5),
        signals = mapOf(SignalId.LIGHT to 0.3),
        activityLevel = ActivityLevel(0.2),
    )

    private fun capture(id: String, drawingIndex: Int, start: Duration) = Capture(
        id = CaptureId(id),
        drawingIndex = drawingIndex,
        startOffset = start,
        endOffset = start + 2.seconds,
        imageLocation = "/data/$id.png",
        format = "image/png",
        size = CanvasSize(320, 240),
        signals = mapOf(SignalId.AUDIO_RMS to 0.4),
        activityLevel = ActivityLevel(0.1),
        strokeCount = 5,
    )

    @Test
    fun create_finalize_list_delete_roundtrip() = runBlocking {
        val start = Instant.ofEpochMilli(1_000)
        val session = sessions.create(start)
        assertEquals(start, session.startedAt)
        assertNull(session.endedAt)
        assertEquals(0, session.drawingCount)

        val end = Instant.ofEpochMilli(61_000)
        sessions.finalize(session.id, end, drawingCount = 4)
        val listed = sessions.list().single()
        assertEquals(end, listed.endedAt)
        assertEquals(4, listed.drawingCount)

        sessions.delete(session.id)
        assertTrue(sessions.list().isEmpty())
    }

    @Test
    fun append_orders_stroke_log_by_offset() = runBlocking {
        val session = sessions.create(Instant.ofEpochMilli(0))
        strokes.append(session.id, stroke("k-2", drawingIndex = 0, offset = 2.seconds))
        strokes.append(session.id, stroke("k-1", drawingIndex = 0, offset = 1.seconds))
        val log = strokes.strokeLogOf(session.id)
        assertEquals(listOf("k-1", "k-2"), log.strokes.map { it.id.value })
        assertEquals(stroke("k-1", 0, 1.seconds), log.strokes.first())
    }

    @Test
    fun strokes_grouped_by_drawing_index() = runBlocking {
        val session = sessions.create(Instant.ofEpochMilli(0))
        strokes.append(session.id, stroke("k-a", drawingIndex = 1, offset = 3.seconds))
        strokes.append(session.id, stroke("k-b", drawingIndex = 0, offset = 1.seconds))
        strokes.append(session.id, stroke("k-c", drawingIndex = 1, offset = 1.seconds))
        val drawing1 = strokes.strokesOf(session.id, drawingIndex = 1)
        assertEquals(listOf("k-c", "k-a"), drawing1.map { it.id.value })
        assertEquals(listOf("k-b"), strokes.strokesOf(session.id, 0).map { it.id.value })
    }

    @Test
    fun stroke_log_of_unknown_session_is_empty() = runBlocking {
        assertTrue(strokes.strokeLogOf(SessionId("missing")).strokes.isEmpty())
    }

    @Test
    fun capture_roundtrip_and_log_ordering() = runBlocking {
        val session = sessions.create(Instant.ofEpochMilli(0))
        captures.add(session.id, capture("c-2", drawingIndex = 1, start = 5.seconds))
        captures.add(session.id, capture("c-1", drawingIndex = 0, start = 1.seconds))
        val log = captures.captureLogOf(session.id)
        assertEquals(listOf("c-1", "c-2"), log.captures.map { it.id.value })
        assertEquals(capture("c-1", 0, 1.seconds), captures.capture(session.id, CaptureId("c-1")))
        assertNull(captures.capture(session.id, CaptureId("missing")))
    }

    @Test
    fun delete_session_cascades_to_strokes_captures_and_marks() = runBlocking {
        val session = sessions.create(Instant.ofEpochMilli(0))
        strokes.append(session.id, stroke("k-1", 0, 1.seconds))
        captures.add(session.id, capture("c-1", 0, 1.seconds))
        sessions.addMark(session.id, Mark(MarkId("m-1"), 1.seconds, "note"))

        sessions.delete(session.id)

        assertTrue(strokes.strokeLogOf(session.id).strokes.isEmpty())
        assertTrue(captures.captureLogOf(session.id).captures.isEmpty())
        assertTrue(sessions.marksOf(session.id).isEmpty())
    }

    @Test
    fun marks_roundtrip_ordered_by_offset() = runBlocking {
        val session = sessions.create(Instant.ofEpochMilli(0))
        sessions.addMark(session.id, Mark(MarkId("m-2"), 2.seconds, "b"))
        sessions.addMark(session.id, Mark(MarkId("m-1"), 1.seconds, null))
        val marks = sessions.marksOf(session.id)
        assertEquals(listOf("m-1", "m-2"), marks.map { it.id.value })
        assertNull(marks[0].note)
        sessions.deleteMark(session.id, MarkId("m-1"))
        assertEquals(listOf("m-2"), sessions.marksOf(session.id).map { it.id.value })
    }
}
