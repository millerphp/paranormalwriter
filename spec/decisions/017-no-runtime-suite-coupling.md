# 017 — Suite Coupling: Shared Architecture, No Runtime Data Exchange (v1)

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

`CLAUDE.md` states the output is "saved after each set of reads which are
**modulated as per the other applications in the suite**." Taken literally this
could mean live runtime data exchange between the five apps (one app reading
another's current output/activity). However, **none of the four existing suite
apps implement any inter-app communication** — no shared content provider,
broadcast, or shared-state file. The Investigator confirmed the intended reading.

## Decision

- v1 of Paranormal Writer is **standalone**. "Modulated as per the other
  applications in the suite" means it **follows the same Signal→output modulation
  architecture** as its siblings — the shared clean-architecture pipeline (Signal
  Inputs → Signal Snapshot Provider → a pure selection/mapping core → a pure
  output engine → persistence + foreground service), the shared terminology
  (Signal), and the shared tuning discipline (a single Default Preset of named
  constants).
- There is **no runtime data exchange** between suite apps: no cross-app content
  provider, broadcast, shared `SharedPreferences`, or shared-state file. Writer
  runs fully on its own environmental Signals.
- The suite stays coherent through **consistency**, not coupling: same
  architecture, same contracts, same look-and-feel language (the ParaKit visual
  identity), and the existing per-app export/share via `FileProvider`.

## Consequences

- Writer has no dependency on the presence, state, or output of any sibling app;
  it installs and runs independently.
- Cross-app runtime coupling (e.g. a shared "investigation profile" or live
  cross-modulation) is **deliberately deferred**; if introduced later it requires
  a new ADR superseding this one and a shared-state contract in `/spec/interfaces`.
- Reviewers reject any v1 code that reads or writes another suite app's data.

## Supersedes / Superseded by

None. May be superseded if real suite coupling is specced in future.
