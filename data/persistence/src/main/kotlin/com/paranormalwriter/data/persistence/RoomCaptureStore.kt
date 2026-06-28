package com.paranormalwriter.data.persistence

import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.SessionId
import java.io.File

/**
 * Room-backed [CaptureStore] (ADR 003/014). EXCLUDED from the JaCoCo gate — a thin
 * adapter delegating to the gated [PersistenceMappers] and [SessionDao]. On
 * delete-for-session it also removes the on-disk image files (no orphans, F-004).
 */
class RoomCaptureStore(
    private val dao: SessionDao,
) : CaptureStore {

    override suspend fun add(session: SessionId, capture: Capture) {
        dao.insertCapture(PersistenceMappers.captureToRow(session, capture).toEntity())
    }

    override suspend fun captureLogOf(session: SessionId): CaptureLog =
        PersistenceMappers.rowsToCaptureLog(
            session,
            dao.capturesOf(session.value).map { it.toRow() },
        )

    override suspend fun capture(session: SessionId, capture: CaptureId): Capture? =
        dao.getCapture(capture.value)?.let { PersistenceMappers.rowToCapture(it.toRow()) }

    override suspend fun deleteForSession(session: SessionId) {
        dao.capturesOf(session.value).forEach { runCatching { File(it.imageLocation).delete() } }
        dao.deleteCaptures(session.value)
    }

    private fun CaptureRow.toEntity() = CaptureEntity(
        id, sessionId, drawingIndex, startOffsetNanos, endOffsetNanos,
        imageLocation, format, width, height, signalsEncoded, activityLevel, strokeCount,
    )

    private fun CaptureEntity.toRow() = CaptureRow(
        id, sessionId, drawingIndex, startOffsetNanos, endOffsetNanos,
        imageLocation, format, width, height, signalsEncoded, activityLevel, strokeCount,
    )
}
