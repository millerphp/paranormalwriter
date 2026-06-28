package com.paranormalwriter.feature.session

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CaptureResult
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.CaptureWriter
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.DrawingPreset
import com.paranormalwriter.core.domain.EntropySource
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SessionStore
import com.paranormalwriter.core.domain.SignalSnapshot
import com.paranormalwriter.core.domain.SignalSnapshotProvider
import com.paranormalwriter.core.domain.StrokeBank
import com.paranormalwriter.core.domain.StrokeId
import com.paranormalwriter.core.domain.StrokeLogStore
import com.paranormalwriter.core.selection.DrawingBoundary
import com.paranormalwriter.core.selection.Selection
import com.paranormalwriter.core.selection.Timing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Duration
import kotlin.time.toKotlinDuration

/**
 * Drives one live Writer Session loop (F-001/F-002/F-004, ADR 002/004/007/008):
 * paces itself by [Timing.generationInterval], reads the current [SignalSnapshot]
 * + [ActivityLevel] from the [snapshotProvider], pulls a [SelectedStroke] via the
 * pure [Selection.selectStroke], appends it both to the durable [strokeLogStore]
 * (live) and to the in-memory current Drawing, then feeds the [DrawingBoundary]. On
 * an Activity Lull (or stroke cap) a non-empty Drawing is handed to the
 * [CaptureWriter]; a Saved Capture is added to the [captureStore] and the next
 * Drawing begins. An Absent Capture is surfaced in state but never stops the loop.
 *
 * On [start] a new [Session] is created in the [sessionStore] (its `startedAt` is
 * the time base origin for every [SelectedStroke.offset], ADR 003). PURE
 * orchestration over injected abstractions (DIP) — no Android dependency, so it is
 * fully unit-testable with `kotlinx-coroutines-test` virtual time + fakes. The thin
 * [SessionService] hosts it inside a foreground service.
 *
 * @param snapshotProvider the live Signal Snapshot + Activity Level source (ADR 002).
 * @param preset the Default Drawing Preset (tuning: matrices, timing, boundary).
 * @param bank the Stroke Bank — only its [StrokeBank.size] is read for the index pull.
 * @param entropy bounded dither/jitter source (ADR 002).
 * @param captureWriter renders + encodes a completed Drawing to a Capture (ADR 008).
 * @param sessionStore persists Session metadata (ADR 003).
 * @param strokeLogStore persists the live Stroke Log (ADR 003).
 * @param captureStore persists completed Captures (ADR 003).
 * @param now supplies the current instant (the time base origin + completion times);
 *   injected so tests are deterministic — never call Instant.now() in gated code.
 * @param idFactory builds a stable [StrokeId] per Selected Stroke.
 */
