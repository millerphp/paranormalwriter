# GLOSSARY — Canonical Terminology

> Status: **DRAFT** · Last updated: 2026-05-31
>
> This is the single source of truth for domain terminology. Use these terms
> **verbatim** in code, comments, identifiers, specs, and conversation. If a
> term used in code is not here, add it before the PR merges. If code disagrees
> with this file, the code is wrong.

---

## Terminology note: "Signal" vs "Stroke"

Across the _Paranormal_ suite, a normalized `[0,1)` environmental value is a
**Signal** (the sibling _Paranormal Voice_ app originally called this a
"Channel"; later apps renamed it to **Signal**). _Paranormal Writer_ keeps
**Signal** for environmental values and uses **Stroke** / **Drawing** for its
output. See [ADR 016](decisions/016-terminology-stroke-and-signal.md). _Paranormal
Writer_ has **no fixed channel count** — its environmental Signals **select** a
**Stroke** from a **Stroke Bank** the same way _Paranormal Voice_ selects a Word
from its word bank; the selected Strokes accumulate into a **Drawing**.

---

## Core Terms

### Session
A bounded period during which the app is actively producing Drawings for an
investigation. A Session has a start time and an end time, and owns a **Stroke
Log** (every Stroke it selected) and a **Capture Log** (every completed Drawing it
saved).

### Investigator
The app's user — a paranormal investigator who runs Sessions and reviews them.

### Stroke Primitive
One entry in the **Stroke Bank**: a normalized **abstract** pen mark defined as an
ordered path of points (a polyline / Bézier path) within a unit box `[0,1]²`.
Read-only reference data; abstract marks only — lines, arcs, loops, curves —
**never letterforms** (ADR 005/010).

### Stroke Bank
The bundled, read-only, indexed set of **Stroke Primitives** that Signals select
from — the app's reference data and the direct analog of _Paranormal Voice_'s
**Word Bank** (WordNet). Built at build time by a generator tool and shipped as a
packed asset; supports **O(1) lookup by index** (ADR 010/015).

### Stroke Selection
The deterministic, pure mapping from a **Signal Snapshot** (plus a bounded Entropy
Source dither) to (a) a **Stroke Bank index** — the *which stroke* "raw pull",
analog of Voice's word selection — and (b) a **placement** for that stroke. The
mechanism by which the room chooses each mark (ADR 002).

