package com.paranormalwriter.core.domain

/**
 * Aggregates the live [SignalInput]s into the current [SignalSnapshot] and the
 * current [ActivityLevel] — the two things the Stroke Selector reads (GLOSSARY:
 * Signal Snapshot Provider; ADR 002/004). The Stroke Selector depends on this
 * abstraction, never on concrete sensors (DIP).
 *
 * See `/spec/interfaces/signal-snapshot-provider.md`.
 */
interface SignalSnapshotProvider {

    /** True if at least one [SignalInput] is available and contributing. */
    val hasLiveSignals: Boolean

    /**
     * Latest normalized Signal values across all available inputs. When
     * [hasLiveSignals] is false the snapshot's signal map is empty — callers
     * (the Stroke Selector) then take the Entropy Source fallback (ADR 002).
     */
    fun currentSnapshot(): SignalSnapshot

    /**
     * Smoothed measure of recent change across Signals over a sliding window.
     * Window length + smoothing function are named config (F-002). Returns
     * [ActivityLevel] `0.0` when there are no live signals.
     */
    fun activityLevel(): ActivityLevel
}
