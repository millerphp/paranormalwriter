# 001 — Spec-Driven Development

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

Paranormal Writer is the fifth app in the _Paranormal_ investigation suite. The
suite is built spec-first: the specification — not the code — is the source of
truth (see [`CLAUDE.md`](../../CLAUDE.md)). Code is a build artifact of the spec.
This ADR records that this app adopts the same discipline as its siblings.

## Decision

- All behavior is governed by documents under `/spec`: the domain model
  (`/spec/domain`), feature specs (`/spec/features`), interface contracts
  (`/spec/interfaces`), and this ADR log (`/spec/decisions`), with canonical
  terminology in `/spec/GLOSSARY.md`.
- **A bug is a gap between spec and implementation.** Fixes either correct the
  code to match the spec, or — if the spec is ambiguous — refine the spec first,
  then the code. Never patch code to pass a test the spec does not support.
- **Interfaces and contracts are written before implementations.** Implementations
  depend inward on the abstractions in `/spec/interfaces` (DIP).
- ADRs are **append-only**: an accepted ADR is never edited; a new ADR supersedes
  it.

## Consequences

- Every source PR references the governing spec/ADR and updates specs when
  behavior changes.
- Pure, contract-first modules make ~100% test coverage realistic (see ADR 005,
  ADR 002/004).
- New terms must enter `/spec/GLOSSARY.md` before they appear in code.

## Supersedes / Superseded by

None. Mirrors the sibling apps' ADR 001.
