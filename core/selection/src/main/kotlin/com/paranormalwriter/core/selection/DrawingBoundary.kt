package com.paranormalwriter.core.selection

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.DrawingPreset
import kotlin.time.Duration

/**
 * Pure state machine detecting Drawing completion (ADR 004): a sustained
 * sub-`A_quiet` stretch reaching `T_quiet`, **or** reaching `maxStrokesPerDrawing`,
 * completes the current Drawing. Activity returning above the threshold resets the
 * quiet dwell. The coordinator (M6) feeds frames and starts a fresh boundary per
 * Drawing.
 */
class DrawingBoundary(private val preset: DrawingPreset) {

    private var quietElapsed: Duration = Duration.ZERO

    /**
     * Feeds one Generation Frame: [activity] now, [elapsed] since the previous
     * frame, and [strokeCount] in the current Drawing (including the just-added
     * stroke). Returns true iff this frame **completes** the current Drawing.
     */
    fun onFrame(activity: ActivityLevel, elapsed: Duration, strokeCount: Int): Boolean {
        if (strokeCount >= preset.maxStrokesPerDrawing) {
            quietElapsed = Duration.ZERO
            return true
        }
        if (activity.value < preset.quietThreshold) {
            quietElapsed += elapsed
            if (quietElapsed >= preset.quietDwell) {
                quietElapsed = Duration.ZERO
                return true
            }
        } else {
            quietElapsed = Duration.ZERO
        }
        return false
    }
}
