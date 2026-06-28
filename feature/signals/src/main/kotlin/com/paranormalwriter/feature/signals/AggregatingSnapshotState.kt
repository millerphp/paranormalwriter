package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalSnapshot
import java.time.Instant

/**
 * Pure, gated aggregation state shared by the [DefaultSignalSnapshotProvider]:
 * folds incoming Signal readings into a running latest-value map and feeds the
 * [ActivityCalculator], producing the current [SignalSnapshot] /
 * [ActivityLevel]. Keeping this logic here (not in the Android adapter) lets the
 * fan-out (one capture → consumers, ADR 008) and aggregation be unit-tested.
 *
 * Not thread-safe; the owning provider serializes calls (single collector).
 */
class AggregatingSnapshotState {

    private val latest = LinkedHashMap<SignalId, Double>()
    private val activity = ActivityCalculator()

    /** Folds one input reading: later values for a Signal overwrite earlier. */
    fun observe(reading: Map<SignalId, Double>) {
        latest.putAll(reading)
        activity.push(latest.toMap())
    }

    /** The current latest-value snapshot at [capturedAt]. */
    fun snapshot(capturedAt: Instant): SignalSnapshot =
        SnapshotAggregator.snapshot(capturedAt, latest)

    /** The smoothed [ActivityLevel] across recent observations. */
    fun activity(): ActivityLevel = activity.current()

    /** True once at least one reading has been observed. */
    fun hasObservations(): Boolean = latest.isNotEmpty()

    /** Discards all accumulated state. */
    fun reset() {
        latest.clear()
        activity.reset()
    }
}
