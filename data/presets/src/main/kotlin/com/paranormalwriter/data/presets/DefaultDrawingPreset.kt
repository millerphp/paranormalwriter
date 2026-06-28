package com.paranormalwriter.data.presets

import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.DrawingPreset
import com.paranormalwriter.core.domain.PaletteStop
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.PlacementRange
import com.paranormalwriter.core.domain.SignalId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * The single built-in, read-only Default Drawing Preset (ADR 006, F-006). All
 * tuning lives here as named constants — no magic numbers elsewhere. Provisional
 * selection/timing/boundary values are refined on device (M3/M9).
 */
object DefaultDrawingPreset : DrawingPreset {

    override val canvasSize: CanvasSize = CanvasSize(720, 720)

    // ParaKit ink: mint → soft-blue → pale, full alpha.
    override val inkPalette: List<PaletteStop> = listOf(
        PaletteStop(0.0, 0xFF7CF7C7.toInt()),
        PaletteStop(0.5, 0xFF8EB8FF.toInt()),
        PaletteStop(1.0, 0xFFE5EEF8.toInt()),
    )

    // --- Selection Matrix (index pull, ADR 002) ---
    private val indexWeights = mapOf(
        SignalId.ACCELEROMETER_MAGNITUDE to 0.30,
        SignalId.MAGNETOMETER_MAGNITUDE to 0.25,
        SignalId.LIGHT to 0.15,
        SignalId.AUDIO_RMS to 0.20,
        SignalId.AUDIO_SPECTRAL_CENTROID to 0.10,
    )
    override fun indexWeight(signal: SignalId): Double = indexWeights.getValue(signal)
    override val indexDither: Double = 0.02

    // --- Placement bases, ranges, and Placement Matrix (ADR 002/018) ---
    // Attributes modulate the pen's shape & flow, not an absolute position.
    private val bases = mapOf(
        PlacementId.ADVANCE to 0.4, // kerning gap after each mark
        PlacementId.DRIFT to 0.5, // 0.5 = on the baseline
        PlacementId.SIZE to 0.08, // small marks → many per line (writing, not stamps)
        PlacementId.LEAN to 0.5, // 0.5 = upright
        PlacementId.WIDTH to 3.0,
        PlacementId.OPACITY to 0.85,
        PlacementId.HUE to 0.5,
    )
    private val ranges = mapOf(
        PlacementId.ADVANCE to PlacementRange(0.0, 1.0),
        PlacementId.DRIFT to PlacementRange(0.0, 1.0),
        PlacementId.SIZE to PlacementRange(0.05, 0.13),
        PlacementId.LEAN to PlacementRange(0.0, 1.0),
        PlacementId.WIDTH to PlacementRange(1.5, 5.0),
        PlacementId.OPACITY to PlacementRange(0.5, 1.0),
        PlacementId.HUE to PlacementRange(0.0, 1.0),
    )
    // M[p,s]: how each Signal modulates each attribute (absent → 0). Kept small so
    // values vary within range rather than saturating.
    private val placementMatrix: Map<PlacementId, Map<SignalId, Double>> = mapOf(
        PlacementId.ADVANCE to mapOf(SignalId.AUDIO_RMS to 0.4),
        PlacementId.DRIFT to mapOf(SignalId.MAGNETOMETER_MAGNITUDE to 0.5, SignalId.ACCELEROMETER_MAGNITUDE to 0.3),
        PlacementId.SIZE to mapOf(SignalId.AUDIO_RMS to 0.06, SignalId.LIGHT to 0.03),
        PlacementId.LEAN to mapOf(SignalId.ACCELEROMETER_MAGNITUDE to 0.5),
        PlacementId.WIDTH to mapOf(SignalId.AUDIO_RMS to 1.5),
        PlacementId.OPACITY to mapOf(SignalId.LIGHT to 0.3),
        PlacementId.HUE to mapOf(SignalId.AUDIO_SPECTRAL_CENTROID to 0.6, SignalId.LIGHT to 0.2),
    )
    override fun base(p: PlacementId): Double = bases.getValue(p)
    override fun range(p: PlacementId): PlacementRange = ranges.getValue(p)
    override fun placementWeight(p: PlacementId, signal: SignalId): Double =
        placementMatrix[p]?.get(signal) ?: 0.0
    override val placementDither: Double = 0.03

    // --- Generation Rate (ADR 004) ---
    override val minInterval: Duration = 250.milliseconds
    override val maxInterval: Duration = 4.seconds
    override val rateJitter: Duration = 150.milliseconds

    // --- Drawing Boundary / Activity Lull (ADR 004) ---
    override val quietThreshold: Double = 0.12
    override val quietDwell: Duration = 2500.milliseconds
    override val maxStrokesPerDrawing: Int = 120

    override val activityWindow: Duration = 1500.milliseconds
}
