# 016 — Terminology: Output Is a "Drawing" of "Strokes"; Environmental Values Are "Signals"

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

Across the _Paranormal_ suite the word "Channel" was overloaded: _Paranormal
Voice_ used **Channel** for a normalized `[0,1)` environmental value; _Paranormal
Vox_ reused **Channel** for its 16 sound generators and renamed the environmental
value to **Signal**; _Paranormal Image_ kept **Signal** and named its output unit
the **Pixel-gram**. Paranormal Writer must pick consistent, unambiguous
terminology for its own medium (accumulated abstract marks).

## Decision

- **Signal** = a single normalized `[0,1)` environmental value contributed by a
  Signal Input (accelerometer, magnetometer, light, ambient audio). The vector at
  an instant is the **Signal Snapshot**; identifiers are `SignalId`. Matches the
  suite (Vox/Image) for cross-app consistency and easy contract porting.
- **Stroke Primitive** = one abstract path in the **Stroke Bank**.
- **Selected Stroke** (a **Stroke**) = a Stroke Primitive chosen by the Signal
  index pull plus its placement and ink — the output unit (analog of the sibling
  apps' Word / Pixel-gram). Identifier for the chosen primitive is a **bank
  index**.
- **Drawing** = one picture: the accumulated Selected Strokes between two Activity
  Lulls.
- **Capture** = a persisted Drawing (image file + readings + time span).
- There is **no fixed "channel count"** in Paranormal Writer; the brief never
  defines a bank of generators. The structural unit is the **Selected Stroke** on
  the **Canvas**.

Code, comments, identifiers, and specs use these terms verbatim (GLOSSARY).
Concretely: `SignalId` (not `ChannelId`), `SignalSnapshot.signals`
(`Map<SignalId, Double>`), `StrokeBank`, `StrokePrimitive`, `SelectedStroke`,
`Drawing`, `CanvasRenderer`, `Capture`.

## Consequences

- "Signal" means the same as in _Paranormal Vox_ / _Paranormal Image_, easing the
  port of `SignalInput` / `SignalSnapshotProvider` / `EntropySource`.
- Reviewers flag any "channel" terminology applied to Writer's output, and any
  use of "word"/"pixel-gram" carried over from sibling reuse.

## Supersedes / Superseded by

None. Builds on the suite-wide Channel→Signal rename established in _Paranormal
Vox_ / _Paranormal Image_.