### Stroke Selector
The component that applies Stroke Selection continuously during a Session,
emitting a stream of **Selected Strokes** at the Generation Rate. Depends on the
`SignalSnapshotProvider`, `EntropySource`, `StrokeBank`, and `DrawingPreset`
abstractions; it knows nothing about geometry or graphics. (Analog of _Paranormal
Voice_'s Word Selector.)

### Selected Stroke
The output unit: a **Stroke Primitive** (chosen by index) together with its
**placement** on the Canvas — position, scale, rotation, and **ink** (width,
opacity, hue). Produced once per **Generation Frame** and appended to the current
Drawing. (Analog of a spoken Word / Utterance.) Where unambiguous, referred to
simply as a **Stroke**.

### Placement
The continuous attributes that shape and flow a Selected Stroke as the **Pen**
writes it — **not** an absolute position (ADR 018): `ADVANCE` (kerning gap after
the mark), `DRIFT` (vertical wobble around the baseline), `SIZE`, `LEAN`
(handwriting slant), stroke `WIDTH`, `OPACITY`, and `HUE` (Ink Palette selection).
Mapped from the Signal Snapshot within the Drawing Preset's ranges plus a bounded
Entropy Source dither (ADR 002). The Canvas position is decided by the Pen, which
links each stroke to the previous one.

### Pen / Writing Path
The mechanism by which the Canvas Renderer lays out a Drawing as continuous
**writing** (ADR 018): a Pen walks left-to-right along a baseline; each Selected
Stroke is placed so its **first point links to the Pen's current position**; the
Pen then advances (by the stroke's end + `ADVANCE`) and wraps to the next baseline
at the right margin, filling the page like lines of handwriting. This is what makes
the strokes *link into writing* rather than scatter as independent stamps.

### Canvas
The fixed drawing surface (`Canvas Width` × `Canvas Height`) onto which the
current Drawing's Selected Strokes are placed and accumulated. Reset to blank when
a new Drawing begins.

### Canvas Width / Canvas Height
The fixed pixel dimensions of the Canvas and of a rendered Frame Buffer, defined
by the active Drawing Preset as named constants — never magic numbers.

### Drawing
One **picture**: the ordered set of Selected Strokes accumulated on the Canvas
between two **Activity Lulls** (or between Session start/stop and a lull). The
output unit the Investigator perceives meaning in (automatic-drawing pareidolia).
A Session produces **many Drawings** — one per lull.

### Activity Lull (Drawing Boundary)
The condition that **completes** the current Drawing: the **Activity Level**
sustained below a named threshold `A_quiet` for a named dwell time `T_quiet`. On a
lull, a non-empty Drawing is finalized and saved as a **Capture**; the next
Drawing begins blank when activity resumes (ADR 004). An empty Drawing (zero
Strokes) is never saved.

### Compositor
The pure component that expands each Selected Stroke (primitive + placement) into
canvas-space geometry. Part of `:core:composition`; depends on no Android graphics
class.

### Canvas Renderer
The pure component that rasterizes the accumulated Drawing — the ordered Selected
Strokes — into a **Frame Buffer** of ARGB Pixels, for live display and for
encoding into a Capture. Depends on no Android graphics class. (Analog of
_Paranormal Image_'s Pixel-gram Renderer.)

### Frame Buffer
The raw grid of ARGB Pixels (`Canvas Width` × `Canvas Height`) the Canvas Renderer
produces for a Drawing, before it is displayed or encoded.

### Capture
A saved **Drawing**: the rendered image file (PNG) together with its **time span**
(start/end offsets on the Session time base), the **readings** (a representative
Signal Snapshot + Activity Level) at completion, and a reference to the Strokes
that composed it. One Capture is written per completed Drawing, so a Session has
**X Captures** (ADR 003/008). The image bytes live on disk; the store holds the
locator and metadata. (Analog of _Paranormal Image_'s Capture.)

### Capture Log
The ordered, timestamped sequence of Captures (completed Drawings) produced during
a Session. Persisted for Review.

### Capture Writer
The component that rasterizes a completed Drawing (via the Canvas Renderer) into a
stored image file (PNG) and records the accompanying readings, producing a Capture
(ADR 008). The microphone is a **Signal source only** and is never part of a
Capture.

### Stroke Log
The ordered, timestamped sequence of **every Selected Stroke** produced during a
Session — the **vector source of truth**. Each entry holds the Stroke Bank index,
its placement, the **Drawing** it belongs to, its offset on the Session time base,
and the **readings** that produced it. Enables stroke-by-stroke Review replay.
(Analog of _Paranormal Voice_'s Transcript.)

### Drawing Preset
A named, complete configuration of the output: the Canvas dimensions, the **Ink
Palette**, the **Selection Matrix** (how Signals weight the Stroke Bank index
pull), each placement attribute's **base** value and allowed **min/max** range
with its **Placement Matrix** (how Signals move it), the **Generation Rate**
bounds, and the **Drawing Boundary** constants (`A_quiet`, `T_quiet`, and a
safety cap on Strokes per Drawing). **v1:** a single built-in, read-only
**Default Preset** (ADR 006). The reference configuration of this app.

### Ink Palette
An ordered set of ink colours (or a colour-ramp definition) a Selected Stroke's
hue is chosen from. Part of the Drawing Preset (named config, F-006).

### Generation Frame
One timestamped Stroke Selection by the Stroke Selector, producing exactly one
Selected Stroke appended to the current Drawing. Frames occur at the Generation
Rate. Each is recorded in the Stroke Log (ADR 003).

### Generation Rate
How often a new Stroke is selected and placed. Driven by the Activity Level:
higher Activity Level → strokes selected faster (the room "writes" quickly); calm
→ slow drift. Bounded by named `T_min`/`T_max` constants (ADR 004).

### Signal
A single normalized value in `[0,1)` contributed by a Signal Input (e.g.
accelerometer magnitude, magnetometer magnitude, ambient light, ambient audio
energy). The environmental input that selects and places every Stroke.

### Signal Snapshot
The vector of normalized Signal values (each in `[0,1)`) drawn from all active
Signal Inputs at an instant — the "state of the room" that selects a Stroke.
Stored verbatim on each Stroke Log entry, and representatively on each Capture, as
its **readings**.

### Activity Level
A smoothed measure in `[0,1)` of recent change across Signals over a sliding
window. Drives the Generation Rate, and — via the Activity Lull — the Drawing
Boundary (ADR 004).

### Signal Input
A source of raw environmental data that contributes one or more Signals.
**v1 Signal Inputs:** Sensor Input and Ambient Audio Input.

### Sensor Input
A Signal Input derived from device sensors (e.g. accelerometer, magnetometer,
ambient light). Contributes normalized Signals.

### Ambient Audio Input
A Signal Input derived from the device microphone — ambient sound features
(e.g. amplitude/RMS, spectral characteristics) normalized to Signals. The mic is
a **Signal source only**; it is not stored in any Capture or Stroke Log entry
(ADR 008).

### Entropy Source
An abstraction that produces small non-deterministic values. It supplies the
bounded **dither** added to the selection index and placement (so a static room
never freezes the pen dead), the **jitter** on the Generation Rate, the
per-Stroke **seed material**, and the uniform **fallback** used when no Signal
Inputs are available. It knows nothing about geometry or Signals.

### Mark
An investigator-applied annotation on a **moment (timestamp)** within a Session
deemed significant — informally, a "hit." A Mark references a point on the
Session's time base, which aligns it with the nearest Stroke and Drawing; it is
not bound to a specific Stroke or Capture row. Created during a Session or during
Review.

### Review
Post-session inspection of a completed Session: browsing the **Capture Log** as a
gallery of Drawings, replaying the **Stroke Log** stroke-by-stroke, viewing each
Drawing alongside its readings and time span, and browsing/creating Marks and
exporting.

---

## Terms Under Discussion

_Add candidate terms here before promoting them above. Nothing is canonical
until it leaves this section._

- (none yet)
