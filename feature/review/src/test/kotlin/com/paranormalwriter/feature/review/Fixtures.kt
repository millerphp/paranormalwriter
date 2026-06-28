package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.StrokeId
import kotlin.time.Duration

/** A full placement map (every PlacementId present, the SelectedStroke invariant). */
fun placement(
    advance: Double = 0.4,
    drift: Double = 0.5,
    size: Double = 0.2,
    lean: Double = 0.5,
    width: Double = 3.0,
    opacity: Double = 1.0,
    hue: Double = 0.5,
): Map<PlacementId, Double> = mapOf(
    PlacementId.ADVANCE to advance,
    PlacementId.DRIFT to drift,
    PlacementId.SIZE to size,
    PlacementId.LEAN to lean,
    PlacementId.WIDTH to width,
    PlacementId.OPACITY to opacity,
    PlacementId.HUE to hue,
)

fun selectedStroke(
    id: String,
    offset: Duration,
    drawingIndex: Int,
    bankIndex: Int,
    placement: Map<PlacementId, Double> = placement(),
    signals: Map<SignalId, Double> = mapOf(SignalId.LIGHT to 0.3),
    activity: Double = 0.2,
): SelectedStroke = SelectedStroke(
    id = StrokeId(id),
    offset = offset,
    drawingIndex = drawingIndex,
    bankIndex = bankIndex,
    placement = placement,
    signals = signals,
    activityLevel = ActivityLevel(activity),
)

fun capture(
    id: String,
    drawingIndex: Int,
    startOffset: Duration,
    endOffset: Duration,
    imageLocation: String,
    strokeCount: Int = 2,
    signals: Map<SignalId, Double> = mapOf(SignalId.LIGHT to 0.3),
    activity: Double = 0.2,
    size: CanvasSize = CanvasSize(8, 8),
): Capture = Capture(
    id = CaptureId(id),
    drawingIndex = drawingIndex,
    startOffset = startOffset,
    endOffset = endOffset,
    imageLocation = imageLocation,
    format = "image/png",
    size = size,
    signals = signals,
    activityLevel = ActivityLevel(activity),
    strokeCount = strokeCount,
)
