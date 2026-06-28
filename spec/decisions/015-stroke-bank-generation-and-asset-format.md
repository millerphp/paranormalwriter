# 015 — Stroke Bank Generation & Packed Asset Format

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

ADR 010 establishes the **Stroke Bank** as a large, bundled, O(1)-indexed set of
abstract Stroke Primitives, built at build time. This ADR decides *how* it is
generated and *how* it is packed — the analog of _Paranormal Voice_'s WordNet
extraction tool (`:tools:wordbank-gen`) and packed word asset (ADR 015 there).

## Decision

- **Generator tool.** A pure-Kotlin CLI module `:tools:strokebank-gen` enumerates
  Stroke Primitives by sampling parametric **stroke families** across their shape
  parameters and emits the packed asset. Families and sampling are named
  constants; the resulting **primitive count** is pinned in F-006. The tool is
  deterministic (same inputs → byte-identical asset) and runs at build time, never
  on device.
- **Primitive encoding.** Each primitive is a normalized path in `[0,1]²`: a fixed
  small header (family id, point count) plus an ordered list of `(x, y)` points
  quantized to a compact fixed-point representation (e.g. `UInt16` per coordinate).
  Paths are resampled to a bounded maximum point count so per-primitive size and
  render cost are predictable.
- **Packed format.** A single binary asset bundled in `:data:strokebank`'s
  `assets/`: a header (version, primitive count, max points) followed by the
  primitive records, enabling **O(1) random access by index** without parsing the
  whole file. `AssetStrokeBank.load(assets)` memory-maps/loads it into an
  `InMemoryStrokeBank` exposing `size` and `primitiveAt(index)`.
- **Versioning.** The asset carries a format version; a mismatch fails loudly at
  load (explicit error, no silent fallback).

## Consequences

- The Bank is reproducible, license-free (procedurally generated geometry, no
  third-party artwork/fonts), and cheap to load and index — mirroring Voice's word
  asset.
- The generator is pure and unit-tested (determinism, bounds, family coverage) at
  the 100% gate; the on-device loader has a focused instrumented test (asset opens,
  count matches, random index decodes to a valid path).
- Primitive count and families are tuning data (F-006); changing them re-runs the
  generator and bumps the asset version.

## Supersedes / Superseded by

None. Bank concept/contract: ADR 010. Rendering of primitives: ADR 005.
