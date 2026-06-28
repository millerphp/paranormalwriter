# 007 — Session Execution in a Foreground Service (Start/Stop Only)

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

An investigation runs hands-free: the Investigator starts a Session and lets the
room "write" with the screen off or the app backgrounded, often for long periods.
Android will kill background work and throttle sensors/mic unless the work runs in
a **foreground service** with an ongoing notification. This mirrors the sibling
apps (ADR 007 across the suite).

## Decision

- A live Session runs inside an Android **foreground service** with a persistent
  notification, so Signal capture, Stroke Selection, Drawing accumulation, and
  Capture saving continue with the screen off / app backgrounded.
- v1 is **start/stop only** — **no pause/resume**.
- The service is **non-sticky**: if the OS kills it, the Session is **not**
  auto-resumed (crash/kill recovery behaviour is specced in F-001). Already-saved
  Captures and logged Strokes persist regardless.
- The foreground-service plumbing (service, controller, notification, lifecycle)
  is **ported near-verbatim from `../ParanormalVoice`'s `:feature:session`**; only
  the orchestrated leg changes (Stroke Selector → Compositor/Canvas Renderer →
  Capture Writer instead of Word Selector → TTS).

## Consequences

- The app declares the foreground-service type and the runtime permissions it
  needs (microphone; notifications on API 33+); permission UX is hardened at M8.
- The `SessionCoordinator` is pure-ish orchestration testable under virtual time;
  the `SessionService` is the thin Android shell tested with instrumented tests.
- Battery/throughput behaviour for long Sessions is validated at M8.

## Supersedes / Superseded by

None. Recovery detail: F-001. Orchestration reuse: PLAN.md M5.
