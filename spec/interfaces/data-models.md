# Data Models

> Status: **DRAFT** · Last updated: 2026-05-31
>
> The value objects and entities the contracts exchange. All names map to
> [`/spec/GLOSSARY.md`](../GLOSSARY.md). These are contracts, not implementations —
> no behavior beyond construction/validation invariants.

## Assumptions ratified by ADR

- **Coroutines/`Flow`** (`kotlinx.coroutines`) for streaming contracts (ADR 011).
- **`java.time.Instant` / `kotlin.time.Duration`** for time; `minSdk 26` gives
  native `java.time` (ADR 011/012).
- All positions within a Session share the Session's **time base**: the canonical
  position of a Selected Stroke / Capture / Mark is its `offset: Duration` from
  `Session.startedAt` (aligns the Stroke Log ↔ Capture Log ↔ Marks, ADR 003).

## Identifiers

```kotlin
@JvmInline value class SessionId(val value: String)
@JvmInline value class StrokeId(val value: String)
@JvmInline value class CaptureId(val value: String)
@JvmInline value class MarkId(val value: String)
```

## Signals (environmental input)

```kotlin
/** Identifies an environmental Signal (GLOSSARY: Signal; ADR 016). */
enum class SignalId {
    ACCELEROMETER_MAGNITUDE,
    MAGNETOMETER_MAGNITUDE,   // EMF proxy
    LIGHT,
    AUDIO_RMS,
    AUDIO_SPECTRAL_CENTROID,
}

/**
 * Normalized values of all active Signals at one instant (GLOSSARY: Signal
 * Snapshot). Each value is in [0,1). Signals absent from the map are unavailable
 * at this instant. Stored verbatim on each Stroke Log entry as its "readings".
 */
data class SignalSnapshot(
    val capturedAt: Instant,
    val signals: Map<SignalId, Double>,
) {
    init {
        require(signals.values.all { it in 0.0..<1.0 }) {
            "Signal values must be normalized to [0,1)"
        }
    }
}

/** Smoothed recent change across Signals, in [0,1) (GLOSSARY: Activity Level). */
@JvmInline value class ActivityLevel(val value: Double) {
    init { require(value in 0.0..<1.0) { "ActivityLevel must be in [0,1)" } }
}
```

## Stroke Bank

```kotlin
/** The fixed pixel dimensions of the Canvas (GLOSSARY: Canvas Width / Height). */
data class CanvasSize(val width: Int, val height: Int) {
    init { require(width > 0 && height > 0) { "canvas dimensions must be positive" } }
}

/**
 * A point on a normalized Stroke Primitive path, in the unit box [0,1]²
 * (GLOSSARY: Stroke Primitive). Resolved to Canvas space by the Compositor.
 */
data class UnitPoint(val x: Double, val y: Double) {
    init { require(x in 0.0..1.0 && y in 0.0..1.0) { "primitive points must be in [0,1]" } }
}

/**
 * One abstract mark in the Stroke Bank (GLOSSARY: Stroke Primitive). A normalized
 * ordered path; carries no ink or placement (those come from a SelectedStroke).
 */
data class StrokePrimitive(
    val familyId: Int,           // which stroke family produced it (ADR 015)
    val path: List<UnitPoint>,   // ordered, length in [2, maxPoints]
) {
    init { require(path.size >= 2) { "a stroke primitive needs at least 2 points" } }
}
```

## Selected Stroke (the output unit)

