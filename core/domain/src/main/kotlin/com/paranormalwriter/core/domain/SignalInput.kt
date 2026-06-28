package com.paranormalwriter.core.domain

import kotlinx.coroutines.flow.Flow

/**
 * One source of environmental data — a Sensor Input or the Ambient Audio Input —
 * exposed as one or more [SignalId]s normalized to `[0,1)` (GLOSSARY: Signal
 * Input; ADR 002/016). The raw values drive the "pull". Each input is narrow
 * (ISP): it knows its own Signals and nothing about selection, Strokes, or other
 * inputs.
 *
 * See `/spec/interfaces/signal-input.md`.
 */
interface SignalInput {

    /** The Signals this input can contribute. Stable for the input's lifetime. */
    val provides: Set<SignalId>

    /** True when the backing hardware exists AND any needed permission is granted. */
    val isAvailable: Boolean

    /**
     * Stream of normalized Signal readings as they arrive. Keys are a subset of
     * [provides]; values are in `[0,1)` (already range-mapped and clamped). Emits
     * nothing while [isAvailable] is false — absence is not an error.
     */
    fun readings(): Flow<Map<SignalId, Double>>
}
