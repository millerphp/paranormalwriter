package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SessionStore
import kotlin.time.Duration

/**
 * Review-time Mark management (F-005 behavior 4): create a Mark at the current
 * replay **moment** on the Session time base, list the Session's Marks ordered
 * by offset, and delete a Mark. A Mark references a timestamp, never a specific
 * Selected Stroke (GLOSSARY: Mark).
 *
 * PURE orchestration over the injected [SessionStore] abstraction (DIP) — no
 * Android dependency, fully unit-testable with a fake store and gated to 100%.
 *
 * @param sessionStore persists Sessions + Marks (ADR 003).
 * @param idFactory builds a stable [MarkId] for each created Mark (injected).
 */
class MarkManager(
    private val sessionStore: SessionStore,
    private val idFactory: () -> MarkId = SequentialMarkIds(),
) {

    /**
     * Creates and persists a Mark for [session] at replay [position] (the moment
     * on the Session time base) with an optional [note], and returns it. A negative
     * [position] is clamped to zero — a Mark never precedes the start.
     */
    suspend fun createMark(
        session: SessionId,
        position: Duration,
        note: String? = null,
    ): Mark {
        val offset = if (position < Duration.ZERO) Duration.ZERO else position
        val mark = Mark(id = idFactory(), offset = offset, note = note)
        sessionStore.addMark(session, mark)
        return mark
    }

    /** The Marks of [session], ordered by [Mark.offset] ascending (store contract). */
    suspend fun marks(session: SessionId): List<Mark> = sessionStore.marksOf(session)

    /**
     * Deletes the Mark with [markId] from [session] (F-005 browse/delete Marks),
     * delegating to the [SessionStore]. Deleting an unknown [markId] is a no-op.
     */
    suspend fun deleteMark(session: SessionId, markId: MarkId) {
        sessionStore.deleteMark(session, markId)
    }
}

/**
 * Default monotonic [MarkId] source ("m-1", "m-2", …). Deterministic and unique
 * within one process so each Mark has a stable identifier (data-models.md).
 */
class SequentialMarkIds(
    private val prefix: String = DEFAULT_PREFIX,
) : () -> MarkId {
    private var counter = 0L
    override fun invoke(): MarkId = MarkId(prefix + (++counter))

    companion object {
        /** Identifier prefix; the running number is appended (no magic strings). */
        const val DEFAULT_PREFIX: String = "m-"
    }
}
