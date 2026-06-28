package com.paranormalwriter.core.domain

import java.time.Instant

/**
 * Normalized values of all active Signals at one instant (GLOSSARY: Signal
 * Snapshot). Each value is in `[0,1)`. Signals absent from the map are unavailable
 * at this instant. Stored verbatim on each Stroke Log entry as its "readings".
 */
data class SignalSnapshot(
    val capturedAt: Instant,
    val signals: Map<SignalId, Double>,
) {
    init {
        require(signals.values.all { it in 0.0..<1.0 }) {
            "Signal values must be normalized to [0,1)"
        }
    }
}

/** Smoothed recent change across Signals, in `[0,1)` (GLOSSARY: Activity Level). */
@JvmInline
value class ActivityLevel(val value: Double) {
    init { require(value in 0.0..<1.0) { "ActivityLevel must be in [0,1): $value" } }
}
