package com.paranormalwriter.feature.session

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.CaptureResult
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.CaptureUnavailable
import com.paranormalwriter.core.domain.CaptureWriter
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.DrawingPreset
import com.paranormalwriter.core.domain.EntropySource
import com.paranormalwriter.core.domain.PaletteStop
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.PlacementRange
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SessionStore
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalSnapshot
import com.paranormalwriter.core.domain.SignalSnapshotProvider
import com.paranormalwriter.core.domain.StrokeBank
import com.paranormalwriter.core.domain.StrokeId
import com.paranormalwriter.core.domain.StrokeLog
import com.paranormalwriter.core.domain.StrokeLogStore
import com.paranormalwriter.core.domain.StrokePrimitive
import com.paranormalwriter.core.domain.UnitPoint
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Pure unit tests for the live Writer-Session loop (F-001/F-002/F-004,
 * M6/ADR 002/004/007/008). Gated to 100% INSTRUCTION with virtual time + fakes:
 * start creates a Session and resets accumulation; frames pull/append/accumulate
 * strokes; an Activity Lull (or stroke cap) completes a Drawing → CaptureWriter →
 * Capture Store; an Absent Capture is surfaced but the loop continues; stop
 * finalizes a non-empty in-progress Drawing and the Session. Plus SessionRecovery
 * (F-001), idempotency, and scope-cancel ending the loop.
 */
class SessionCoordinatorTest {

    // --- Tuning constants (named; no magic numbers) ---
    private companion object {
        const val INTERVAL_MS = 1_000L // fixed generation interval (T_min == T_max)
        const val DWELL_MS = 1_500L // quiet dwell > one interval, < two
        const val MAX_STROKES = 3
        const val BANK_SIZE = 10
        val QUIET = ActivityLevel(0.05)
        val BUSY = ActivityLevel(0.9)
        val QUIET_THRESHOLD = 0.1
    }

    /** A preset with a fixed interval and a tunable lull, so timing is deterministic. */
    private class FakePreset(
        override val maxStrokesPerDrawing: Int = MAX_STROKES,
        override val quietThreshold: Double = QUIET_THRESHOLD,
    ) : DrawingPreset {
        override val canvasSize = CanvasSize(4, 4)
        override val inkPalette = listOf(PaletteStop(0.0, 0xFF000000.toInt()))
        override fun indexWeight(signal: SignalId): Double = 1.0
        override val indexDither = 0.0
        override fun base(p: PlacementId): Double = 0.5
        override fun range(p: PlacementId): PlacementRange = PlacementRange(0.0, 1.0)
        override fun placementWeight(p: PlacementId, signal: SignalId): Double = 0.0
        override val placementDither = 0.0
        override val minInterval: Duration = INTERVAL_MS.milliseconds
        override val maxInterval: Duration = INTERVAL_MS.milliseconds
        override val rateJitter: Duration = Duration.ZERO
        override val quietDwell: Duration = DWELL_MS.milliseconds
        override val activityWindow: Duration = 1.seconds
    }

    /** Zero-dither entropy: deterministic selection + zero jitter. */
    private object ZeroEntropy : EntropySource {
        override fun nextUnitDouble(): Double = 0.0
        override fun dither(magnitude: Double): Double = 0.0
    }

    private object FakeBank : StrokeBank {
        override val size: Int = BANK_SIZE
        override fun primitiveAt(index: Int): StrokePrimitive =
            StrokePrimitive(0, listOf(UnitPoint(0.0, 0.0), UnitPoint(1.0, 1.0)))
    }

    /** Returns the queued activity sequence, repeating the last value once drained. */
    private class FakeProvider(
        private val activities: ArrayDeque<ActivityLevel>,
        val snapshot: SignalSnapshot = SignalSnapshot(Instant.EPOCH, mapOf(SignalId.LIGHT to 0.3)),
    ) : SignalSnapshotProvider {
        override val hasLiveSignals: Boolean = true
        private var last: ActivityLevel = activities.firstOrNull() ?: QUIET
        override fun currentSnapshot(): SignalSnapshot = snapshot
        override fun activityLevel(): ActivityLevel {
            if (activities.isNotEmpty()) last = activities.removeFirst()
            return last
        }
    }

    /** Records appended strokes and serves them back per Session. */
    private class FakeStrokeLog : StrokeLogStore {
        val appended = mutableListOf<Pair<SessionId, SelectedStroke>>()
        override suspend fun append(session: SessionId, stroke: SelectedStroke) {
            appended += session to stroke
        }
        override suspend fun strokeLogOf(session: SessionId): StrokeLog =
            StrokeLog(session, appended.filter { it.first == session }.map { it.second })
        override suspend fun strokesOf(session: SessionId, drawingIndex: Int): List<SelectedStroke> =
            strokeLogOf(session).strokes.filter { it.drawingIndex == drawingIndex }
    }

