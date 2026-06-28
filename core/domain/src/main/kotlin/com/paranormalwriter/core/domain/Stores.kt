package com.paranormalwriter.core.domain

import java.time.Instant
import kotlin.time.Duration

/**
 * Rasterizes + encodes a completed Drawing to an image file and assembles a
 * Capture (GLOSSARY: Capture Writer; ADR 008, F-004). Returns Saved or Absent —
 * never a partial file; an Absent does not stop the Session.
 */
interface CaptureWriter {
    suspend fun write(
        sessionId: SessionId,
        drawingIndex: Int,
        drawing: Drawing,
        startOffset: Duration,
        endOffset: Duration,
        readings: SignalSnapshot,
        activity: ActivityLevel,
    ): CaptureResult
}

/** Persists/reads the append-only Stroke Log (GLOSSARY; ADR 003/014). */
interface StrokeLogStore {
    suspend fun append(session: SessionId, stroke: SelectedStroke)
    suspend fun strokeLogOf(session: SessionId): StrokeLog
    suspend fun strokesOf(session: SessionId, drawingIndex: Int): List<SelectedStroke>
}

/** Persists/reads the Capture Log of completed Drawings (GLOSSARY; ADR 003/014). */
interface CaptureStore {
    suspend fun add(session: SessionId, capture: Capture)
    suspend fun captureLogOf(session: SessionId): CaptureLog
    suspend fun capture(session: SessionId, capture: CaptureId): Capture?
    suspend fun deleteForSession(session: SessionId)
}

/** Persists/reads Sessions and Marks (GLOSSARY; ADR 003/014). */
interface SessionStore {
    suspend fun create(startedAt: Instant): Session
    suspend fun finalize(session: SessionId, endedAt: Instant, drawingCount: Int)
    suspend fun list(): List<Session>
    suspend fun delete(session: SessionId)
    suspend fun addMark(session: SessionId, mark: Mark)
    suspend fun marksOf(session: SessionId): List<Mark>
    suspend fun deleteMark(session: SessionId, mark: MarkId)
}
