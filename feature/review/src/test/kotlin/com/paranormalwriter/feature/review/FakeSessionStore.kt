package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.CaptureLog
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SessionStore
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

/**
 * In-memory [SessionStore] + [CaptureStore] fake for the pure Review tests.
 * Marks are returned ordered by offset ascending (the store contract); deletion
 * removes a single Mark by id; Captures are returned ordered by startOffset.
 */
class FakeSessionStore : SessionStore, CaptureStore {
    val sessions = linkedMapOf<String, Session>()
    private val marks = mutableListOf<Pair<SessionId, Mark>>()
    private val captures = mutableListOf<Pair<SessionId, Capture>>()
    private val ids = AtomicInteger(0)

    fun put(session: Session) { sessions[session.id.value] = session }

    override suspend fun create(startedAt: Instant): Session {
        val session = Session(SessionId("s-${ids.incrementAndGet()}"), startedAt, null, 0)
        sessions[session.id.value] = session
        return session
    }

    override suspend fun finalize(session: SessionId, endedAt: Instant, drawingCount: Int) {
        val current = sessions[session.value] ?: return
        sessions[session.value] = current.copy(endedAt = endedAt, drawingCount = drawingCount)
    }

    override suspend fun list(): List<Session> = sessions.values.toList()

    override suspend fun delete(session: SessionId) {
        sessions.remove(session.value)
        captures.removeAll { it.first == session }
        marks.removeAll { it.first == session }
    }

    override suspend fun addMark(session: SessionId, mark: Mark) { marks += session to mark }

    override suspend fun deleteMark(session: SessionId, mark: MarkId) {
        marks.removeAll { it.first == session && it.second.id == mark }
    }

    override suspend fun marksOf(session: SessionId): List<Mark> =
        marks.filter { it.first == session }.map { it.second }.sortedBy { it.offset }

    override suspend fun add(session: SessionId, capture: Capture) { captures += session to capture }

    override suspend fun captureLogOf(session: SessionId): CaptureLog =
        CaptureLog(
            session,
            captures.filter { it.first == session }.map { it.second }.sortedBy { it.startOffset },
        )

    override suspend fun capture(session: SessionId, capture: CaptureId): Capture? =
        captures.firstOrNull { it.first == session && it.second.id == capture }?.second

    override suspend fun deleteForSession(session: SessionId) {
        captures.removeAll { it.first == session }
    }
}
