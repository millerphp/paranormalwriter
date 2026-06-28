package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.SignalId
import kotlin.math.abs

/**
 * Maintains a sliding window of recent Signal snapshots and computes the
 * [ActivityLevel] — a smoothed measure of recent change across Signals, in
 * `[0,1)` (ADR 004 / F-002).
 *
 * Algorithm (pure, deterministic, fully unit-tested):
 *
 * 1. On each [push] of a normalized Signal map, compute the **mean absolute
 *    change** of each Signal versus the previous snapshot, averaged over the
 *    Signals present in both. This per-step "instantaneous activity" is in
 *    `[0,1)` because every Signal value is in `[0,1)`.
 * 2. Keep the most recent [WINDOW_SIZE] instantaneous-activity values in a
 *    sliding window.
 * 3. [current] returns the window's arithmetic mean (the smoothing), clamped to
 *    `[0,1)`.
 *
 * The window length and smoothing function are the F-002 "Activity Level
 * window/smoothing" tuning values, pinned here as named constants.
 *
 * Not thread-safe; the owning provider serializes access.
 */
class ActivityCalculator {

    private var previous: Map<SignalId, Double>? = null
    private val window: ArrayDeque<Double> = ArrayDeque()

    /**
     * Feeds the latest normalized Signal readings. The first snapshot has no
     * predecessor to diff against, so it contributes no activity sample.
     */
    fun push(signals: Map<SignalId, Double>) {
        val prior = previous
        if (prior != null) {
            window.addLast(meanAbsoluteChange(prior, signals))
            if (window.size > WINDOW_SIZE) {
                window.removeFirst()
            }
        }
        previous = signals
    }

    /**
     * The current smoothed [ActivityLevel]: the mean of the windowed
     * instantaneous-activity samples. Empty window → `ActivityLevel(0.0)`.
     */
    fun current(): ActivityLevel {
        if (window.isEmpty()) return ActivityLevel(0.0)
        val mean = window.sum() / window.size
        return ActivityLevel(mean.coerceIn(0.0, MAX_ACTIVITY))
    }

    /** Discards all accumulated history (e.g. when signals go away). */
    fun reset() {
        previous = null
        window.clear()
    }

    private fun meanAbsoluteChange(
        prior: Map<SignalId, Double>,
        next: Map<SignalId, Double>,
    ): Double {
        val shared = prior.keys.intersect(next.keys)
        if (shared.isEmpty()) return 0.0
        val totalChange = shared.sumOf { signal ->
            abs(next.getValue(signal) - prior.getValue(signal))
        }
        return totalChange / shared.size
    }

    companion object {
        /**
         * Number of recent instantaneous-activity samples averaged for smoothing
         * (F-002 Activity Level window). Roughly a few seconds of change at
         * typical sensor cadence.
         */
        const val WINDOW_SIZE: Int = 10

        /** Largest Activity Level that stays strictly within `[0,1)`. */
        const val MAX_ACTIVITY: Double = 0.999999
    }
}
