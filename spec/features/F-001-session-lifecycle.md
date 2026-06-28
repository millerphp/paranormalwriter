# Feature: F-001 Session Lifecycle

> Status: **DRAFT** · Owner: _TBD_ · Last updated: 2026-05-31
>
> Governed by [ADR 007](../decisions/007-background-foreground-service.md).

## Summary

Starting and stopping an investigation **Session**, run hands-free in a foreground
service so the room can "write" with the screen off. v1 is start/stop only — no
pause/resume. The Session owns the time base that aligns the Stroke Log, the
Capture Log, and Marks.

## Domain Terms Used

Session, Investigator, Drawing, Stroke Log, Capture Log, Capture, Mark, Activity
Lull, Generation Frame.

## Behavior

1. The Investigator starts a Session. A `Session` is created with `startedAt`
   (time-base origin) and begins running inside a **foreground service** with a
   persistent notification (ADR 007).
2. While active, the pipeline runs: Signal Inputs → Snapshot Provider → Stroke
   Selector → Drawing accumulation → (on Activity Lull) Capture (F-002/F-003/F-004).
3. The Session continues with the screen off or the app backgrounded.
4. The Investigator stops the Session. Selection stops; any **non-empty**
   in-progress Drawing is finalized as a final Capture (ADR 004); `endedAt` is
   recorded; the Stroke Log and Capture Log are finalized. The service stops.
5. `drawingCount` reflects the number of saved Drawings (Captures).
6. A stopped Session is immutable except for Marks added during Review (F-005).
7. The Session is then available for Review (F-005).
8. **Crash/OS-kill recovery (resolved):** the service is non-sticky — a killed
   Session is **not** auto-resumed (ADR 007). On the next app launch, any Session
   left un-ended is **finalized at its last activity**: `endedAt` is set to the
   offset of its last logged Stroke (or `startedAt` if none), and `drawingCount`
   reflects the Captures already saved. Already-saved Captures and logged Strokes
   always persist. A non-empty in-progress Drawing that was not yet saved as a
   Capture before the kill is **not reconstructed** (its Strokes remain in the
   Stroke Log and are visible in Review's replay, but no Capture image exists for
   it). The recovered Session appears as a normal completed Session in the list.

## Interfaces Touched

`SessionStore` (create/finalize/list), `SessionCoordinator` (orchestration),
`SessionService` (foreground service shell). Coordinator logic is pure-ish and
testable under virtual time.

## Error States

- Foreground-service start denied / notifications blocked (API 33+): surface the
  requirement explicitly; the Session cannot run silently in the background
  without it (hardened in M8).
- Required permission (microphone) missing at start: the Session may still start
  in a **degraded** mode (sensors only / Entropy fallback), with the degraded
  state surfaced explicitly (F-002); never a silent pretence.

## Testable Properties

1. Create → active → stop transitions set `startedAt`/`endedAt` correctly.
2. Stop finalizes a non-empty in-progress Drawing exactly once; an empty one
   produces no Capture.
3. Offsets on the time base are monotonic and measured from `startedAt`.
4. A stopped Session lists with its correct `drawingCount`.

## Out of Scope

- Pause/resume (deferred). Stroke selection/placement (F-002), composition/render
  (F-003), persistence shape (F-004), Review (F-005).

## Open Questions

- [x] **Crash/OS-kill recovery** — _resolved:_ finalize a killed Session at its
      last activity on next launch (behavior #8); no auto-resume, no discard. To be
      implemented at M6.