    /** Records added Captures per Session. */
    private class FakeCaptureStore : CaptureStore {
        val added = mutableListOf<Pair<SessionId, Capture>>()
        override suspend fun add(session: SessionId, capture: Capture) { added += session to capture }
        override suspend fun captureLogOf(session: SessionId): CaptureLog =
            CaptureLog(session, added.filter { it.first == session }.map { it.second })
        override suspend fun capture(session: SessionId, capture: CaptureId): Capture? =
            added.firstOrNull { it.first == session && it.second.id == capture }?.second
        override suspend fun deleteForSession(session: SessionId) { added.removeAll { it.first == session } }
    }

    /** Records create/finalize and stores Sessions; seedable for recovery tests. */
    private class FakeSessionStore(seed: List<Session> = emptyList()) : SessionStore {
        val sessions = linkedMapOf<String, Session>()
        val finalized = mutableListOf<Triple<SessionId, Instant, Int>>()
        private val ids = AtomicInteger(0)
        init { seed.forEach { sessions[it.id.value] = it } }
        override suspend fun create(startedAt: Instant): Session {
            val session = Session(SessionId("s-${ids.incrementAndGet()}"), startedAt, null, 0)
            sessions[session.id.value] = session
            return session
        }
        override suspend fun finalize(session: SessionId, endedAt: Instant, drawingCount: Int) {
            finalized += Triple(session, endedAt, drawingCount)
        }
        override suspend fun list(): List<Session> = sessions.values.toList()
        override suspend fun delete(session: SessionId) { sessions.remove(session.value) }
        override suspend fun addMark(session: SessionId, mark: Mark) {}
        override suspend fun marksOf(session: SessionId): List<Mark> = emptyList()
        override suspend fun deleteMark(session: SessionId, mark: MarkId) {}
    }

    /** A writer returning a configurable [result] (Saved by default), counting calls. */
    private class FakeCaptureWriter(
        private val resultFor: (Int) -> CaptureResult = { saved(it) },
    ) : CaptureWriter {
        val calls = mutableListOf<Drawing>()
        override suspend fun write(
            sessionId: SessionId,
            drawingIndex: Int,
            drawing: Drawing,
            startOffset: Duration,
            endOffset: Duration,
            readings: SignalSnapshot,
            activity: ActivityLevel,
        ): CaptureResult {
            calls += drawing
            return resultFor(drawingIndex)
        }
        companion object {
            fun saved(index: Int): CaptureResult = CaptureResult.Saved(
                Capture(
                    id = CaptureId("c-$index"),
                    drawingIndex = index,
                    startOffset = Duration.ZERO,
                    endOffset = 1.seconds,
                    imageLocation = "/img/$index.png",
                    format = "image/png",
                    size = CanvasSize(4, 4),
                    signals = emptyMap(),
                    activityLevel = ActivityLevel(0.0),
                    strokeCount = 1,
                ),
            )
        }
    }

    private fun coordinator(
        provider: SignalSnapshotProvider,
        writer: CaptureWriter = FakeCaptureWriter(),
        sessionStore: FakeSessionStore = FakeSessionStore(),
        strokeLog: FakeStrokeLog = FakeStrokeLog(),
        captureStore: FakeCaptureStore = FakeCaptureStore(),
        preset: DrawingPreset = FakePreset(),
        now: () -> Instant,
    ) = SessionCoordinator(
        snapshotProvider = provider,
        preset = preset,
        bank = FakeBank,
        entropy = ZeroEntropy,
        captureWriter = writer,
        sessionStore = sessionStore,
        strokeLogStore = strokeLog,
        captureStore = captureStore,
        now = now,
    )

    // ------------------------------------------------------------------ tests

