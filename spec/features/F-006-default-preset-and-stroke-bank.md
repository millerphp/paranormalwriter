# Feature: F-006 Default Drawing Preset & Stroke Bank

> Status: **DRAFT** · Owner: _TBD_ · Last updated: 2026-05-31
>
> Governed by [ADR 006](../decisions/006-single-default-drawing-preset.md),
> [ADR 010](../decisions/010-stroke-bank-as-reference-data.md), and
> [ADR 015](../decisions/015-stroke-bank-generation-and-asset-format.md).

## Summary

The reference data that fixes the app's look and behaviour: the single read-only
**Default Drawing Preset** (all tuning constants) and the bundled, indexed
**Stroke Bank** of abstract Stroke Primitives. The engine is fixed; **the feel is
data**. Concrete values are pinned here (and refined on device at M2/M8).

## Domain Terms Used

Drawing Preset, Stroke Bank, Stroke Primitive, Ink Palette, Selection Matrix,
Placement Matrix, Canvas Width, Canvas Height, Generation Rate, Activity Lull,
Activity Level.

## Behavior

### Default Drawing Preset (named constants — no magic numbers)

1. **Canvas:** `CANVAS_WIDTH`, `CANVAS_HEIGHT` (pinned at M2; sized for real-time
   render on `minSdk 26` as strokes accumulate).
2. **Ink Palette:** the ordered ink colours (a small palette consistent with the
   ParaKit visual identity — see "Visual identity" below).
3. **Selection Matrix `W`:** per-Signal weight on the Stroke Bank index pull, plus
   index dither `ε_idx` (ADR 002).
4. **Placement:** for each of `x, y, scale, rotation, width, opacity, hue`: `base`,
   `min`, `max`, the Placement Matrix row `M[p,·]`, and placement dither `ε_place`.
5. **Timing:** Generation Rate bounds `T_min`, `T_max`, and rate jitter (ADR 004).
6. **Drawing Boundary:** `A_quiet`, `T_quiet`, `MAX_STROKES_PER_DRAWING` (ADR 004).
7. **Activity:** the Activity Level sliding window / smoothing.
8. The Preset satisfies `DrawingPreset` **invariants** (well-formed ranges,
   non-empty palette, positive dimensions/timing, `0 ≤ A_quiet < 1`,
   `MAX_STROKES_PER_DRAWING ≥ 1`).

### Stroke Bank (bundled asset)

9. The Bank is a build-time-enumerated set of abstract Stroke Primitives (ADR
   010/015). **Pinned at M1:** six **stroke families** — `0` SEGMENT, `1` ARC,
   `2` S-CURVE, `3` LOOP, `4` ZIGZAG, `5` SPIRAL — sampled across their shape
   parameters (see `:tools:strokebank-gen` `StrokeFamilies`); `MAX_POINTS = 16`;
   resulting `STROKE_BANK_SIZE = 639` (43,468-byte packed asset). Sampling density
   may be increased in a later pass to enrich selection without changing the format.
10. Primitives are normalized paths in `[0,1]²`; the asset supports O(1)
    `primitiveAt(index)` lookup; load fails loudly on a format-version mismatch.

### Visual identity

11. Match the suite's **ParaKit** look (shared with `../ParanormalApp`): a dark
    near-black background (`#08111c`/`#051019`), neon-cyan primary accent
    (`#7cf7c7`) with a blue secondary (`#8eb8ff`), large rounded surfaces, and
    uppercase tracked labels. The Ink Palette and live Canvas styling sit on this
    dark ground. (Theme constants live in `:app` UI theme; the Ink Palette lives in
    the Preset.)

## Interfaces Touched

`DrawingPreset` (provides all constants above), `StrokeBank` (the asset + lookup).
Both are pure/data behind their contracts and reach the 100% gate via invariant
and decode tests.

## Error States

- Malformed Preset (broken invariant) → rejected explicitly at load (ADR 006).
- Stroke Bank asset missing / wrong version / undecodable index → fail loudly
  (ADR 015); no silent fallback.

## Testable Properties

1. **Preset invariants** — a valid Default Preset passes; deliberately broken
   variants are rejected.
2. **Bank decode** — `size == STROKE_BANK_SIZE`; every index decodes to a valid
   bounded path within `[0,1]²` and within max points.
3. **Generator determinism** — the generator emits a byte-identical asset for the
   same inputs (ADR 015).
4. **Family coverage** — each configured family is represented in the Bank.

## Out of Scope

- The selection/placement/timing **algorithm** (F-002), composition/render (F-003),
  multiple presets / editing (deferred, ADR 006).

## Open Questions

- [ ] **Concrete values:** all constants above are placeholders until pinned at M2
      and tuned on device at M8 for evocative, pareidolia-friendly Drawings
      (text/figure suggestion without literal letterforms).
- [x] **Bank size vs footprint** — _pinned at M1:_ `STROKE_BANK_SIZE = 639`,
      `MAX_POINTS = 16`, 43 KB asset. May be enriched later by denser sampling.
