package com.paranormalwriter.feature.capture

import com.paranormalwriter.core.domain.SessionId
import kotlin.time.Duration

/**
 * Pure path/format logic for stored Captures (ADR 008, F-004). The Android writer
 * resolves these relative paths against app storage; keeping them here makes the
 * naming deterministic and unit-tested. PNG is lossless so saved Drawings are exact.
 */
object CaptureLocator {

    /** Media type recorded on the [com.paranormalwriter.core.domain.Capture]. */
    const val MIME: String = "image/png"

    /** File extension for the PNG container. */
    const val EXTENSION: String = "png"

    /** Relative directory holding one Session's Captures. */
    fun directory(sessionId: SessionId): String = "captures/${sessionId.value}"

    /**
     * File name for the Capture of the Drawing at [drawingIndex], completing at
     * [endOffset] on the Session time base. The drawing index keeps names ordered
     * and the offset keeps them unique within a Session.
     */
    fun fileName(drawingIndex: Int, endOffset: Duration): String =
        "${drawingIndex}-${endOffset.inWholeMilliseconds}.$EXTENSION"

    /** Relative path of a Capture's image file. */
    fun relativePath(sessionId: SessionId, drawingIndex: Int, endOffset: Duration): String =
        "${directory(sessionId)}/${fileName(drawingIndex, endOffset)}"
}
