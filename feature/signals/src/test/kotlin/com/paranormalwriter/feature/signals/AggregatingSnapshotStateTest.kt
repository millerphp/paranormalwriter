package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class AggregatingSnapshotStateTest {

    private val at: Instant = Instant.ofEpochMilli(1_000)

    @Test
    fun starts_with_no_observations_and_empty_snapshot() {
        val state = AggregatingSnapshotState()
        assertFalse(state.hasObservations())
        assertTrue(state.snapshot(at).signals.isEmpty())
        assertEquals(0.0, state.activity().value, TOLERANCE)
    }

    @Test
    fun folds_latest_value_per_signal() {
        val state = AggregatingSnapshotState()
        state.observe(mapOf(SignalId.LIGHT to 0.2))
        state.observe(mapOf(SignalId.LIGHT to 0.7))
        assertTrue(state.hasObservations())
        assertEquals(0.7, state.snapshot(at).signals.getValue(SignalId.LIGHT), TOLERANCE)
    }

    @Test
    fun retains_signals_from_different_inputs() {
        val state = AggregatingSnapshotState()
        state.observe(mapOf(SignalId.LIGHT to 0.2))
        state.observe(mapOf(SignalId.AUDIO_RMS to 0.5))
        val snapshot = state.snapshot(at)
        assertEquals(0.2, snapshot.signals.getValue(SignalId.LIGHT), TOLERANCE)
        assertEquals(0.5, snapshot.signals.getValue(SignalId.AUDIO_RMS), TOLERANCE)
    }

    @Test
    fun activity_reflects_change_across_observations() {
        val state = AggregatingSnapshotState()
        state.observe(mapOf(SignalId.LIGHT to 0.0))
        state.observe(mapOf(SignalId.LIGHT to 0.4))
        assertTrue(state.activity().value > 0.0)
    }

    @Test
    fun reset_clears_snapshot_and_activity() {
        val state = AggregatingSnapshotState()
        state.observe(mapOf(SignalId.LIGHT to 0.0))
        state.observe(mapOf(SignalId.LIGHT to 0.5))
        state.reset()
        assertFalse(state.hasObservations())
        assertTrue(state.snapshot(at).signals.isEmpty())
        assertEquals(0.0, state.activity().value, TOLERANCE)
    }

    companion object {
        private const val TOLERANCE = 1e-6
    }
}
