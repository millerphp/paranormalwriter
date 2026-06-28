# 018 — Pen / Writing-Path Layout (Strokes Link into Flowing Writing)

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com
- **Refines:** [ADR 002](002-environmental-stroke-selection.md) (the *placement* half)

## Context

ADR 002's first cut mapped each Selected Stroke to an **absolute** `(X, Y)` on the
Canvas from the Signals. In practice this (a) **clustered** strokes — constant or
strongly-weighted Signals saturate X/Y to one corner — and (b) produced
disconnected *stamps*, not **writing**. The brief is automatic *writing*: marks
that **link** into a continuous, flowing trace that fills the page like script
(GLOSSARY: Drawing is a picture the Investigator reads text/figures into).

## Decision

Placement is no longer an absolute position. The Canvas Renderer lays out a Drawing
as a **writing path** walked by a **Pen**:

- The Pen starts at the top-left **margin** on the first **baseline**.
- For each Selected Stroke, in order: the stroke's resolved local shape (its Stroke
  Primitive, scaled by **SIZE**, slanted by **LEAN**) is positioned so its **first
  point sits at the Pen position** — i.e. it **links to the previous stroke**.
- The Pen then advances to the stroke's **end point** plus a small **ADVANCE**
  kerning gap; the vertical returns toward the current baseline with a bounded
  **DRIFT** wobble (so the line stays legible rather than wandering off).
- When the Pen passes the right margin it **wraps**: next baseline down, back to the
  left margin; past the bottom it wraps to the top. The page fills like lines of
  handwriting.

**Placement attributes (replacing absolute X/Y):** `ADVANCE` (kerning), `DRIFT`
(baseline wobble), `SIZE` (scale), `LEAN` (slant), `WIDTH`, `OPACITY`, `HUE`. Each
is still mapped from the Signal Snapshot by the Preset's Placement Matrix + dither
(ADR 002 mechanism, unchanged) — they now modulate the *shape and flow of the pen*,
never an absolute coordinate, so the writing can never get stuck in one place.

Writing-path geometry (margins, line height, max lean, kerning gap, drift) are
named constants of the layout (no magic numbers); per-attribute ranges live in the
Default Preset (F-006).

## Consequences

- Strokes **connect** into a continuous, leaning, baseline-following trace that
  reads as writing; the Drawing fills the whole Canvas via line wrapping.
- The *which-stroke* index pull (ADR 002) and the timing / Drawing-boundary (ADR
  004) are unchanged. Only the placement *meaning* and the renderer's layout change.
- Determinism holds: the Pen walk is a pure function of the ordered strokes + Preset.
- Testable: link continuity (stroke N starts at stroke N−1's end + gap), baseline
  wrapping, page coverage (strokes span the Canvas, not one corner), determinism.

## Supersedes / Superseded by

Refines ADR 002 (placement). Selection index pull, timing, and boundary unchanged.
