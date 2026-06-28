# 004 — Activity-Driven Selection Timing and Drawing Boundary

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

Two timing decisions follow from the brief that a Session yields **X pictures**:
*how often* a Stroke is selected, and *when one picture (Drawing) ends and the next
begins*. The Investigator decided the Drawing boundary is **activity-driven**: a
lull in the room finishes the current picture. Both must be derived from the
**Activity Level** (the smoothed measure of recent change), be pure/testable, and
be bounded so neither the Stroke Log nor the picture count grows pathologically.

## Decision

### Generation Rate (how often a Stroke is selected)

`generationInterval = clamp(T_max − a·(T_max − T_min), T_min, T_max) + jitter`,
where `a` is the Activity Level and `jitter` is a bounded Entropy Source term.
High activity → strokes selected quickly (the room "writes" fast); calm → slow
drift. `T_min` is the floor that bounds Stroke Log growth (ADR 002/004 mirror the
sibling apps). Pure: `Timing.generationInterval(a)` in `:core:selection`.

### Drawing Boundary (when a picture completes — activity-driven)

A **Drawing** accumulates Selected Strokes while the room is active. The current
Drawing is **completed** when an **Activity Lull** is detected: the Activity Level
stays **below** a named threshold `A_quiet` continuously for a named dwell time
`T_quiet`. On completion:

1. If the Drawing has **≥ 1 Stroke**, it is finalized — rendered and saved as a
   **Capture** (ADR 008) — and its Stroke Log segment is closed.
2. A new **blank** Drawing begins; it stays empty until activity returns and the
   next Stroke is selected (the first post-lull Stroke opens the next Drawing).
3. An **empty** Drawing (zero Strokes) is never saved and produces no Capture.

A named safety cap `MAX_STROKES_PER_DRAWING` force-completes a Drawing if the room
never falls quiet, bounding any single picture and guaranteeing progress. The
lull detector is a **pure state machine** over the Activity Level stream
(`DrawingBoundary` in `:core:selection`), testable under virtual time.

On Session stop, any non-empty in-progress Drawing is finalized as a final
Capture.

## Consequences

- "X pictures per Session" = the number of Activity Lulls (plus a final partial
  Drawing on stop, if non-empty) — an organic, room-driven cadence.
- Testable properties (F-002): **timing monotonicity** (higher `a` →
  shorter-or-equal interval, within bounds); **lull detection** (a sustained
  sub-`A_quiet` stretch of exactly `T_quiet` triggers exactly one completion);
  **cap enforcement** (a never-quiet room completes at `MAX_STROKES_PER_DRAWING`);
  **no empty Captures**.
- Concrete constants (`T_min`, `T_max`, `A_quiet`, `T_quiet`,
  `MAX_STROKES_PER_DRAWING`, Activity window) are pinned in F-002/F-006 — never
  magic numbers.

## Supersedes / Superseded by

None. Selection of the stroke itself: ADR 002. Persistence of Drawings: ADR 003.
