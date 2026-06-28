# Domain Model

> Status: **DRAFT** · Last updated: 2026-05-31
>
> The core domain model for Paranormal Writer. All terms used here are defined in
> [`/spec/GLOSSARY.md`](../GLOSSARY.md) and must be used verbatim. This document
> describes *what* the domain is, not *how* it is implemented.

---

## Purpose

Paranormal Writer is an automatic-writing ITC (Instrumental Trans-Communication)
application for **Investigators**. It has **no touch input and no stored source
artwork**. During a **Session**, the device's environmental **Signals** (sensors
+ ambient audio) continuously **select** an abstract **Stroke** from a bundled
**Stroke Bank** — exactly the way the sibling _Paranormal Voice_ selects a Word
from its word bank — and **place** it on a **Canvas**. The selected Strokes
accumulate into a **Drawing** (a picture); when the room falls quiet (an **Activity
Lull**), the Drawing is finished, **saved as a Capture** (a rendered image tagged
with its timestamp and the **readings**), and the next Drawing begins. A Session
therefore produces **many Drawings** — the Investigator may perceive text or
figures emerging in them (automatic-drawing pareidolia). Strokes are **abstract
marks**, never letterforms (ADR 005/010).

---

## Entities and Relationships

```
Investigator
   │ runs
   ▼
Session ─────────────┬───────────────────┬────────────────────┐
   │ owns 1          │ owns 1            │ contains 0..*       │ contains 0..*
   ▼                 ▼                   ▼                     ▼
Stroke Log        Capture Log         Capture               Mark (at a timestamp)
   │ ordered list     │ ordered list of    (a saved Drawing:
   │ of every         ▼                     image + time span
   │ Selected      Capture (0..*)           + readings)
   │ Stroke        (one per completed Drawing)
   ▼
Selected Stroke (0..*) ──chosen from──►  Stroke Bank  (index → Stroke Primitive)
                       ──carries────────►  Placement (x, y, scale, rotation, ink)
                       ──carries────────►  Signal Snapshot + Activity Level (readings)
                       ──belongs to─────►  a Drawing  (delimited by Activity Lulls)

[Stroke Log, Capture Log, and Marks all share the Session's time base.]

Drawing Preset ──configures──► the output  [v1: single Default Preset, read-only]
              ──defines─────► Canvas dimensions, Ink Palette, Selection Matrix,
                              placement bases/ranges + Placement Matrix,
                              Generation Rate bounds, Drawing Boundary constants

Stroke Bank ──holds──► Stroke Primitives (abstract paths, O(1) index lookup)
Entropy Source ──supplies──► dither / jitter / per-Stroke seed / fallback

Signal Input (1..*) ──► Signal (normalized [0,1))
   ├── Sensor Input
   └── Ambient Audio Input
        └──► Signal Snapshot (vector of Signals) + Activity Level

Stroke Selector ──reads──► Signal Snapshot Provider (Snapshot + Activity Level)
                ──reads──► Drawing Preset + Stroke Bank
                ──uses───► Entropy Source (bounded dither, seed, fallback)
                ──produces──► Selected Stroke  (one Generation Frame)

Compositor      ──expands──► Selected Stroke (primitive + placement) → canvas geometry
Canvas Renderer ──rasterizes──► the Drawing's Selected Strokes → a Frame Buffer
Capture Writer  ──encodes────► Frame Buffer → image file, records readings → a Capture
```

### Relationship notes

- A **Session** owns exactly one **Stroke Log** (the vector source of truth — every
  Selected Stroke it produced, grouped by Drawing) and exactly one **Capture Log**
  (the saved rendered Drawings). Both share the Session time base.
- A **Selected Stroke** is the generative unit: a **Stroke Primitive** chosen from
  the **Stroke Bank** by a signal-driven index pull, plus its **placement** and
  ink, plus the timestamp and **readings** that produced it. Each is appended to
  the **current Drawing** and recorded in the Stroke Log.
- A **Drawing** is one picture — the ordered Selected Strokes accumulated between
  two **Activity Lulls**. When a lull completes a (non-empty) Drawing, the **Canvas
  Renderer** rasterizes it and the **Capture Writer** saves it as a **Capture**.
- A **Capture** is the raster unit of persistence: a saved PNG of a completed
  Drawing **plus** its time span and readings. There are **X Captures per
  Session** — one per completed Drawing (ADR 003/008).
- There is **no fixed channel count.** The structural unit is the **Selected
  Stroke** on the **Canvas**; the *which-stroke* choice is an index into the
  **Stroke Bank** (ADR 016). The output is configured by the active **Drawing
  Preset** (v1: the single read-only **Default Preset**).
- A **Mark** annotates a **moment (timestamp)** within a Session on the shared
  time base — it aligns with the nearest Stroke and Drawing but is not a Stroke or
  Capture row itself.
- The **Stroke Selector** depends on the **Signal Snapshot Provider**, **Stroke
  Bank**, **Drawing Preset**, and **Entropy Source** abstractions — never on a
  concrete Signal Input or graphics class.
- The **Compositor** and **Canvas Renderer** depend only on Selected Strokes /
  Stroke Primitives. They are unaware of how strokes were selected or how Signals
  were captured.

---

## Lifecycle: a Session

1. Investigator starts a Session. It runs inside a foreground service so it
   continues with the screen off or the app backgrounded (ADR 007). v1 is
   start/stop only — no pause/resume.
