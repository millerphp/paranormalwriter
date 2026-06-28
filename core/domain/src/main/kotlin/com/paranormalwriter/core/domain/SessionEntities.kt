package com.paranormalwriter.core.domain

import java.time.Instant
import kotlin.time.Duration

@JvmInline value class SessionId(val value: String)
@JvmInline value class CaptureId(val value: String)
@JvmInline value class MarkId(val value: String)

/**
 * A persisted Drawing (GLOSSARY: Capture; ADR 003/008). The image bytes live on
 * disk at [imageLocation]; this record holds the readings + metadata that produced
 * it. One Capture per completed Drawing.
 */
data class Capture(
    val id: CaptureId,
    val drawingIndex: Int,
    val startOffset: Duration, // first stroke's offset on the Session time base
    val endOffset: Duration, // completion offset
    val imageLocation: String, // opaque storage locator (file uri / path)
    val format: String, // e.g. "image/png"
    val size: CanvasSize,
    val signals: Map<SignalId, Double>, // readings at completion
    val activityLevel: ActivityLevel, // readings at completion
    val strokeCount: Int,
) {
    init {
        require(drawingIndex >= 0) { "drawingIndex must be non-negative: $drawingIndex" }
        require(strokeCount >= 0) { "strokeCount must be non-negative: $strokeCount" }
    }
}

/** An investigator annotation at a moment on the Session time base (GLOSSARY: Mark). */
data class Mark(
    val id: MarkId,
    val offset: Duration,
    val note: String?,
)

/** Ordered Selected Strokes of a Session — the vector source of truth (GLOSSARY: Stroke Log). */
data class StrokeLog(
    val sessionId: SessionId,
    val strokes: List<SelectedStroke>, // ascending offset
)

/** Ordered Captures (completed Drawings) of a Session (GLOSSARY: Capture Log). */
data class CaptureLog(
    val sessionId: SessionId,
    val captures: List<Capture>, // ascending startOffset
)

/** A bounded investigation period (GLOSSARY: Session). Start/stop only in v1 (ADR 007). */
data class Session(
    val id: SessionId,
    val startedAt: Instant,
    val endedAt: Instant?, // null while active
    val drawingCount: Int, // number of saved Captures
) {
    init { require(drawingCount >= 0) { "drawingCount must be non-negative: $drawingCount" } }

    val isActive: Boolean get() = endedAt == null
}

/** Result of the Capture Writer (GLOSSARY: Capture Writer; ADR 008, F-004). */
sealed interface CaptureResult {
    data class Saved(val capture: Capture) : CaptureResult
    data class Absent(val reason: CaptureUnavailable) : CaptureResult
}

/** Explicit Capture failure modes — no silent failures (ADR 008). */
enum class CaptureUnavailable { STORAGE_UNAVAILABLE, ENCODER_ERROR }
