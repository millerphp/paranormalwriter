# 013 — Manual Composition-Root Dependency Injection (No Hilt)

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

The architecture is contract-first (DIP): every module depends inward on
abstractions in `:core:domain`. Something must wire concrete implementations to
those abstractions. The suite apps deliberately avoid a DI framework — the wiring
is small, explicit, and easy to test — and Writer should match so its
`AppContainer` ports from `../ParanormalVoice`.

## Decision

- Dependencies are injected via **constructor injection** and assembled in a
  single **manual composition root** — an `AppContainer` instantiated once by the
  `Application` (`ParanormalWriterApp`). **No Hilt/Dagger.**
- `AppContainer` is the **only** place concrete classes are named: it builds the
  `StrokeBank`, `SignalSnapshotProvider` (sensors + ambient audio), `EntropySource`,
  `DrawingPreset`, `StrokeSelector`, `CanvasRenderer`, `CaptureWriter`, the Room
  stores, and the `SessionCoordinator`. Everything else depends only on the
  `:core:domain` abstractions.
- A session-scoped `CoroutineScope` is injected for capture/selection lifetimes.

## Consequences

- The dependency graph is explicit and reviewable in one file; tests substitute
  fakes by constructing objects directly (no framework, no annotation processing
  for DI).
- `AppContainer` ports almost verbatim from `../ParanormalVoice`, rewired to the
  Writer pipeline (PLAN.md M0/M5).

## Supersedes / Superseded by

None. Mirrors the sibling apps.
