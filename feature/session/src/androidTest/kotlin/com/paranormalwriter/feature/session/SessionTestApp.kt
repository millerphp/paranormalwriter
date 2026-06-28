package com.paranormalwriter.feature.session

import android.app.Application
import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.CaptureResult
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.CaptureWriter
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.DrawingPreset
import com.paranormalwriter.core.domain.EntropySource
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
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
import com.paranormalwriter.core.domain.StrokeLog
import com.paranormalwriter.core.domain.StrokeLogStore
import com.paranormalwriter.core.domain.StrokePrimitive
import com.paranormalwriter.core.domain.UnitPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Test [Application] that implements [SessionServiceHost] so the on-device
 * [SessionService] can resolve its coordinator + scope. Wired with a fast,
 * deterministic Signal Snapshot Provider, an in-memory Capture Writer + stores so
 * the live loop accumulates strokes and completes Drawings quickly and the
 * foreground-service test stays non-flaky (it does NOT depend on real sensors,
 * mic, render, or DB). The real adapters are covered by their own modules'
 * instrumented tests.
 */
class SessionTestApp : Application(), SessionServiceHost {

    private val scope = CoroutineScope(SupervisorJob())

    /** A high, steady Activity Level → short intervals → strokes accrue fast. */
    private val fastProvider = object : SignalSnapshotProvider {
        override val hasLiveSignals: Boolean = true
        override fun currentSnapshot(): SignalSnapshot =
            SignalSnapshot(Instant.now(), mapOf(SignalId.LIGHT to 0.3))
        override fun activityLevel(): ActivityLevel = ActivityLevel(0.9)
    }

    /** A small fixed preset: tiny intervals + a low stroke cap so Drawings complete. */
    private val preset = object : DrawingPreset {
        override val canvasSize = CanvasSize(8, 8)
        override val inkPalette = listOf(PaletteStop(0.0, 0xFF000000.toInt()))
        override fun indexWeight(signal: SignalId): Double = 1.0
        override val indexDither = 0.0
        override fun base(p: PlacementId): Double = 0.5
        override fun range(p: PlacementId): PlacementRange = PlacementRange(0.0, 1.0)
        override fun placementWeight(p: PlacementId, signal: SignalId): Double = 0.0
        override val placementDither = 0.0
        override val minInterval: Duration = 100.milliseconds
        override val maxInterval: Duration = 100.milliseconds
        override val rateJitter: Duration = Duration.ZERO
        override val quietThreshold = 0.1
        override val quietDwell: Duration = 200.milliseconds
        override val maxStrokesPerDrawing = 3
        override val activityWindow: Duration = 1.seconds
    }

    private val bank = object : StrokeBank {
        override val size = 16
        override fun primitiveAt(index: Int): StrokePrimitive =
            StrokePrimitive(0, listOf(UnitPoint(0.0, 0.0), UnitPoint(1.0, 1.0)))
    }

    private val entropy = object : EntropySource {
        override fun nextUnitDouble(): Double = 0.0
        override fun dither(magnitude: Double): Double = 0.0
    }

    /** A writer that always reports Saved, so the loop counts completed Drawings. */
    private val writer = object : CaptureWriter {
        private val ids = AtomicInteger(0)
        override suspend fun write(
            sessionId: SessionId,
            drawingIndex: Int,
            drawing: Drawing,
            startOffset: Duration,
            endOffset: Duration,
            readings: SignalSnapshot,
            activity: ActivityLevel,
        ): CaptureResult = CaptureResult.Saved(
            Capture(
                id = CaptureId("c-${ids.incrementAndGet()}"),
                drawingIndex = drawingIndex,
                startOffset = startOffset,
                endOffset = endOffset,
                imageLocation = "/dev/null",
                format = "image/png",
                size = canvasSizeOf(),
                signals = emptyMap(),
                activityLevel = activity,
                strokeCount = drawing.strokes.size,
            ),
        )
        private fun canvasSizeOf() = CanvasSize(8, 8)
    }

    private val strokeLog = object : StrokeLogStore {
        private val appended = mutableListOf<SelectedStroke>()
        override suspend fun append(session: SessionId, stroke: SelectedStroke) { appended += stroke }
        override suspend fun strokeLogOf(session: SessionId): StrokeLog = StrokeLog(session, appended.toList())
        override suspend fun strokesOf(session: SessionId, drawingIndex: Int): List<SelectedStroke> =
            appended.filter { it.drawingIndex == drawingIndex }
    }

    private val captureStore = object : CaptureStore {
        private val added = mutableListOf<Capture>()
        override suspend fun add(session: SessionId, capture: Capture) { added += capture }
        override suspend fun captureLogOf(session: SessionId): CaptureLog = CaptureLog(session, added.toList())
        override suspend fun capture(session: SessionId, capture: CaptureId): Capture? =
            added.firstOrNull { it.id == capture }
        override suspend fun deleteForSession(session: SessionId) { added.clear() }
    }

    private val sessionStore = object : SessionStore {
        private val ids = AtomicInteger(0)
        override suspend fun create(startedAt: Instant): Session =
            Session(SessionId("s-${ids.incrementAndGet()}"), startedAt, null, 0)
        override suspend fun finalize(session: SessionId, endedAt: Instant, drawingCount: Int) {}
        override suspend fun list(): List<Session> = emptyList()
        override suspend fun delete(session: SessionId) {}
        override suspend fun addMark(session: SessionId, mark: Mark) {}
        override suspend fun marksOf(session: SessionId): List<Mark> = emptyList()
        override suspend fun deleteMark(session: SessionId, mark: MarkId) {}
    }

    override val sessionCoordinator: SessionCoordinator =
        SessionCoordinator(
            snapshotProvider = fastProvider,
            preset = preset,
            bank = bank,
            entropy = entropy,
            captureWriter = writer,
            sessionStore = sessionStore,
            strokeLogStore = strokeLog,
            captureStore = captureStore,
        )

    override val sessionScope: CoroutineScope get() = scope
}
