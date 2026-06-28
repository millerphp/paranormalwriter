package com.paranormalwriter.data.persistence

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room `@Entity` mirrors of the pure [SessionRow] / [StrokeRow] / [CaptureRow] /
 * [MarkRow] (ADR 014). EXCLUDED from the JaCoCo gate — framework schema
 * declarations with no logic; the mapping that matters lives in the gated
 * [PersistenceMappers]. Exercised by the on-device Room round-trip test. Deleting a
 * Session cascades to its Strokes, Captures, and Marks.
 */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long?,
    val drawingCount: Int,
)

@Entity(
    tableName = "strokes",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class StrokeEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val drawingIndex: Int,
    val bankIndex: Int,
    val offsetNanos: Long,
    val placementEncoded: String,
    val signalsEncoded: String,
    val activityLevel: Double,
)

@Entity(
    tableName = "captures",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class CaptureEntity(
    @PrimaryKey val id: String,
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

@Entity(
    tableName = "marks",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class MarkEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val offsetNanos: Long,
    val note: String?,
)