class SessionCoordinator(
    private val snapshotProvider: SignalSnapshotProvider,
    private val preset: DrawingPreset,
    private val bank: StrokeBank,
    private val entropy: EntropySource,
    private val captureWriter: CaptureWriter,
    private val sessionStore: SessionStore,
    private val strokeLogStore: StrokeLogStore,
    private val captureStore: CaptureStore,
    private val now: () -> Instant = { Instant.now() },
    private val idFactory: () -> StrokeId = SequentialStrokeIds(),
) {

    private val mutableState = MutableStateFlow(SessionState.IDLE)

    /** The live writing readout: current Drawing index, stroke count, activity, captures. */
    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    private val mutableRunning = MutableStateFlow(false)

    /** True from [start] until the loop stops (cancellation or [stop]). */
    val isRunning: StateFlow<Boolean> = mutableRunning.asStateFlow()

    private val mutableLastCapture = MutableStateFlow<CaptureResult?>(null)

    /** The most recent [CaptureResult] (Saved or Absent), or `null` before the first. */
    val lastCapture: StateFlow<CaptureResult?> = mutableLastCapture.asStateFlow()

    private var loop: Job? = null
    private var activeSessionId: SessionId? = null
    private var origin: Instant = Instant.EPOCH

    // In-progress Drawing accumulation (loop-thread confined).
    private var drawingIndex: Int = 0
    private var currentStrokes: MutableList<SelectedStroke> = mutableListOf()
    private var boundary: DrawingBoundary = DrawingBoundary(preset)
    private var startOffset: Duration = Duration.ZERO
    private var capturesSaved: Int = 0

    /**
     * Starts the live loop on [scope]: creates the Session, resets accumulation,
     * then paces stroke generation by the Generation Rate. Idempotent: a second
     * call while already running is a no-op (the existing loop continues).
     */
    fun start(scope: CoroutineScope) {
        if (mutableRunning.value) return
        mutableRunning.value = true
        resetAccumulation()
        capturesSaved = 0
        mutableLastCapture.value = null
        mutableState.value = SessionState.IDLE
        loop = scope.launch {
            val started = now()
            origin = started
            val session = sessionStore.create(started)
            activeSessionId = session.id
            try {
                runLoop(session.id)
            } finally {
                mutableRunning.value = false
            }
        }
    }

    /**
     * The paced generation loop: select → log → accumulate → boundary → maybe
     * capture, repeating until cancellation (by [stop] or a scope cancellation). A
     * cancellation surfaces at the pacing [delay] as a [CancellationException], which
     * ends the loop cleanly by returning — so [start]'s `finally` clears [isRunning]
     * on the normal-completion path. Any other suspension's cancellation propagates.
     */
    private suspend fun runLoop(sessionId: SessionId) {
        while (true) {
            val activity = snapshotProvider.activityLevel()
            try {
                delay(Timing.generationInterval(activity, preset, jitter()))
            } catch (_: CancellationException) {
                return
            }
            generateFrame(sessionId)
        }
    }

    /** One Generation Frame: pull a stroke, persist it, accumulate, test the boundary. */
    private suspend fun generateFrame(sessionId: SessionId) {
        val snapshot = snapshotProvider.currentSnapshot()
        val activity = snapshotProvider.activityLevel()
        val offset = java.time.Duration.between(origin, now()).toKotlinDuration()
        if (currentStrokes.isEmpty()) startOffset = offset
        val stroke = Selection.selectStroke(
            snapshot = snapshot,
            activity = activity,
            preset = preset,
            bankSize = bank.size,
            entropy = entropy,
            drawingIndex = drawingIndex,
            offset = offset,
            id = idFactory(),
        )
        strokeLogStore.append(sessionId, stroke)
        currentStrokes.add(stroke)
        publishState(activity)
        // The Drawing is guaranteed non-empty here (we just added a stroke), so a
        // boundary completion always has content to save — an empty Drawing is
        // never written (the only other write site, stop(), guards on isNotEmpty).
        if (boundary.onFrame(activity, generationElapsed(), currentStrokes.size)) {
            completeDrawing(sessionId, offset, snapshot, activity)
        }
    }

    /**
     * Stops the live loop and finalizes the Session on [scope]: cancels the loop,
     * finalizes any non-empty in-progress Drawing as a final Capture, then records
     * `endedAt` + the saved-Capture count on the Session (no pause/resume, F-001).
     */
    fun stop(scope: CoroutineScope) {
        loop?.cancel()
        loop = null
        mutableRunning.value = false
        val sessionId = activeSessionId ?: return
        activeSessionId = null
        val endedAt = now()
        val endOffset = java.time.Duration.between(origin, endedAt).toKotlinDuration()
        val finalStrokes = currentStrokes.toList()
        val finalIndex = drawingIndex
        val finalStart = startOffset
        resetAccumulation()
        scope.launch {
            if (finalStrokes.isNotEmpty()) {
                writeCapture(sessionId, finalIndex, finalStrokes, finalStart, endOffset)
            }
            sessionStore.finalize(session = sessionId, endedAt = endedAt, drawingCount = capturesSaved)
        }
    }

    /** Builds + writes the completed Drawing, advances to a fresh blank Drawing. */
    private suspend fun completeDrawing(
        sessionId: SessionId,
        endOffset: Duration,
        snapshot: SignalSnapshot,
        activity: ActivityLevel,
    ) {
        writeCapture(sessionId, drawingIndex, currentStrokes.toList(), startOffset, endOffset, snapshot, activity)
        drawingIndex += 1
        currentStrokes = mutableListOf()
        boundary = DrawingBoundary(preset)
        publishState(activity)
    }

    /**
     * Renders + encodes [strokes] as the Drawing at [index] and, on Saved, persists
     * the Capture (ADR 008). An Absent is surfaced in state but never stops the loop.
     */
    private suspend fun writeCapture(
        sessionId: SessionId,
        index: Int,
        strokes: List<SelectedStroke>,
        start: Duration,
        end: Duration,
        snapshot: SignalSnapshot = snapshotProvider.currentSnapshot(),
        activity: ActivityLevel = snapshotProvider.activityLevel(),
    ) {
        val drawing = Drawing(index, strokes)
        val result = captureWriter.write(
            sessionId = sessionId,
            drawingIndex = index,
            drawing = drawing,
            startOffset = start,
            endOffset = end,
            readings = snapshot,
            activity = activity,
        )
        mutableLastCapture.value = result
        if (result is CaptureResult.Saved) {
            captureStore.add(sessionId, result.capture)
            capturesSaved += 1
        }
    }

    /**
     * A bounded jitter Duration in `[-rateJitter, +rateJitter]`: scales a unit
     * dither in `[-1,1]` by the preset's [DrawingPreset.rateJitter] (ADR 004).
     */
    private fun jitter(): Duration = preset.rateJitter * entropy.dither(UNIT_DITHER)

    private var lastFrameAt: Instant = Instant.EPOCH

    /** Elapsed since the previous Generation Frame, for the Drawing Boundary dwell. */
    private fun generationElapsed(): Duration {
        val nowAt = now()
        val elapsed = java.time.Duration.between(lastFrameAt, nowAt).toKotlinDuration()
        lastFrameAt = nowAt
        return elapsed
    }

    private fun publishState(activity: ActivityLevel) {
        mutableState.value = SessionState(
            drawingIndex = drawingIndex,
            strokeCount = currentStrokes.size,
            activity = activity,
            capturesSaved = capturesSaved,
        )
    }

    private fun resetAccumulation() {
        drawingIndex = 0
        currentStrokes = mutableListOf()
        boundary = DrawingBoundary(preset)
        startOffset = Duration.ZERO
        lastFrameAt = origin
    }

    private companion object {
        /** Magnitude that yields a unit dither in `[-1,1]` to scale the rate jitter. */
        const val UNIT_DITHER = 1.0
    }
}

/** Immutable live-writing readout exposed via [SessionCoordinator.state]. */
data class SessionState(
    val drawingIndex: Int,
    val strokeCount: Int,
    val activity: ActivityLevel,
    val capturesSaved: Int,
) {
    companion object {
        /** The pre-start / freshly-reset state: nothing written yet. */
        val IDLE: SessionState = SessionState(0, 0, ActivityLevel(0.0), 0)
    }
}

/**
 * Default monotonic [StrokeId] source ("k-1", "k-2", …). Deterministic and unique
 * within one process so each Selected Stroke has a stable identifier
 * (data-models.md). Thread-safe via an [AtomicLong].
 */
class SequentialStrokeIds(
    private val prefix: String = DEFAULT_PREFIX,
) : () -> StrokeId {
    private val counter = AtomicLong(0)
    override fun invoke(): StrokeId = StrokeId(prefix + counter.incrementAndGet())

    companion object {
        /** Identifier prefix; the running number is appended (no magic strings). */
        const val DEFAULT_PREFIX: String = "k-"
    }
}