2. The active **Drawing Preset** (Default Preset, v1) and the **Stroke Bank** are
   loaded; Canvas dimensions, Ink Palette, Selection/Placement Matrices, timing,
   and Drawing Boundary constants are fixed for the Session. The first Drawing
   starts blank.
3. Signal Inputs (Sensor + Ambient Audio) begin feeding the Signal Snapshot
   Provider. At each **Generation Frame** (paced by the **Activity Level** →
   **Generation Rate**, ADR 004), the **Stroke Selector** performs **Stroke
   Selection** (ADR 002): the Signal Snapshot drives an **index pull** into the
   Stroke Bank (raw-pull, Voice-style) and a continuous **placement** mapping
   (Image-style), each with bounded Entropy dither.
4. The **Selected Stroke** is appended to the current **Drawing** (and the **Stroke
   Log** with its timestamp and readings). The **Canvas Renderer** rasterizes the
   accumulated Drawing for the live view.
5. When an **Activity Lull** is detected (Activity Level below `A_quiet` for
   `T_quiet`), the current non-empty **Drawing** is finalized: the **Capture
   Writer** saves it as a **Capture** (PNG + time span + readings, ADR 008). A new
   blank Drawing begins; the next surge of activity starts filling it.
6. The Investigator may create Marks at any moment during the Session.
7. Investigator stops the Session; selection stops, any non-empty in-progress
   Drawing is finalized as a final Capture, and the Stroke Log and Capture Log are
   finalized.
8. The Session becomes available for Review.

---

## Boundaries & Dependency Direction (DIP)

Abstractions the domain owns; concrete implementations depend inward on these:

- `SignalInput` — produces normalized environmental Signals.
- `SignalSnapshotProvider` — current Signal Snapshot + Activity Level.
- `EntropySource` — bounded dither/jitter, per-Stroke seed, uniform fallback.
- `StrokeBank` — O(1) indexed access to Stroke Primitives.
- `DrawingPreset` — Canvas dimensions, Ink Palette, Selection/Placement Matrices,
  ranges, Generation Rate bounds, Drawing Boundary constants.
- `StrokeSelector` — Signal Snapshot + Bank + Preset + dither → Selected Stroke.
- `CanvasRenderer` — a Drawing's Selected Strokes → a Frame Buffer (pure).
- `CaptureWriter` — rasterizes a completed Drawing to an image file + records
  readings → a Capture.
- `StrokeLogStore` / `CaptureStore` / `SessionStore` — persist Sessions, Stroke
  Logs, Capture Logs, Marks.

Contracts for these live in [`/spec/interfaces/`](../interfaces/) and must be
defined before their implementations.

---

## Resolved Decisions

- **Selection model:** environmental Signals **select** a Stroke Primitive from a
  bundled, indexed **Stroke Bank** (raw-pull index, Voice-style) and **place** it
  via continuous mapping (Image-style); both with bounded Entropy dither (ADR 002).
- **Stroke character:** **abstract marks** only (lines, arcs, loops, curves);
  **no glyph or alphabet bank, no letterforms** — automatic/spirit drawing
  (ADR 005/010).
- **Output unit:** a **Drawing** — selected Strokes accumulated on a Canvas;
  completed by an **Activity Lull**; many Drawings per Session (ADR 004).
- **Stroke Bank:** a large set of abstract Stroke Primitives enumerated at build
  time and bundled as a read-only, O(1)-indexed asset (ADR 010/015).
- **Presets:** a single built-in, read-only **Default Preset** in v1; no selection
  or editing (ADR 006).
- **Persisted artifact:** a **Stroke Log** (vector source of truth) plus a
  **Capture Log** of completed Drawings (rendered PNGs + readings), plus Marks
  (ADR 003).
- **Canvas output & capture:** the Canvas is rasterized to a Frame Buffer shown
  via Compose; each completed Drawing is encoded to PNG by the Capture Writer; the
  microphone is a Signal source only and is never stored (ADR 008).
- **Suite coupling:** Writer is **standalone**. "Modulated as per the other
  applications in the suite" means it follows the **same Signal→output
  architecture** as its siblings — there is **no runtime data exchange** between
  suite apps in v1 (ADR 017).
- **Background:** Session runs in a foreground service (ADR 007); start/stop only.
- **Terminology:** environmental values are **Signals**; the output unit is the
  **Selected Stroke** on the **Canvas**, accumulated into a **Drawing**; no fixed
  channel count (ADR 016).

## Open Questions

- [x] **App-kill/crash recovery** — _resolved:_ a killed Session is finalized at
      its last activity on next launch; already-saved Captures and logged Strokes
      persist; an unsaved in-progress Drawing is not reconstructed (its Strokes
      remain replayable). No auto-resume, no discard. (F-001)
- [ ] **Selection & placement tuning:** the Selection Matrix (index pull
      weighting), per-attribute Placement Matrix and ranges, dither magnitudes,
      Generation Rate bounds, and Activity window. Algorithm fixed (ADR 002/004);
      concrete constants live in the Default Preset and `SelectionConfig`. (F-002)
- [ ] **Drawing Boundary tuning:** the lull threshold `A_quiet`, dwell `T_quiet`,
      and the safety cap on Strokes per Drawing that bounds a runaway picture.
      (F-002/F-006)
- [ ] **Stroke Bank shape:** the primitive families enumerated, the primitive
      count, and the packed asset format. (F-006, ADR 010/015)
- [ ] **Default Preset look:** the concrete Canvas dimensions, Ink Palette,
      Matrices, and stroke styling that make Drawings visually evocative. (F-006)
