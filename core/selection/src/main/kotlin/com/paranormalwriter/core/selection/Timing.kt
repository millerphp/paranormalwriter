package com.paranormalwriter.core.selection

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.DrawingPreset
import kotlin.time.Duration

/**
 * Pure Generation-Rate timing (ADR 004): higher Activity Level → shorter interval,
 * clamped to the preset bounds, plus jitter.
 */
object Timing {
    /** `clamp(T_max − a·(T_max − T_min), T_min, T_max) + jitter`. */
    fun generationInterval(activity: ActivityLevel, preset: DrawingPreset, jitter: Duration): Duration {
        val span = preset.maxInterval - preset.minInterval
        val base = preset.maxInterval - span * activity.value
        return base.coerceIn(preset.minInterval, preset.maxInterval) + jitter
    }
}
