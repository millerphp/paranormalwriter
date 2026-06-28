package com.paranormalwriter.data.persistence

import android.content.Context
import com.paranormalwriter.core.domain.CaptureStore
import com.paranormalwriter.core.domain.SessionStore
import com.paranormalwriter.core.domain.StrokeLogStore

/**
 * Composition helper that opens the Room database and exposes the three stores as
 * the `:core:domain` contracts (ADR 014) — so the composition root never touches
 * Room types. EXCLUDED from the JaCoCo gate (class name matches `Room*Store*`):
 * thin construction glue with no decision logic.
 *
 * @param context any context; the application context is used to open the DB.
 */
class RoomStores(context: Context) {

    private val database: SessionDatabase = SessionDatabase.open(context)

    /** The Session/Mark store backed by Room (ADR 003 / ADR 014). */
    val sessionStore: SessionStore = RoomSessionStore(database.sessionDao())

    /** The Stroke Log store backed by Room (ADR 003 / ADR 014). */
    val strokeLogStore: StrokeLogStore = RoomStrokeLogStore(database.sessionDao())

    /** The Capture Log store backed by Room (ADR 003 / ADR 014). */
    val captureStore: CaptureStore = RoomCaptureStore(database.sessionDao())
}
