package com.paranormalwriter.data.persistence

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Room DAO for Sessions, Strokes, Captures, and Marks (ADR 014). EXCLUDED from the
 * JaCoCo gate — pure SQL/codegen glue with no decision logic; exercised by the
 * on-device Room round-trip test. Ordering/mapping that matters is done by the
 * gated [PersistenceMappers].
 */
@Dao
interface SessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SessionEntity)

    @Query(
        "UPDATE sessions SET endedAtEpochMillis = :endedAt, drawingCount = :drawingCount " +
            "WHERE id = :id",
    )
    suspend fun finalizeSession(id: String, endedAt: Long, drawingCount: Int)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getSession(id: String): SessionEntity?

    @Query("SELECT * FROM sessions")
    suspend fun allSessions(): List<SessionEntity>

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStroke(stroke: StrokeEntity)

    @Query("SELECT * FROM strokes WHERE sessionId = :sessionId")
    suspend fun strokesOf(sessionId: String): List<StrokeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCapture(capture: CaptureEntity)

    @Query("SELECT * FROM captures WHERE sessionId = :sessionId")
    suspend fun capturesOf(sessionId: String): List<CaptureEntity>

    @Query("SELECT * FROM captures WHERE id = :captureId")
    suspend fun getCapture(captureId: String): CaptureEntity?

    @Query("DELETE FROM captures WHERE sessionId = :sessionId")
    suspend fun deleteCaptures(sessionId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMark(mark: MarkEntity)

    @Query("DELETE FROM marks WHERE sessionId = :sessionId AND id = :markId")
    suspend fun deleteMark(sessionId: String, markId: String)

    @Query("SELECT * FROM marks WHERE sessionId = :sessionId")
    suspend fun marksOf(sessionId: String): List<MarkEntity>
}
