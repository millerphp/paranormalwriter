package com.paranormalwriter.core.selection

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.DrawingPreset
import com.paranormalwriter.core.domain.EntropySource
import com.paranormalwriter.core.domain.PlacementId
import com.paranormalwriter.core.domain.SelectedStroke
import com.paranormalwriter.core.domain.SignalSnapshot
import com.paranormalwriter.core.domain.StrokeId
import kotlin.math.floor
import kotlin.time.Duration

/**
 * Pure Stroke Selection (ADR 002): the *which-stroke* index pull (Voice-style) and
 * the *where/how* placement mapping (Image-style). Deterministic given its inputs.
 */
object Selection {

    /**
     * Index pull: `floor(((Σ W[s]·signal[s]) + ditherIdx) mod 1 · bankSize)`,
     * clamped to `[0, bankSize)`. [bankSize] must be positive.
     */
    fun mapIndex(snapshot: SignalSnapshot, preset: DrawingPreset, bankSize: Int, ditherIdx: Double): Int {
        require(bankSize > 0) { "bankSize must be positive: $bankSize" }
        var acc = ditherIdx
        for ((id, value) in snapshot.signals) {
            acc += preset.indexWeight(id) * value
        }
        val frac = acc - floor(acc) // wrap into [0,1)
        return floor(frac * bankSize).toInt().coerceIn(0, bankSize - 1)
    }

    /**
     * Placement mapping: per attribute,
     * `clamp(base[p] + Σ M[p,s]·signal[s] + dither(p), min, max)`.
     */
    fun mapPlacement(
        snapshot: SignalSnapshot,
        preset: DrawingPreset,
        dither: (PlacementId) -> Double,
    ): Map<PlacementId, Double> = PlacementId.entries.associateWith { p ->
        val range = preset.range(p)
        var value = preset.base(p)
        for ((id, signal) in snapshot.signals) {
            value += preset.placementWeight(p, id) * signal
        }
        value += dither(p)
        value.coerceIn(range.min, range.max)
    }

    /**
     * Selects one [SelectedStroke] from the current room state — index pull +
     * placement, both dithered by [entropy] — recording the readings.
     */
    fun selectStroke(
        snapshot: SignalSnapshot,
        activity: ActivityLevel,
        preset: DrawingPreset,
        bankSize: Int,
        entropy: EntropySource,
        drawingIndex: Int,
        offset: Duration,
        id: StrokeId,
    ): SelectedStroke {
        val bankIndex = mapIndex(snapshot, preset, bankSize, entropy.dither(preset.indexDither))
        val placement = mapPlacement(snapshot, preset) { entropy.dither(preset.placementDither) }
        return SelectedStroke(
            id = id,
            offset = offset,
            drawingIndex = drawingIndex,
            bankIndex = bankIndex,
            placement = placement,
            signals = snapshot.signals,
            activityLevel = activity,
        )
    }
}
