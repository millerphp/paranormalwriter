package com.paranormalwriter.data.persistence

import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.StrokeLog
import com.paranormalwriter.core.domain.StrokeLogStore

/**
 * Room-backed [StrokeLogStore] (ADR 003/014). EXCLUDED from the JaCoCo gate — a
 * thin adapter delegating to the gated [PersistenceMappers] and the [SessionDao].
 * Every Selected Stroke is appended (no thinning, ADR 003).
 */
class RoomStrokeLogStore(
    private val dao: SessionDao,
) : StrokeLogStore {

    override suspend fun append(session: SessionId, stroke: SelectedStroke) {
        dao.insertStroke(PersistenceMappers.strokeToRow(session, stroke).toEntity())
    }

    override suspend fun strokeLogOf(session: SessionId): StrokeLog =
        PersistenceMappers.rowsToStrokeLog(
            session,
            dao.strokesOf(session.value).map { it.toRow() },
        )

    override suspend fun strokesOf(session: SessionId, drawingIndex: Int): List<SelectedStroke> =
        PersistenceMappers.rowsToStrokesOfDrawing(
            dao.strokesOf(session.value).map { it.toRow() },
            drawingIndex,
        )

    private fun StrokeRow.toEntity() = StrokeEntity(
        id, sessionId, drawingIndex, bankIndex, offsetNanos,
        placementEncoded, signalsEncoded, activityLevel,
    )

    private fun StrokeEntity.toRow() = StrokeRow(
        id, sessionId, drawingIndex, bankIndex, offsetNanos,
        placementEncoded, signalsEncoded, activityLevel,
    )
}
