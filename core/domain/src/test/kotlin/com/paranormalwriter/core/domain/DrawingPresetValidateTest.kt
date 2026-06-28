package com.paranormalwriter.core.domain

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** A fully-valid [DrawingPreset] whose fields can be overridden one at a time. */
private class FakePreset(
    override val canvasSize: CanvasSize = CanvasSize(100, 100),
    override val inkPalette: List<PaletteStop> = listOf(PaletteStop(0.0, 0xFF000000.toInt())),
    override val indexDither: Double = 0.0,
    override val placementDither: Double = 0.0,
    override val minInterval: Duration = 100.milliseconds,
    override val maxInterval: Duration = 1.seconds,
    override val rateJitter: Duration = Duration.ZERO,
    override val quietThreshold: Double = 0.1,
    override val quietDwell: Duration = 1.seconds,
    override val maxStrokesPerDrawing: Int = 10,
    override val activityWindow: Duration = 1.seconds,
    private val baseOverride: Map<PlacementId, Double> = emptyMap(),
) : DrawingPreset {
    override fun indexWeight(signal: SignalId): Double = 0.2
    override fun base(p: PlacementId): Double = baseOverride[p] ?: 0.5
    override fun range(p: PlacementId): PlacementRange = PlacementRange(0.0, 1.0)
    override fun placementWeight(p: PlacementId, signal: SignalId): Double = 0.0
}

class DrawingPresetValidateTest {

    @Test
    fun `a fully valid preset passes`() {
        FakePreset().validate()
    }

    @Test
    fun `rejects each broken invariant`() {
        val cases = listOf(
            FakePreset(inkPalette = emptyList()),
            FakePreset(baseOverride = mapOf(PlacementId.SIZE to 2.0)), // base above range max
            FakePreset(baseOverride = mapOf(PlacementId.SIZE to -1.0)), // base below range min
            FakePreset(indexDither = -0.1),
            FakePreset(placementDither = -0.1),
            FakePreset(minInterval = Duration.ZERO),
            FakePreset(minInterval = 2.seconds, maxInterval = 1.seconds),
            FakePreset(rateJitter = (-1).milliseconds),
            FakePreset(quietThreshold = 1.0),
            FakePreset(quietDwell = Duration.ZERO),
            FakePreset(maxStrokesPerDrawing = 0),
            FakePreset(activityWindow = Duration.ZERO),
        )
        for (preset in cases) {
            assertThrows(IllegalArgumentException::class.java) { preset.validate() }
        }
    }
}
