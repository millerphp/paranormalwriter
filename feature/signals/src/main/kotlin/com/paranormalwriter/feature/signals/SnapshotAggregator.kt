package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalSnapshot
import java.time.Instant

/**
 * Merges the latest per-Signal readings reported by the available Signal Inputs
 * into a single [SignalSnapshot] (ADR 002). Pure and side-effect free.
 *
 * Aggregation rule: later writes for a Signal overwrite earlier ones (the caller
 * folds readings in arrival order, so the most recent value wins). When there are
 * no live readings, [snapshot] yields an empty Signal map — the no-signal state
 * the Stroke Selector falls back from.
 */
object SnapshotAggregator {

    /**
     * Builds a [SignalSnapshot] at [capturedAt] from the [latestBySignal] map.
     * An empty map produces the empty (no-signal) snapshot. Values are assumed
     * already normalized to `[0,1)` by the [SignalNormalizer]; the
     * [SignalSnapshot] invariant enforces the range.
     */
    fun snapshot(
        capturedAt: Instant,
        latestBySignal: Map<SignalId, Double>,
    ): SignalSnapshot = SignalSnapshot(capturedAt = capturedAt, signals = latestBySignal.toMap())
}
