package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SnapshotAggregatorTest {

    private val at: Instant = Instant.ofEpochMilli(1_000)

    @Test
    fun empty_readings_produce_empty_snapshot() {
        val snapshot = SnapshotAggregator.snapshot(at, emptyMap())
        assertTrue(snapshot.signals.isEmpty())
        assertEquals(at, snapshot.capturedAt)
    }

    @Test
    fun merges_signal_values() {
        val snapshot = SnapshotAggregator.snapshot(
            at,
            mapOf(SignalId.LIGHT to 0.3, SignalId.AUDIO_RMS to 0.6),
        )
        assertEquals(0.3, snapshot.signals.getValue(SignalId.LIGHT), 1e-9)
        assertEquals(0.6, snapshot.signals.getValue(SignalId.AUDIO_RMS), 1e-9)
    }

    @Test
    fun snapshot_copies_the_source_map() {
        val source = mutableMapOf(SignalId.LIGHT to 0.3)
        val snapshot = SnapshotAggregator.snapshot(at, source)
        source[SignalId.LIGHT] = 0.9
        // The snapshot retains the value captured at build time.
        assertEquals(0.3, snapshot.signals.getValue(SignalId.LIGHT), 1e-9)
    }
}
