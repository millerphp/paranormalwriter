package com.paranormalwriter.data.presets

import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SignalId
import com.paranormalwriter.core.domain.validate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DefaultDrawingPresetTest {

    private val preset = DefaultDrawingPreset

    @Test
    fun `is a valid preset`() {
        preset.validate()
    }

    @Test
    fun `exposes canvas and a non-empty ascending palette`() {
        assertEquals(720, preset.canvasSize.width)
        assertTrue(preset.inkPalette.isNotEmpty())
        val positions = preset.inkPalette.map { it.position }
        assertEquals(positions.sorted(), positions)
    }

    @Test
    fun `defines index weight, base, and range for every key`() {
        for (s in SignalId.entries) assertTrue(preset.indexWeight(s) >= 0.0)
        for (p in PlacementId.entries) {
            val r = preset.range(p)
            assertTrue(preset.base(p) in r.min..r.max)
        }
        assertTrue(preset.indexDither >= 0.0)
        assertTrue(preset.placementDither >= 0.0)
    }

    @Test
    fun `placement weight returns configured and default-zero values`() {
        // Configured cell.
        assertTrue(preset.placementWeight(PlacementId.LEAN, SignalId.ACCELEROMETER_MAGNITUDE) > 0.0)
        // Unconfigured cell falls back to zero.
        assertEquals(0.0, preset.placementWeight(PlacementId.WIDTH, SignalId.LIGHT))
    }

    @Test
    fun `boundary and timing constants are sensible`() {
        assertTrue(preset.minInterval <= preset.maxInterval)
        assertTrue(preset.maxStrokesPerDrawing >= 1)
        assertTrue(preset.quietThreshold in 0.0..<1.0)
    }
}
