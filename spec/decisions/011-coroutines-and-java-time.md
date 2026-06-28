# 011 — Concurrency with Coroutines/Flow; Time with `java.time`

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

The app continuously samples environmental Signals, generates Strokes on a timer
driven by the Activity Level, and persists results — all concurrent, streaming
work. It needs a consistent async model and a precise, testable time
representation for the Session time base.

## Decision

- **Concurrency:** Kotlin **coroutines** and **`Flow`** throughout. Signal Inputs
  expose `Flow`s; the Stroke Selector emits a `Flow<SelectedStroke>`; the
  `SessionCoordinator` orchestrates with structured concurrency on injected
  `CoroutineScope`s. Tests use `kotlinx-coroutines-test` (virtual time) and
  Turbine for `Flow` assertions.
- **Time:** `java.time` (`Instant`, `Duration`) for the Session time base and all
  offsets. `minSdk 26` provides `java.time` natively, so **no desugaring** is
  required (ADR 012).

## Consequences

- Timing logic (Generation Rate, intervals) is unit-testable under virtual time at
  the 100% gate.
- All durations/offsets are `Duration`; persistence converts to/from `Long`
  nanos/millis at the Room boundary only (ADR 014).

## Supersedes / Superseded by

None. Mirrors the sibling apps.
