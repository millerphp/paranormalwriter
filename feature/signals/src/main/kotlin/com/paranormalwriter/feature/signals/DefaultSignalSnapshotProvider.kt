package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalInput
import com.paranormalwriter.core.domain.SignalSnapshot
import com.paranormalwriter.core.domain.SignalSnapshotProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Thin adapter that aggregates live [SignalInput]s into the current
 * [SignalSnapshot] and [ActivityLevel] (ADR 002/004). EXCLUDED from the JaCoCo
 * gate: it only wires Flows into the pure [SnapshotAggregator] /
 * [ActivityCalculator], which ARE gated to 100%. Its pull-based aggregation is
 * verified end-to-end in JVM tests via [AggregatingSnapshotState] + fake inputs.
 *
 * Call [start] within a Session-scoped [CoroutineScope] to begin collecting; the
 * scope's cancellation stops collection.
 */
class DefaultSignalSnapshotProvider(
    private val inputs: List<SignalInput>,
    private val clock: Clock = Clock.systemUTC(),
) : SignalSnapshotProvider {

    private val latest = ConcurrentHashMap<SignalId, Double>()
    private val state = AggregatingSnapshotState()

    override val hasLiveSignals: Boolean
        get() = inputs.any { it.isAvailable }

    /** Begins collecting readings from every available input on [scope]. */
    fun start(scope: CoroutineScope) {
        val available = inputs.filter { it.isAvailable }.map { it.readings() }
        if (available.isEmpty()) return
        scope.launch {
            merge(*available.toTypedArray()).collect { reading ->
                latest.putAll(reading)
                state.observe(reading)
            }
        }
    }

    override fun currentSnapshot(): SignalSnapshot {
        val signals = if (hasLiveSignals) HashMap(latest) else emptyMap()
        return SnapshotAggregator.snapshot(Instant.now(clock), signals)
    }

    override fun activityLevel(): ActivityLevel =
        if (hasLiveSignals) state.activity() else ActivityLevel(0.0)
}