```kotlin
/** The mappable placement attributes of a Selected Stroke (GLOSSARY: Placement). */
enum class PlacementId {
    X,          // 0..1 → Canvas x of the primitive's origin
    Y,          // 0..1 → Canvas y of the primitive's origin
    SCALE,      // 0..1 → size within preset range
    ROTATION,   // 0..1 → 0..360°
    WIDTH,      // 0..1 → stroke width within preset range
    OPACITY,    // 0..1
    HUE,        // 0..1 → indexes the Ink Palette
}

/** A colour stop in the Ink Palette (GLOSSARY: Ink Palette). */
data class PaletteStop(val position: Double, val argb: Int) {
    init { require(position in 0.0..1.0) { "palette stop position must be in [0,1]" } }
}

/** Inclusive-min / inclusive-max range for one placement attribute (named config). */
data class PlacementRange(val min: Double, val max: Double) {
    init { require(min <= max) { "PlacementRange min must be <= max" } }
}

/**
 * One mark added to the current Drawing (GLOSSARY: Selected Stroke). A Stroke Bank
 * index plus its placement, plus the readings + offset that produced it. The
 * output of one Generation Frame (ADR 002).
 */
data class SelectedStroke(
    val id: StrokeId,
    val offset: Duration,                  // from Session.startedAt (time base)
    val drawingIndex: Int,                 // which Drawing it belongs to (0-based)
    val bankIndex: Int,                    // index into the Stroke Bank (ADR 010)
    val placement: Map<PlacementId, Double>, // every PlacementId present, within range
    val signals: Map<SignalId, Double>,    // the readings: driving Signal Snapshot
    val activityLevel: ActivityLevel,      // the readings: activity at this moment
) {
    init { require(PlacementId.entries.all { it in placement }) { "every PlacementId must be present" } }
}
```

## Canvas / Frame Buffer

```kotlin
/**
 * The raw grid of pixels the Canvas Renderer produces (GLOSSARY: Frame Buffer).
 * `pixels` is row-major ARGB, length == size.width * size.height.
 */
data class FrameBuffer(
    val size: CanvasSize,
    val pixels: IntArray,   // ARGB per pixel, row-major
) {
    init {
        require(pixels.size == size.width * size.height) {
            "pixels length must equal width*height"
        }
    }
}

/**
 * The ordered Selected Strokes of one picture (GLOSSARY: Drawing), handed to the
 * Canvas Renderer. Delimited by Activity Lulls (ADR 004).
 */
data class Drawing(
    val index: Int,
    val strokes: List<SelectedStroke>,   // in selection order
)
```

## Session entities

```kotlin
/**
 * GLOSSARY: Capture — a persisted Drawing. The image bytes live on disk at
 * [imageLocation]; this record holds the readings and metadata that produced it
 * (ADR 003/008). One Capture per completed Drawing.
 */
data class Capture(
    val id: CaptureId,
    val drawingIndex: Int,
    val startOffset: Duration,             // first stroke's offset (time base)
    val endOffset: Duration,               // completion offset (time base)
    val imageLocation: String,             // opaque storage locator (file uri / path)
    val format: String,                    // e.g. "image/png"
    val size: CanvasSize,                  // dimensions of the saved Drawing
    val signals: Map<SignalId, Double>,    // the readings at completion
    val activityLevel: ActivityLevel,      // the readings at completion
    val strokeCount: Int,                  // strokes composing this Drawing
)

/** GLOSSARY: Mark — annotation at a moment on the Session time base. */
data class Mark(
    val id: MarkId,
    val offset: Duration,       // from Session.startedAt
    val note: String?,          // optional investigator note
)

/** GLOSSARY: Stroke Log — ordered Selected Strokes of a Session (vector truth). */
data class StrokeLog(
    val sessionId: SessionId,
    val strokes: List<SelectedStroke>,   // ordered by offset, ascending
)

/** GLOSSARY: Capture Log — ordered Captures (completed Drawings) of a Session. */
data class CaptureLog(
    val sessionId: SessionId,
    val captures: List<Capture>,   // ordered by startOffset, ascending
)

/** GLOSSARY: Session — start/stop only in v1 (ADR 007); no pause/resume. */
data class Session(
    val id: SessionId,
    val startedAt: Instant,
    val endedAt: Instant?,      // null while active
    val drawingCount: Int,      // number of Captures produced (for the session list)
)
```

## Outcomes (explicit error states — no silent failures)

```kotlin
/** Result of the Capture Writer (ADR 008, F-004). */
sealed interface CaptureResult {
    data class Saved(val capture: Capture) : CaptureResult
    data class Absent(val reason: CaptureUnavailable) : CaptureResult
}

enum class CaptureUnavailable { STORAGE_UNAVAILABLE, ENCODER_ERROR }
```
