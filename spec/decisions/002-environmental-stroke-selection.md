# 002 — Environmental Stroke Selection (Raw-Pull Index + Continuous Placement)

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

The brief: environmental inputs **select** strokes — "similar to how the inputs
select a word in the voice app" — and those strokes combine into a picture. So the
*which-stroke* decision must mirror _Paranormal Voice_'s word selection (a pull
from an indexed bank driven by the Signal Snapshot), not a from-scratch synthesis.
But a stroke, unlike a word, must also be **placed** on the Canvas — given a
position, scale, rotation, and ink — and that is naturally a continuous mapping
like _Paranormal Image_'s parameter mapping. The model must be deterministic and
pure for testability, and must never "lock" in a static room.

## Decision

Stroke Selection is a **pure function** of the current Signal Snapshot, the
Drawing Preset, the Stroke Bank size, and a bounded Entropy Source dither. It has
two parts producing one **Selected Stroke** per Generation Frame:

1. **Index pull (which stroke — Voice-style).** A weighted reduction of the Signal
   Snapshot through the Preset's **Selection Matrix** yields a value in `[0,1)`,
   perturbed by a bounded dither `ε_idx`, then scaled to a Stroke Bank index:
   `index = floor(((Σ_s W[s]·signal[s]) + dither) mod 1 · bankSize)`. This is the
   direct analog of Voice's raw-pull word selection (`Selection.mapIndex`).
2. **Placement (where/how — Image-style).** For each placement attribute `p`
   (`x, y, scale, rotation, width, opacity, hue`):
   `value = clamp(base[p] + Σ_s M[p,s]·signal[s] + dither_p, min[p], max[p])` —
   bases, ranges, and the **Placement Matrix** `M` come from the active Drawing
   Preset; `dither_p ≤ ε_place` from the Entropy Source. Always clamped into range.

The Stroke Selector applies this continuously and emits `Flow<SelectedStroke>`.
The selection math (`Selection.mapIndex`, `Selection.mapPlacement`) is **pure** in
`:core:selection` and reaches the 100% coverage gate.

**No-signal fallback.** When no Signal Inputs are available, the index and
placement are driven by the Entropy Source's uniform fallback (bounded drift), and
the degraded "no environmental input" state is surfaced explicitly — never a
silent pretence that the room is driving (ADR 002 mirrors Voice/Image).

## Consequences

- The *which-stroke* behaviour is faithful to the Voice brief; the *where/how* is
  faithful to the Image-style mapping — the app genuinely blends both siblings.
- Testable properties (F-002): **determinism** (same snapshot+dither+seed → same
  Selected Stroke); **index coverage** (the full Signal range spans the bank);
  **monotonic placement response**; **bounded placement** (always in range);
  **no-lock** (dither keeps strokes varying under a constant snapshot).
- Concrete tuning (Selection Matrix `W`, Placement Matrix `M`, ranges, `ε_idx`,
  `ε_place`) lives in the Default Preset / `SelectionConfig` (F-002/F-006), not in
  code as magic numbers.

## Supersedes / Superseded by

None. Timing: ADR 004. Composition/render of the selected strokes: ADR 005. Bank:
ADR 010.
