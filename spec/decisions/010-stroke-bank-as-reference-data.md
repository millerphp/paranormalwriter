# 010 — Stroke Bank as Bundled, Indexed Reference Data

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

The brief says Signals **select** a stroke "similar to how the inputs select a
word in the voice app." _Paranormal Voice_ selects from a **Word Bank** (WordNet)
— a large, bundled, read-only, O(1)-indexed asset. Paranormal Writer needs the
direct analog: a large set of **abstract Stroke Primitives** that the index pull
(ADR 002) draws from. The Investigator chose a **large generated set** over a small
hand-authored one.

## Decision

- The **Stroke Bank** is a large set of **abstract Stroke Primitives**, each a
  normalized path (an ordered list of points / Bézier control points) within a
  unit box `[0,1]²`, carrying no ink or placement (those come from the Selected
  Stroke, ADR 002).
- Primitives are **enumerated at build time** by sampling parametric **stroke
  families** (e.g. straight segments, arcs of varying curvature, S-curves, loops,
  zigzags, spirals) across their shape parameters — directly analogous to Voice's
  WordNet extraction. The concrete families, sampling, and resulting **primitive
  count** are tuning data pinned in F-006 (analogous to Voice's word count).
- The Bank ships as a **bundled, read-only asset** loaded at startup into an
  in-memory structure giving **O(1) lookup by index** — mirroring Voice's
  `AssetWordBank` / `InMemoryWordBank`. Contract: `StrokeBank.size` and
  `StrokeBank.primitiveAt(index)`.
- A build-time generator tool (`:tools:strokebank-gen`, ADR 015) produces the
  packed asset; the app never generates the Bank at runtime.

## Consequences

- The *which-stroke* selection space is large and faithful to the Voice analogy.
- The Bank is pure data behind a narrow interface (`StrokeBank`); the selection
  core (`:core:selection`) depends only on `StrokeBank.size` for the index pull
  and resolves the primitive at render time — keeping selection independent of the
  asset (DIP).
- No third-party artwork or fonts are bundled — primitives are procedurally
  enumerated abstract paths, so there is no imagery/font licensing burden.
- Asset format, primitive encoding, and the generator are decided in ADR 015.

## Supersedes / Superseded by

None. Asset format & generator: ADR 015. Selection: ADR 002. Rendering: ADR 005.
