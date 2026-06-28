# 006 — Single Built-in, Read-Only Default Drawing Preset

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

The output's look and behaviour are entirely data: Canvas dimensions, Ink Palette,
the Selection Matrix (index-pull weighting), placement bases/ranges and the
Placement Matrix, Generation Rate bounds, and the Drawing Boundary constants. v1
needs exactly one coherent, well-tuned configuration; preset selection/editing is
out of scope. This mirrors the sibling apps' single Default Preset.

## Decision

- v1 ships **one** built-in, **read-only** **Drawing Preset** — the **Default
  Preset** — in `:data:presets`, satisfying the `DrawingPreset` contract.
- It defines, as **named constants** (no magic numbers):
  - `CANVAS_WIDTH`, `CANVAS_HEIGHT`;
  - the **Ink Palette**;
  - the **Selection Matrix** `W` (per-Signal weight on the index pull) and index
    dither `ε_idx`;
  - for each placement attribute (`x, y, scale, rotation, width, opacity, hue`):
    its `base`, `min`, `max`, the **Placement Matrix** row `M[p,·]`, and placement
    dither `ε_place`;
  - Generation Rate bounds `T_min`, `T_max`, and rate jitter;
  - Drawing Boundary constants `A_quiet`, `T_quiet`, `MAX_STROKES_PER_DRAWING`;
  - the Activity Level window/smoothing.
- The Preset is validated against `DrawingPreset` **invariants** (ranges
  well-formed `min ≤ base ≤ max`, palette non-empty, positive dimensions, positive
  timing bounds, `0 ≤ A_quiet < 1`, `T_quiet/T_min/T_max > 0`,
  `MAX_STROKES_PER_DRAWING ≥ 1`).

## Consequences

- The engine (`:core:selection`, `:core:composition`) is fixed; the **look and
  feel are tuned purely by editing the Default Preset's named constants** (F-006),
  spec-refined on device at M2/M8.
- Preset selection, user editing, and multiple presets are deferred; the contract
  is open for extension (Open/Closed) without v1 carrying the UI.
- Invariant tests guard against malformed config and reach the 100% gate.

## Supersedes / Superseded by

None. Concrete values: F-006. Selection: ADR 002. Timing/boundary: ADR 004.
