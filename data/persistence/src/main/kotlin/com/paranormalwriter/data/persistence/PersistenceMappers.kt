package com.paranormalwriter.data.persistence

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.StrokeId
import com.paranormalwriter.core.domain.StrokeLog

/**
 * Pure mapping between the domain entities and their persisted [SessionRow] /
 * [StrokeRow] / [CaptureRow] / [MarkRow] representations (ADR 003/014), plus the
 * Stroke Log / Capture Log / session / mark ordering guarantees.
 *
 * All real persistence logic lives here so it is gated to 100% on the JVM; the
 * Room adapter only delegates to these functions. Conversions round-trip
 * losslessly (`row → domain → row` and back).
 */
object PersistenceMappers {

    // --- Session ---------------------------------------------------------

    fun sessionToRow(session: Session): SessionRow = SessionRow(
        id = session.id.value,
        startedAtEpochMillis = TimeConversions.instantToEpochMillis(session.startedAt),
        endedAtEpochMillis = session.endedAt?.let(TimeConversions::instantToEpochMillis),
        drawingCount = session.drawingCount,
    )

    fun rowToSession(row: SessionRow): Session = Session(
        id = SessionId(row.id),
        startedAt = TimeConversions.epochMillisToInstant(row.startedAtEpochMillis),
        endedAt = row.endedAtEpochMillis?.let(TimeConversions::epochMillisToInstant),
        drawingCount = row.drawingCount,
    )

    // --- Selected Stroke -------------------------------------------------

    fun strokeToRow(sessionId: SessionId, stroke: SelectedStroke): StrokeRow = StrokeRow(
        id = stroke.id.value,
        sessionId = sessionId.value,
        drawingIndex = stroke.drawingIndex,
        bankIndex = stroke.bankIndex,
        offsetNanos = TimeConversions.durationToNanos(stroke.offset),
        placementEncoded = MapCodec.encode(stroke.placement),
        signalsEncoded = MapCodec.encode(stroke.signals),
        activityLevel = stroke.activityLevel.value,
    )

    fun rowToStroke(row: StrokeRow): SelectedStroke = SelectedStroke(
        id = StrokeId(row.id),
        offset = TimeConversions.nanosToDuration(row.offsetNanos),
        drawingIndex = row.drawingIndex,
        bankIndex = row.bankIndex,
        placement = MapCodec.decode(row.placementEncoded, PlacementId::valueOf),
        signals = MapCodec.decode(row.signalsEncoded, SignalId::valueOf),
        activityLevel = ActivityLevel(row.activityLevel),
    )

    // --- Capture ---------------------------------------------------------

    fun captureToRow(sessionId: SessionId, capture: Capture): CaptureRow = CaptureRow(
        id = capture.id.value,
        sessionId = sessionId.value,
        drawingIndex = capture.drawingIndex,
        startOffsetNanos = TimeConversions.durationToNanos(capture.startOffset),
        endOffsetNanos = TimeConversions.durationToNanos(capture.endOffset),
        imageLocation = capture.imageLocation,
        format = capture.format,
        width = capture.size.width,
        height = capture.size.height,
        signalsEncoded = MapCodec.encode(capture.signals),
        activityLevel = capture.activityLevel.value,
        strokeCount = capture.strokeCount,
    )

    fun rowToCapture(row: CaptureRow): Capture = Capture(
        id = CaptureId(row.id),
        drawingIndex = row.drawingIndex,
        startOffset = TimeConversions.nanosToDuration(row.startOffsetNanos),
        endOffset = TimeConversions.nanosToDuration(row.endOffsetNanos),
        imageLocation = row.imageLocation,
        format = row.format,
        size = CanvasSize(row.width, row.height),
        signals = MapCodec.decode(row.signalsEncoded, SignalId::valueOf),
        activityLevel = ActivityLevel(row.activityLevel),
        strokeCount = row.strokeCount,
    )

    // --- Mark ------------------------------------------------------------

    fun markToRow(sessionId: SessionId, mark: Mark): MarkRow = MarkRow(
        id = mark.id.value,
        sessionId = sessionId.value,
        offsetNanos = TimeConversions.durationToNanos(mark.offset),
        note = mark.note,
    )

    fun rowToMark(row: MarkRow): Mark = Mark(
        id = MarkId(row.id),
        offset = TimeConversions.nanosToDuration(row.offsetNanos),
        note = row.note,
    )

    // --- Aggregates ------------------------------------------------------

    /**
     * Builds the [StrokeLog] for [sessionId] from its Stroke [rows], ordered by
     * offset ascending (StrokeLogStore contract). Sorting here (not relying on SQL
     * order) keeps the ordering guarantee a tested pure invariant.
     */
    fun rowsToStrokeLog(sessionId: SessionId, rows: List<StrokeRow>): StrokeLog =
        StrokeLog(
            sessionId = sessionId,
            strokes = rows.map(::rowToStroke).sortedBy { it.offset },
        )

    /** Strokes of one Drawing, ordered by offset ascending (StrokeLogStore contract). */
    fun rowsToStrokesOfDrawing(rows: List<StrokeRow>, drawingIndex: Int): List<SelectedStroke> =
        rows.map(::rowToStroke).filter { it.drawingIndex == drawingIndex }.sortedBy { it.offset }

    /** The Capture Log for [sessionId], Captures ordered by startOffset ascending. */
    fun rowsToCaptureLog(sessionId: SessionId, rows: List<CaptureRow>): CaptureLog =
        CaptureLog(sessionId, rows.map(::rowToCapture).sortedBy { it.startOffset })

    /** Maps Mark [rows] to domain Marks, ordered by offset ascending (contract). */
    fun rowsToMarks(rows: List<MarkRow>): List<Mark> =
        rows.map(::rowToMark).sortedBy { it.offset }

    /** Maps Session [rows] to domain Sessions, newest-started first (Review browsing). */
    fun rowsToSessions(rows: List<SessionRow>): List<Session> =
        rows.map(::rowToSession).sortedByDescending { it.startedAt }
}
