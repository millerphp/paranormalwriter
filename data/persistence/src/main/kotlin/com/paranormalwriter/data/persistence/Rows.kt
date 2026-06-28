package com.paranormalwriter.data.persistence

/**
 * Pure, framework-free row representations of the persisted tables (ADR 014).
 *
 * These hold only primitive columns and carry NO Room annotations, so the
 * domain↔storage mapping logic in [PersistenceMappers] stays pure and gated to
 * 100% on the JVM. The Room `@Entity` classes mirror these shapes one-for-one and
 * convert to/from them. Excluded from the JaCoCo gate (DTO shells, like Entities).
 */
data class SessionRow(
    val id: String,
    val startedAtEpochMillis: Long,
    /** `null` while the Session is active (not yet finalized). */
    val endedAtEpochMillis: Long?,
    val drawingCount: Int,
)

/** Pure row for one persisted Selected Stroke, keyed to its [sessionId]. */
data class StrokeRow(
    val id: String,
    val sessionId: String,
    val drawingIndex: Int,
    val bankIndex: Int,
    val offsetNanos: Long,
    val placementEncoded: String,
    val signalsEncoded: String,
    val activityLevel: Double,
)

/** Pure row for one persisted Capture (completed Drawing), keyed to its [sessionId]. */
data class CaptureRow(
    val id: String,
    val sessionId: String,
    val drawingIndex: Int,
    val startOffsetNanos: Long,
    val endOffsetNanos: Long,
    val imageLocation: String,
    val format: String,
    val width: Int,
    val height: Int,
    val signalsEncoded: String,
    val activityLevel: Double,
    val strokeCount: Int,
)

/** Pure row for one persisted Mark, keyed to its [sessionId]. */
data class MarkRow(
    val id: String,
    val sessionId: String,
    val offsetNanos: Long,
    val note: String?,
)
