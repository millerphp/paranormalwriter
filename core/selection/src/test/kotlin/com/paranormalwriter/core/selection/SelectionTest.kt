package com.paranormalwriter.core.selection

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.SignalSnapshot
import com.paranormalwriter.core.domain.StrokeId
import com.paranormalwriter.data.presets.DefaultDrawingPreset
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import kotlin.time.Duration

class SelectionTest {

    private val preset = DefaultDrawingPreset
    private val bankSize = 639
    private fun snap(vararg s: Pair<SignalId, Double>) = SignalSnapshot(Instant.EPOCH, mapOf(*s))

    @Test
    fun `index pull is deterministic and bounded`() {
        val s = snap(SignalId.ACCELEROMETER_MAGNITUDE to 0.4, SignalId.LIGHT to 0.7)
        val i1 = Selection.mapIndex(s, preset, bankSize, 0.01)
        val i2 = Selection.mapIndex(s, preset, bankSize, 0.01)
        assertEquals(i1, i2)
        assertTrue(i1 in 0 until bankSize)
    }

    @Test
    fun `index pull spans the bank across the input range`() {
        val seen = sortedSetOf<Int>()
        var d = 0.0
        while (d < 1.0) {
            seen += Selection.mapIndex(snap(), preset, bankSize, d)
            d += 0.01
        }
        // The dither sweep alone should hit a wide spread of indices.
        assertTrue(seen.size > 50, "expected wide index coverage, got ${seen.size}")
    }

    @Test
    fun `index pull rejects non-positive bank size`() {
        assertThrows(IllegalArgumentException::class.java) { Selection.mapIndex(snap(), preset, 0, 0.0) }
    }

    @Test
    fun `placement is always within range`() {
        val s = snap(
            SignalId.ACCELEROMETER_MAGNITUDE to 0.9,
            SignalId.MAGNETOMETER_MAGNITUDE to 0.9,
            SignalId.AUDIO_RMS to 0.9,
            SignalId.LIGHT to 0.9,
            SignalId.AUDIO_SPECTRAL_CENTROID to 0.9,
        )
        val placement = Selection.mapPlacement(s, preset) { 0.5 } // large dither too
        for (p in PlacementId.entries) {
            val r = preset.range(p)
            assertTrue(placement.getValue(p) in r.min..r.max, "$p out of range")
        }
    }

    @Test
    fun `placement responds monotonically to a positively-weighted signal`() {
        fun lean(accel: Double) =
            Selection.mapPlacement(snap(SignalId.ACCELEROMETER_MAGNITUDE to accel), preset) { 0.0 }
                .getValue(PlacementId.LEAN)
        // LEAN has a positive ACCELEROMETER weight; before clamping, it rises with it.
        assertTrue(lean(0.1) < lean(0.2))
        assertTrue(lean(0.2) < lean(0.3))
    }

    @Test
    fun `selectStroke produces a valid stroke carrying its readings`() {
        val s = snap(SignalId.LIGHT to 0.3)
        val stroke = Selection.selectStroke(
            snapshot = s,
            activity = ActivityLevel(0.4),
            preset = preset,
            bankSize = bankSize,
            entropy = SeedableEntropySource(1),
            drawingIndex = 2,
            offset = Duration.ZERO,
            id = StrokeId("x"),
        )
        assertTrue(stroke.bankIndex in 0 until bankSize)
        assertEquals(2, stroke.drawingIndex)
        assertEquals(0.3, stroke.signals[SignalId.LIGHT])
        assertEquals(ActivityLevel(0.4), stroke.activityLevel)
        assertEquals(PlacementId.entries.size, stroke.placement.size)
    }
}
