package com.paranormalwriter.feature.signals

import com.paranormalwriter.core.domain.SignalId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityCalculatorTest {

    @Test
    fun empty_calculator_reports_zero_activity() {
        assertEquals(0.0, ActivityCalculator().current().value, TOLERANCE)
    }

    @Test
    fun first_push_has_no_predecessor_and_stays_zero() {
        val calc = ActivityCalculator()
        calc.push(mapOf(SignalId.LIGHT to 0.5))
        assertEquals(0.0, calc.current().value, TOLERANCE)
    }

    @Test
    fun constant_signal_yields_zero_activity() {
        val calc = ActivityCalculator()
        repeat(5) { calc.push(mapOf(SignalId.LIGHT to 0.5)) }
        assertEquals(0.0, calc.current().value, TOLERANCE)
    }

    @Test
    fun change_produces_positive_activity() {
        val calc = ActivityCalculator()
        calc.push(mapOf(SignalId.LIGHT to 0.0))
        calc.push(mapOf(SignalId.LIGHT to 0.4))
        // Single sample, mean abs change of one signal = 0.4.
        assertEquals(0.4, calc.current().value, TOLERANCE)
    }

    @Test
    fun mean_absolute_change_averages_shared_signals() {
        val calc = ActivityCalculator()
        calc.push(mapOf(SignalId.LIGHT to 0.0, SignalId.AUDIO_RMS to 0.0))
        calc.push(mapOf(SignalId.LIGHT to 0.2, SignalId.AUDIO_RMS to 0.6))
        // (0.2 + 0.6) / 2 = 0.4.
        assertEquals(0.4, calc.current().value, TOLERANCE)
    }

    @Test
    fun disjoint_signals_contribute_zero_change() {
        val calc = ActivityCalculator()
        calc.push(mapOf(SignalId.LIGHT to 0.5))
        calc.push(mapOf(SignalId.AUDIO_RMS to 0.5))
        // No shared signals between consecutive snapshots → 0 change sample.
        assertEquals(0.0, calc.current().value, TOLERANCE)
    }

    @Test
    fun smoothing_averages_over_window() {
        val calc = ActivityCalculator()
        calc.push(mapOf(SignalId.LIGHT to 0.0))
        calc.push(mapOf(SignalId.LIGHT to 0.2)) // change 0.2
        calc.push(mapOf(SignalId.LIGHT to 0.2)) // change 0.0
        // mean of [0.2, 0.0] = 0.1.
        assertEquals(0.1, calc.current().value, TOLERANCE)
    }

    @Test
    fun window_slides_dropping_oldest_samples() {
        val calc = ActivityCalculator()
        // First a big change, then WINDOW_SIZE calm steps push it out of the window.
        calc.push(mapOf(SignalId.LIGHT to 0.0))
        calc.push(mapOf(SignalId.LIGHT to 0.9)) // big change sample
        repeat(ActivityCalculator.WINDOW_SIZE) {
            calc.push(mapOf(SignalId.LIGHT to 0.9)) // calm
        }
        // The big change has slid out; only calm samples remain.
        assertEquals(0.0, calc.current().value, TOLERANCE)
    }

    @Test
    fun activity_clamped_below_one() {
        val calc = ActivityCalculator()
        // Maximal possible per-step change is just under 1.0.
        calc.push(mapOf(SignalId.LIGHT to 0.0))
        calc.push(mapOf(SignalId.LIGHT to 0.999999))
        assertTrue(calc.current().value < 1.0)
    }

    @Test
    fun reset_clears_history() {
        val calc = ActivityCalculator()
        calc.push(mapOf(SignalId.LIGHT to 0.0))
        calc.push(mapOf(SignalId.LIGHT to 0.5))
        calc.reset()
        assertEquals(0.0, calc.current().value, TOLERANCE)
        // After reset the next push again has no predecessor.
        calc.push(mapOf(SignalId.LIGHT to 0.9))
        assertEquals(0.0, calc.current().value, TOLERANCE)
    }

    companion object {
        private const val TOLERANCE = 1e-6
    }
}
