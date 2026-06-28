package com.paranormalwriter.feature.capture

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.Drawing
import com.paranormalwriter.core.domain.SessionId
import com.paranormalwriter.core.domain.SignalSnapshot
import kotlin.time.Duration

/**
 * Pure assembly of a [Capture] record from a written image's locator and the inputs
 * that produced it (ADR 008, F-004). The Android writer encodes the PNG bytes; this
 * builds the metadata so the record shape is unit-tested independently of file IO.
 * The [CaptureId] is deterministic (sessionId + drawingIndex) — no clock/randomness.
 */
object CaptureAssembly {

    /** Deterministic id for the Capture of [drawingIndex] in [sessionId]. */
    fun captureId(sessionId: SessionId, drawingIndex: Int): CaptureId =
        CaptureId("${sessionId.value}-$drawingIndex")

    fun assemble(
        sessionId: SessionId,
        drawingIndex: Int,
        drawing: Drawing,
        startOffset: Duration,
        endOffset: Duration,
        location: String,
        size: CanvasSize,
        readings: SignalSnapshot,
        activity: ActivityLevel,
    ): Capture = Capture(
        id = captureId(sessionId, drawingIndex),
        drawingIndex = drawingIndex,
        startOffset = startOffset,
        endOffset = endOffset,
        imageLocation = location,
        format = CaptureLocator.MIME,
        size = size,
        signals = readings.signals,
        activityLevel = activity,
        strokeCount = drawing.strokes.size,
    )
}
