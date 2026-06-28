package com.paranormalwriter.core.selection

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.data.presets.DefaultDrawingPreset
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class TimingAndBoundaryTest {

    private val preset = DefaultDrawingPreset

    @Test
    fun `interval shortens as activity rises and stays within bounds`() {
        val calm = Timing.generationInterval(ActivityLevel(0.0), preset, Duration.ZERO)
        val busy = Timing.generationInterval(ActivityLevel(0.99), preset, Duration.ZERO)
        assertTrue(busy <= calm, "higher activity must not lengthen the interval")
        assertTrue(calm in preset.minInterval..preset.maxInterval)
        assertTrue(busy in preset.minInterval..preset.maxInterval)
    }

    @Test
    fun `jitter is added on top`() {
        val withJitter = Timing.generationInterval(ActivityLevel(0.5), preset, 100.milliseconds)
        val without = Timing.generationInterval(ActivityLevel(0.5), preset, Duration.ZERO)
        assertTrue(withJitter == without + 100.milliseconds)
    }

    @Test
    fun `boundary completes at the stroke cap`() {
        val b = DrawingBoundary(preset)
        assertTrue(b.onFrame(ActivityLevel(0.5), 100.milliseconds, preset.maxStrokesPerDrawing))
    }

    @Test
    fun `boundary completes after a sustained lull and not before`() {
        val b = DrawingBoundary(preset)
        // quiet (< A_quiet) but not yet T_quiet
        assertFalse(b.onFrame(ActivityLevel(0.05), 1.seconds, 1))
        // crossing T_quiet completes
        assertTrue(b.onFrame(ActivityLevel(0.05), 2.seconds, 2))
    }

    @Test
    fun `activity above threshold resets the quiet dwell`() {
        val b = DrawingBoundary(preset)
        assertFalse(b.onFrame(ActivityLevel(0.05), 1.seconds, 1)) // dwell = 1s
        assertFalse(b.onFrame(ActivityLevel(0.5), 1.seconds, 1)) // active → reset
        // After reset, 1s of quiet is not enough to complete (proves the reset).
        assertFalse(b.onFrame(ActivityLevel(0.05), 1.seconds, 1))
    }
}
