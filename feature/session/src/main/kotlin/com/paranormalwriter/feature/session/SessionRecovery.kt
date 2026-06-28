package com.paranormalwriter.feature.session

import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.SessionStore
import com.paranormalwriter.core.domain.StrokeLogStore
import java.time.Instant

/**
 * F-001 crash/OS-kill recovery (resolved): on app launch, finalize any Session
 * left un-ended (`endedAt == null`) by a previous process that was killed
 * mid-Session. There is **no auto-resume and no discard** — each orphaned Session
 * is closed at its last recorded activity so its already-persisted Stroke Log +
 * Captures remain a complete, reviewable artifact.
 *
 * Finalization rule (resolved): `endedAt = startedAt + lastStrokeOffset` (the offset
 * of the final logged Selected Stroke; `Duration.ZERO` if the Session logged no
 * strokes), and `drawingCount` = the count of Captures already saved for it.
 *
 * PURE orchestration over injected stores (DIP), fully unit-testable. The
 * composition root calls [recover] once at startup, off the main thread.
 *
 * @param sessionStore source of Sessions + the finalize sink (ADR 003).
 * @param strokeLogStore source of the last stroke offset per Session.
 * @param captureStore source of the saved-Capture count per Session.
 */
class SessionRecovery(
    private val sessionStore: SessionStore,
    private val strokeLogStore: StrokeLogStore,
    private val captureStore: CaptureStore,
) {

    /**
     * Finalizes every un-ended Session at its last activity. Returns the ids
     * (as [com.paranormalwriter.core.domain.SessionId.value]) of the Sessions that
     * were recovered, in store order. A no-op (empty result) when none are orphaned.
     */
    suspend fun recover(): List<String> {
        val recovered = mutableListOf<String>()
        for (session in sessionStore.list()) {
            if (session.endedAt != null) continue
            val strokes = strokeLogStore.strokeLogOf(session.id).strokes
            val lastOffset = strokes.lastOrNull()?.offset ?: kotlin.time.Duration.ZERO
            val endedAt: Instant = session.startedAt.plusNanos(lastOffset.inWholeNanoseconds)
            val drawingCount = captureStore.captureLogOf(session.id).captures.size
            sessionStore.finalize(session = session.id, endedAt = endedAt, drawingCount = drawingCount)
            recovered.add(session.id.value)
        }
        return recovered
    }
}
