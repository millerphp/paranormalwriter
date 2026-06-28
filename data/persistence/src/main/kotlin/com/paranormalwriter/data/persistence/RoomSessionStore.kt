package com.paranormalwriter.data.persistence

import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SessionStore
import java.time.Instant
import java.util.UUID

/**
 * Room-backed [SessionStore] (ADR 014). EXCLUDED from the JaCoCo gate — a thin
 * adapter that only converts via the gated [PersistenceMappers] and delegates to
 * the [SessionDao]. The id factory is injected (DIP) so the on-device test can make
 * ids deterministic; all real mapping/ordering is gated elsewhere.
 *
 * @param dao the Room DAO.
 * @param idFactory supplies a new [SessionId] for [create].
 */
class RoomSessionStore(
    private val dao: SessionDao,
    private val idFactory: () -> SessionId = { SessionId(UUID.randomUUID().toString()) },
) : SessionStore {

    override suspend fun create(startedAt: Instant): Session {
        val session = Session(
            id = idFactory(),
            startedAt = startedAt,
            endedAt = null,
            drawingCount = 0,
        )
        dao.upsertSession(PersistenceMappers.sessionToRow(session).toEntity())
        return session
    }

    override suspend fun finalize(session: SessionId, endedAt: Instant, drawingCount: Int) {
        dao.finalizeSession(
            id = session.value,
            endedAt = TimeConversions.instantToEpochMillis(endedAt),
            drawingCount = drawingCount,
        )
    }

    override suspend fun list(): List<Session> =
        PersistenceMappers.rowsToSessions(dao.allSessions().map { it.toRow() })

    override suspend fun delete(session: SessionId) {
        dao.deleteSession(session.value)
    }

    override suspend fun addMark(session: SessionId, mark: Mark) {
        dao.insertMark(PersistenceMappers.markToRow(session, mark).toEntity())
    }

    override suspend fun marksOf(session: SessionId): List<Mark> =
        PersistenceMappers.rowsToMarks(dao.marksOf(session.value).map { it.toRow() })

    override suspend fun deleteMark(session: SessionId, mark: MarkId) {
        dao.deleteMark(session.value, mark.value)
    }

    private fun SessionRow.toEntity() =
        SessionEntity(id, startedAtEpochMillis, endedAtEpochMillis, drawingCount)

    private fun SessionEntity.toRow() =
        SessionRow(id, startedAtEpochMillis, endedAtEpochMillis, drawingCount)

    private fun MarkRow.toEntity() = MarkEntity(id, sessionId, offsetNanos, note)

    private fun MarkEntity.toRow() = MarkRow(id, sessionId, offsetNanos, note)
}