    @Test
    fun `start creates a session and resets to idle state`() = runTest {
        val store = FakeSessionStore()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(QUIET))), sessionStore = store,
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent()

        assertEquals(1, store.sessions.size)
        assertEquals(Instant.EPOCH, store.sessions.values.single().startedAt)
        assertTrue(c.isRunning.value)
        assertEquals(SessionState.IDLE, c.state.value)

        c.stop(this)
        advanceUntilIdle()
    }

    @Test
    fun `frames pull strokes appended to the log and reflected in state`() = runTest {
        val strokeLog = FakeStrokeLog()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(BUSY))), strokeLog = strokeLog,
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent()
        advanceTimeBy(INTERVAL_MS + 1) // one frame
        runCurrent()

        assertEquals(1, strokeLog.appended.size)
        assertEquals(StrokeId("k-1"), strokeLog.appended.single().second.id)
        assertEquals(0, c.state.value.drawingIndex)
        assertEquals(1, c.state.value.strokeCount)
        assertEquals(BUSY, c.state.value.activity)

        c.stop(this)
        advanceUntilIdle()
    }

    @Test
    fun `a sustained lull completes a drawing saved as a capture`() = runTest {
        // First frame at t=1000 (busy seeds a stroke); then quiet long enough to lull.
        val activities = ArrayDeque(listOf(BUSY, QUIET, QUIET))
        val writer = FakeCaptureWriter()
        val captureStore = FakeCaptureStore()
        val c = coordinator(
            FakeProvider(activities), writer = writer, captureStore = captureStore,
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent()
        advanceTimeBy(INTERVAL_MS * 3) // three frames; quiet dwell accrues across them
        runCurrent()

        assertTrue("expected at least one Capture saved", captureStore.added.isNotEmpty())
        // First completed Drawing is index 0.
        assertEquals(0, writer.calls.first().index)
        assertEquals(0, captureStore.added.first().second.drawingIndex)
        assertTrue(c.state.value.capturesSaved >= 1)
        assertTrue(c.state.value.drawingIndex >= 1) // advanced to a fresh Drawing

        c.stop(this)
        advanceUntilIdle()
    }

    @Test
    fun `reaching the stroke cap completes the drawing`() = runTest {
        val writer = FakeCaptureWriter()
        val captureStore = FakeCaptureStore()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(BUSY))), writer = writer, captureStore = captureStore,
            preset = FakePreset(maxStrokesPerDrawing = 2),
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent()
        advanceTimeBy(INTERVAL_MS * 2 + 1) // two frames → hit the cap of 2
        runCurrent()

        assertEquals(1, captureStore.added.size)
        assertEquals(2, writer.calls.single().strokes.size)
        assertEquals(1, c.state.value.capturesSaved)

        c.stop(this)
        advanceUntilIdle()
    }

    @Test
    fun `an absent capture is surfaced but does not stop the loop`() = runTest {
        val writer = FakeCaptureWriter { CaptureResult.Absent(CaptureUnavailable.STORAGE_UNAVAILABLE) }
        val captureStore = FakeCaptureStore()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(BUSY))), writer = writer, captureStore = captureStore,
            preset = FakePreset(maxStrokesPerDrawing = 1),
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent()
        advanceTimeBy(INTERVAL_MS * 2 + 1) // two completions, both Absent
        runCurrent()

        assertTrue(captureStore.added.isEmpty())
        assertEquals(0, c.state.value.capturesSaved)
        assertTrue(c.lastCapture.value is CaptureResult.Absent)
        assertTrue(c.isRunning.value) // loop kept running

        c.stop(this)
        advanceUntilIdle()
    }

    @Test
    fun `stop finalizes a non-empty in-progress drawing and the session`() = runTest {
        val writer = FakeCaptureWriter()
        val captureStore = FakeCaptureStore()
        val store = FakeSessionStore()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(BUSY))), writer = writer, captureStore = captureStore,
            sessionStore = store,
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent()
        advanceTimeBy(INTERVAL_MS + 1) // one stroke, no lull yet
        runCurrent()
        val sessionId = store.sessions.values.single().id

        c.stop(this)
        advanceUntilIdle()

        // The dangling Drawing was flushed as a final Capture, counted on finalize.
        assertEquals(1, captureStore.added.size)
        assertEquals(1, store.finalized.size)
        assertEquals(sessionId, store.finalized.single().first)
        assertEquals(1, store.finalized.single().third)
    }

    @Test
    fun `stop with an empty in-progress drawing saves no final capture`() = runTest {
        val writer = FakeCaptureWriter()
        val captureStore = FakeCaptureStore()
        val store = FakeSessionStore()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(QUIET))), writer = writer, captureStore = captureStore,
            sessionStore = store,
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent() // no frame elapsed → no strokes accumulated

        c.stop(this)
        advanceUntilIdle()

        assertTrue(captureStore.added.isEmpty())
        assertEquals(0, store.finalized.single().third)
    }

    @Test
    fun `stop before start is a safe no-op`() = runTest {
        val store = FakeSessionStore()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(QUIET))), sessionStore = store,
            now = { Instant.EPOCH },
        )
        c.stop(this)
        advanceUntilIdle()
        assertFalse(c.isRunning.value)
        assertTrue(store.finalized.isEmpty())
        assertNull(c.lastCapture.value)
    }

    @Test
    fun `second start while running is a no-op`() = runTest {
        val store = FakeSessionStore()
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(BUSY))), sessionStore = store,
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        c.start(this)
        runCurrent()
        c.start(this) // ignored — already running
        runCurrent()
        assertEquals(1, store.sessions.size)

        c.stop(this)
        advanceUntilIdle()
    }

    @Test
    fun `scope cancellation flips isRunning off via the loop finally`() = runTest {
        val c = coordinator(
            FakeProvider(ArrayDeque(listOf(QUIET))),
            now = { Instant.EPOCH.plusMillis(testScheduler.currentTime) },
        )
        val job = launch { c.start(this) }
        runCurrent()
        assertTrue(c.isRunning.value)

        job.cancel()
        advanceUntilIdle()
        assertFalse(c.isRunning.value)
    }

    @Test
    fun `constructs with default now and id factory`() = runTest {
        val c = SessionCoordinator(
            snapshotProvider = FakeProvider(ArrayDeque(listOf(QUIET))),
            preset = FakePreset(),
            bank = FakeBank,
            entropy = ZeroEntropy,
            captureWriter = FakeCaptureWriter(),
            sessionStore = FakeSessionStore(),
            strokeLogStore = FakeStrokeLog(),
            captureStore = FakeCaptureStore(),
        )
        c.start(this)
        runCurrent()
        assertTrue(c.isRunning.value)
        c.stop(this)
        advanceUntilIdle()
    }

    @Test
    fun `default sequential ids increment from k-1`() {
        val ids = SequentialStrokeIds()
        assertEquals(StrokeId("k-1"), ids())
        assertEquals(StrokeId("k-2"), ids())
        assertEquals(StrokeId("k-3"), ids())
        assertEquals("k-", SequentialStrokeIds.DEFAULT_PREFIX)
    }

    @Test
    fun `sequential ids honor a custom prefix`() {
        val ids = SequentialStrokeIds(prefix = "z")
        assertEquals(StrokeId("z1"), ids())
        assertEquals(StrokeId("z2"), ids())
    }

    @Test
    fun `session state idle exposes its fields`() {
        val idle = SessionState.IDLE
        assertEquals(0, idle.drawingIndex)
        assertEquals(0, idle.strokeCount)
        assertEquals(ActivityLevel(0.0), idle.activity)
        assertEquals(0, idle.capturesSaved)
    }

    // ----------------------------------------------------------- F-001 recovery

    private fun recovery(
        sessions: List<Session>,
        strokeLog: FakeStrokeLog = FakeStrokeLog(),
        captureStore: FakeCaptureStore = FakeCaptureStore(),
        store: FakeSessionStore = FakeSessionStore(sessions),
    ): Pair<SessionRecovery, FakeSessionStore> =
        SessionRecovery(store, strokeLog, captureStore) to store

    private fun stroke(session: SessionId, offset: Duration): SelectedStroke = SelectedStroke(
        id = StrokeId("k"),
        offset = offset,
        drawingIndex = 0,
        bankIndex = 0,
        placement = PlacementId.entries.associateWith { 0.5 },
        signals = emptyMap(),
        activityLevel = ActivityLevel(0.0),
    )

    @Test
    fun `recovery finalizes an un-ended session at its last stroke offset`() = runTest {
        val started = Instant.parse("2026-05-31T00:00:00Z")
        val orphan = Session(SessionId("s-1"), started, null, 0)
        val strokeLog = FakeStrokeLog()
        strokeLog.appended += orphan.id to stroke(orphan.id, 5.seconds)
        strokeLog.appended += orphan.id to stroke(orphan.id, 12.seconds)
        val captures = FakeCaptureStore()
        captures.added += orphan.id to FakeCaptureWriter.saved(0).let { (it as CaptureResult.Saved).capture }
        captures.added += orphan.id to FakeCaptureWriter.saved(1).let { (it as CaptureResult.Saved).capture }
        val (rec, store) = recovery(listOf(orphan), strokeLog, captures)

        val recovered = rec.recover()

        assertEquals(listOf("s-1"), recovered)
        val (id, endedAt, count) = store.finalized.single()
        assertEquals(orphan.id, id)
        assertEquals(started.plusSeconds(12), endedAt)
        assertEquals(2, count)
    }

    @Test
    fun `recovery finalizes a strokeless session at its start instant`() = runTest {
        val started = Instant.parse("2026-05-31T01:00:00Z")
        val orphan = Session(SessionId("s-2"), started, null, 0)
        val (rec, store) = recovery(listOf(orphan))

        rec.recover()

        assertEquals(started, store.finalized.single().second)
        assertEquals(0, store.finalized.single().third)
    }

    @Test
    fun `recovery skips already-ended sessions`() = runTest {
        val ended = Session(SessionId("s-3"), Instant.EPOCH, Instant.EPOCH.plusSeconds(1), 1)
        val (rec, store) = recovery(listOf(ended))

        val recovered = rec.recover()

        assertTrue(recovered.isEmpty())
        assertTrue(store.finalized.isEmpty())
    }

    @Test
    fun `recovery is a no-op with no sessions`() = runTest {
        val (rec, store) = recovery(emptyList())
        assertTrue(rec.recover().isEmpty())
        assertTrue(store.finalized.isEmpty())
    }
}
