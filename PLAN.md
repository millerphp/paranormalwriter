# PLAN.md — Build Plan for Paranormal Writer

> Task-by-task, milestone-by-milestone plan to build the app described in
> [`CLAUDE.md`](CLAUDE.md) and `/spec`. **Every milestone produces a fully
> buildable, fully tested APK that installs on the connected device via ADB.**
> Check off each task `- [x]` as it lands; check off a milestone only when its
> **Definition of Done** is fully green.

---

## What this app is (one paragraph)

Environmental **Signals select** an abstract **Stroke** from a bundled, indexed
**Stroke Bank** — exactly the way _Paranormal Voice_ selects a Word — and **place**
it on a **Canvas**. Selected strokes accumulate into a **Drawing**; when the room
falls quiet (an **Activity Lull**), the Drawing is finished, **saved as a Capture**
(a PNG + readings), and the next Drawing begins. A Session yields **X Drawings**.
Writer blends the two siblings: **selection + bank** from _Paranormal Voice_,
**discrete saved images** from _Paranormal Image_.

---

## How to use this plan

- Work milestones in order — each builds on the last and stays shippable.
- **Test-first.** Write the failing test from the spec, then the code (CLAUDE.md:
  "a bug is a gap between spec and implementation").
- A task isn't done until its tests pass **and** coverage gates hold.
- A milestone isn't done until the APK **installs and smoke-tests on device**.
- If a task needs a decision not in `/spec`, stop and add/extend an ADR first
  (append-only), then implement.

---

## Guiding principles (from CLAUDE.md)

- Spec is source of truth; code is the build artifact. Reference the governing
  spec/ADR in each PR.
- SOLID throughout. **Push all logic into pure modules** so ~100% coverage is
  achievable without fighting the Android framework — especially the selection
  math (ADR 002/004), the Stroke Bank (ADR 010), and the composition/render engine
  (ADR 005).
- No magic numbers (all tuning lives in the Default Preset / typed config),
  explicit error states, injected dependencies (constructor injection + a
  composition root, ADR 013).

---

## Test & coverage strategy

| Layer | Test type | Tool | Coverage gate |
| --- | --- | --- | --- |
| `:core:*` (pure: domain, selection, composition) | Unit (JVM) | JUnit5 + kotlinx-coroutines-test | **100%** (hard gate) |
| `:data:strokebank`, `:data:presets`, `:tools:strokebank-gen` (pure) | Unit (JVM) | JUnit5 | **100%** (hard gate) |
| Android logic (loaders, mappers, VMs) | JVM + Robolectric | JUnit + Robolectric + Turbine | **100%** (hard gate) |
| Framework glue (sensors, mic, Bitmap, Room, service) | Instrumented | AndroidJUnitRunner on device | ≥ 90% |
| UI (Compose) | Instrumented UI | Compose UI Test | screens exercised |

- Coverage measured by **JaCoCo**; CI fails under the gate. **Target: 100%
  overall**; the architecture is shaped to make this realistic (selection, bank,
  composition are pure; framework classes are thin adapters behind
  `/spec/interfaces`).

---

## Module architecture (clean architecture, DIP)

```
:core:domain        pure Kotlin — data-models + contract interfaces (no Android)
:core:selection     pure Kotlin — EntropySource impls, Selection.mapIndex/mapPlacement,
                    Timing.generationInterval, DrawingBoundary (lull state machine)
:core:composition   pure Kotlin — Compositor (placement geometry) + CanvasRenderer
:data:strokebank    StrokeBank impl + the bundled, indexed Stroke Bank asset (ADR 010/015)
:data:presets       DrawingPreset impl + the bundled read-only Default Preset (ADR 006)
:data:persistence   SessionStore + StrokeLogStore + CaptureStore (Room, ADR 014)
:feature:signals    SensorInput, MicrophoneCapture, AmbientAudioInput, SignalSnapshotProvider
:feature:capture    CaptureWriter (render Drawing → PNG, ADR 008) + Bitmap presentation adapter
:feature:session    Session orchestration + foreground service (ADR 007)
:feature:review     Review VM (gallery + stroke replay, Marks, export)
:feature:hardening  permissions UX, acknowledgements, failure messaging
:app                Compose UI + composition root (manual DI, ADR 013)
:tools:strokebank-gen  build-time CLI — enumerate stroke families → packed asset (ADR 015)
```

Contracts live in `:core:domain`; every other module depends inward on them.
Application id: `com.paranormalwriter`.

---

## Reuse from the suite (build faster & cheaper)

`../ParanormalVoice` (selection + bank + the app-agnostic layers) and
`../ParanormalImage` (the render/capture analog) are complete, working apps on the
**same** clean architecture. **Draw code from them wherever logical — copy over and
adapt rather than writing from scratch.**

> **Rename caveat:** _Paranormal Voice_ calls a normalized environmental value a
> **Channel** (`ChannelId`, `ChannelNormalizer`). Per
> [ADR 016](spec/decisions/016-terminology-stroke-and-signal.md) this app uses
> **Signal** (`SignalId`, `SignalNormalizer`). Apply that rename on every copy.
> Also rebrand the package `com.paranormalvoice` → `com.paranormalwriter`, and
> rename Word/Utterance → Stroke concepts per the GLOSSARY.

| Target module | Copy from | Adaptation |
| --- | --- | --- |
| `:core:domain` | Voice `core/domain/{EntropySource,SignalInput,SignalSnapshot,ActivityLevel,SignalSnapshotProvider,MicrophoneCapture,Session,SessionStore}.kt` | `ChannelId`→`SignalId`; drop Word/Utterance/WordBank/SpeechSynthesizer; add `StrokePrimitive`, `SelectedStroke`, `Drawing`, `Capture`, `FrameBuffer`, `DrawingPreset`, `StrokeBank`, `StrokeSelector`, `CanvasRenderer`, `CaptureWriter`, `StrokeLogStore`, `CaptureStore` from this repo's data-models/interfaces |
| `:core:selection` | Voice `core/selection/{EntropySources,SelectionConfig,Selection,DefaultWordSelector}.kt` | `EntropySources` ports verbatim; replace word-index math with `Selection.mapIndex` (raw-pull, same shape) + add `Selection.mapPlacement`, `Timing.generationInterval`, and the new `DrawingBoundary` lull state machine (ADR 002/004) |
| `:data:strokebank` | Voice `data/wordbank/{AssetWordBank,InMemoryWordBank}.kt` | `AssetWordBank`→`AssetStrokeBank`, `InMemoryWordBank`→`InMemoryStrokeBank`; words → `StrokePrimitive` paths; same O(1) indexed-asset pattern (ADR 010) |
| `:tools:strokebank-gen` | Voice `tools/wordbank-gen` (`CuratedWordBankExtractor`, `Main`) | replace WordNet extraction with parametric **stroke-family enumeration** → packed primitive asset (ADR 015); keep the deterministic build-time CLI shape |
| `:data:persistence` | Voice **whole module**: `SessionDatabase`, `SessionDao`, `RoomEntities`, `PersistenceMappers`, `RoomSessionStore`, `TimeConversions` | reuse Session/Mark tables + time conversions verbatim; `RoomTranscriptStore`→`RoomStrokeLogStore` (Stroke rows); add `RoomCaptureStore` modeled on _Paranormal Image_'s capture store |
| `:feature:signals` | Voice **whole module**: `Android{SensorInput,MicrophoneCapture}`, `AmbientAudioInput`, `AudioFeatures`, `ActivityCalculator`, `ChannelNormalizer`, `SnapshotAggregator`, `DefaultSignalSnapshotProvider` | near-verbatim; `ChannelNormalizer`→`SignalNormalizer`, `ChannelId`→`SignalId`. Largest near-verbatim win |
| `:feature:capture` | _Paranormal Image_'s capture writer + Bitmap adapter; Voice `feature/recording/{RecordingDecider,RecordingLocator,RecordingFormat}` patterns | `CaptureWriter` renders a `Drawing` via `CanvasRenderer` and encodes via `Bitmap.compress` (PNG); reuse locator/format/decider patterns |
| `:feature:session` | Voice **whole module**: `SessionCoordinator`, `SessionService`, `SessionServiceController` | swap the Word-Selector→TTS leg for StrokeSelector→(accumulate Drawing)→on-lull→CaptureWriter; foreground-service plumbing ports verbatim |
| `:feature:review` | Voice `MarkManager`, `SessionExport`, `ExportArtifacts`, `SessionShareLauncher`, `TimeBaseFormat`, `ReviewState` | reuse Marks/export/time-base; replace `AudioPlayer`/`PlaybackAlignment` with a Drawing gallery + Stroke-Log replay (re-render via `CanvasRenderer`) |
| `:feature:hardening` | Voice **whole module**: `Acknowledgements`, `FailureMessages`, `PermissionUiPolicy` | reuse permission/ack/failure UX; drop audio-focus |
| `:app` | Voice `di/AppContainer`, `ParanormalVoiceApp`, `MainActivity`, `di/PermissionStatuses` | rewire composition root to the Writer pipeline; rebrand package/label; ParaKit theme |
| build | root + module `build.gradle.kts`, `gradle/libs.versions.toml`, JaCoCo config, `settings.gradle.kts` | reuse the whole Gradle/version-catalog/coverage setup (ADR 012); rename modules |
| **no analog (write fresh)** | — | `:core:composition` (Compositor + CanvasRenderer for vector strokes), `:data:presets` (Default Drawing Preset), the stroke-family enumeration in `:tools:strokebank-gen` |

Each milestone below notes its reuse source inline as **♻️ Reuse**.

---

## ADB workflow (used at every milestone DoD)

```bash
adb devices                                   # confirm the device is attached & free
./gradlew installDebug                        # build + install the debug APK
adb shell am start -n com.paranormalwriter/.MainActivity
./gradlew testDebugUnitTest                   # JVM + Robolectric unit tests
./gradlew jacocoCoverageVerification          # enforce coverage gates
./gradlew connectedDebugAndroidTest           # instrumented tests on device
```

> Run these as **separate invocations** (combining `connectedDebugAndroidTest`
> with the JaCoCo report trips Gradle's implicit-dependency validation).
>
> **Device sharing:** two other suite builds use the connected ADB device for
> testing. **Before any on-device step, run `adb devices` and confirm the device
> is attached and not mid-install by another build; wait for access if busy.**

---

## Decisions to make as ADRs (resolve before the task that needs them)

- [x] **ADR 001** — Spec-driven development. **M0**.
- [x] **ADR 011** — Coroutines/`Flow` + `java.time`. **M0**.
- [x] **ADR 012** — Build & UI stack (minSdk 26 → native `java.time`). **M0**.
- [x] **ADR 013** — Manual composition-root DI. **M0**.
- [x] **ADR 016** — Terminology: Stroke/Drawing/Canvas; env value = Signal. **M0**.
- [x] **ADR 017** — Suite coupling: shared architecture, no runtime data exchange. **M0**.
- [x] **ADR 010** — Stroke Bank as bundled, indexed reference data. **M1**.
- [x] **ADR 015** — Stroke Bank generation & packed asset format. **M1**.
- [x] **ADR 005** — Stroke composition & canvas rendering (pure, abstract). **M2**.
- [x] **ADR 006** — Single read-only Default Drawing Preset. **M2**.
- [x] **ADR 002** — Environmental stroke selection (index + placement). **M3**.
- [x] **ADR 004** — Activity-driven timing + Drawing boundary (lull). **M3**.
- [x] **ADR 008** — Canvas output + Capture (PNG) encoding. **M5**.
- [x] **ADR 007** — Foreground-service Session execution. **M6**.
- [x] **ADR 003** — Persistence model (Stroke Log + Capture Log). **M7**.
- [x] **ADR 014** — Persistence engine: Room. **M7**.
- [x] **F-001 crash/OS-kill recovery** — _resolved:_ finalize at last activity on
      next launch; no auto-resume/discard. Implement at **M6**.
- [x] **F-005 export format** — _resolved:_ Drawing PNGs + Stroke-Log/Marks JSON +
      text summary. Implement at **M8**.

---

## Milestone overview

- [x] **M0** — Project skeleton installs & tests run on device ✅
- [x] **M1** — Stroke Bank: generator tool + bundled indexed asset + O(1) lookup ✅
- [x] **M2** — Composition + Canvas Renderer + Default Preset draw a Drawing on device ✅
- [x] **M3** — Selection core (pure): index pull + placement + timing + Drawing boundary ✅
- [x] **M4** — Live signal inputs (sensors + mic) drive the Drawing ✅
- [x] **M5** — Capture writer: save a clean Drawing as PNG + readings ✅
- [x] **M6** — Live Session loop in a foreground service (the box "writes") ✅
- [x] **M7** — Persistence: Stroke Log + Capture Log saved ✅
- [x] **M8** — Review: gallery of Drawings + stroke replay, Marks, export ✅
- [x] **M9** — Hardening, permissions UX, acknowledgements, coverage to target ✅

> **Status: COMPLETE.** All 10 milestones done. `assembleDebug` green; every unit
> test passes; aggregate `jacocoCoverageVerification` 100% on all pure modules; the
> **full instrumented suite passes on device** (capture 7/7, signals 5/5, review
> 2/2, persistence, session, strokebank). On-device smoke verified end-to-end on
> `A5PD6R5827001130` (2026-05-31): Start → foreground service writes from real
> sensors/mic → activity lulls complete Drawings (16 saved as PNGs) → Stop →
> session persisted → Review gallery + stroke replay. The room writes. 🪶

---

## M0 — Project skeleton installs & tests run on device

**Goal:** an empty-but-real multi-module app that builds, installs via ADB, and
runs the full test+coverage pipeline (with a trivial passing test per layer).

- [x] Write **ADR 001, 011, 012, 013, 016, 017**.
- [x] **♻️ Reuse:** copy the whole Gradle setup from `../ParanormalVoice` — wrapper,
      `gradle.properties`, `gradle/libs.versions.toml`, root + module
      `build.gradle.kts`, JaCoCo config — renamed modules, rebranded
      `com.paranormalvoice` → `com.paranormalwriter`.
- [x] Create the 13 modules as library/app/JVM modules with the version catalog
      (pure JVM, Android library, and tools shells; fleshed out at their milestones).
- [x] Configure Compose, min/target SDK per ADR 012 (minSdk 26, native `java.time`).
- [x] Add test deps: JUnit5, kotlinx-coroutines-test, Turbine, Compose UI test,
      AndroidJUnitRunner.
- [x] Add JaCoCo 100% gate on `:core:domain` + a root `jacocoCoverageVerification`
      (aggregate grows per milestone); instrumented coverage on `:app`.
- [x] `:app` `MainActivity` with a placeholder Compose screen ("Paranormal Writer")
      on the ParaKit gradient + manual composition root (`AppContainer` /
      `ParanormalWriterApp`).
- [x] Passing JUnit5 unit test (`:core:domain` `ProjectInfoTest`) + instrumented
      Compose test (`:app` `MainActivityTest`).
- [x] Launcher icon + label (ParaKit dark/neon identity; writing-scribble motif).

**🔌 Installable artifact:** "Paranormal Writer" screen launches on device.

**✅ DoD:** ✅ `installDebug` installs & launches on `A5PD6R5827001130`; unit +
instrumented green; `jacocoCoverageVerification` passes; ADRs
001/011/012/013/016/017 written.

---

## M1 — Stroke Bank: generator tool + bundled indexed asset + O(1) lookup

**Goal:** the abstract Stroke Bank exists as a reproducible build-time asset with
O(1) index access — the *which-stroke* selection space. Implements `StrokeBank`
([spec](spec/interfaces/stroke-bank.md), ADR 010/015).

- [x] Write **ADR 010, 015**; pinned families, sampling, `STROKE_BANK_SIZE = 639`,
      `MAX_POINTS = 16` (F-006).
- [x] **♻️ Reuse:** modeled `:tools:strokebank-gen` on Voice `tools/wordbank-gen`
      (deterministic build-time CLI); parametric stroke-family enumeration
      (`StrokeFamilies`, 6 families) → packed primitive asset (ADR 015).
- [x] **♻️ Reuse:** modeled `:data:strokebank` on Voice `data/wordbank`
      (`AssetStrokeBank`, `InMemoryStrokeBank`).
- [x] Shared pure `StrokeBankCodec` in `:core:domain` (header + fixed-stride
      fixed-point records → O(1) `primitiveAt`); `AssetStrokeBank.load(assets)`.
- [x] Debug screen: bank browser — shows `size`, scrubs the index, draws the
      selected primitive on a Compose Canvas.

**Tests (hard 100% on `:tools:strokebank-gen` + `:data:strokebank` + codec logic)**
- [x] Generator determinism (byte-identical asset); bounded paths (points in
      `[0,1]²`, length in `[2, MAX_POINTS]`); all six families present.
- [x] Loader: `size == 639`; every index decodes a valid primitive; bad
      magic/version/size fail loudly.

**🔌 Installable artifact:** a bank browser — scrub the index, see abstract strokes.

**✅ DoD:** ✅ installs via ADB; bank loads its 639 primitives on device (instrumented);
generator/loader/codec logic 100%; ADR 010/015 written.

---

## M2 — Composition + Canvas Renderer + Default Preset draw a Drawing on device

**Goal:** the pure output engine — compose placed strokes and rasterize a Drawing
from a **fixed** list of Selected Strokes, configured by the Default Preset, shown
via a minimal Bitmap adapter. Implements `CanvasRenderer`
([spec](spec/interfaces/canvas-renderer.md), ADR 005), `DrawingPreset`
([spec](spec/interfaces/drawing-preset.md), ADR 006).

- [ ] Write **ADR 005, 006**; pin `CANVAS_WIDTH`, `CANVAS_HEIGHT`, Ink Palette.
- [ ] `:core:composition`: Compositor (resolve primitive, scale/rotate/translate by
      placement) + `CanvasRenderer.render(drawing, out)` (anti-aliased poly-lines,
      selection order, reused `FrameBuffer`); pure.
- [ ] `:data:presets`: the Default Preset as named constants (canvas/palette/
      placement bases+ranges/matrices/timing/boundary) satisfying `DrawingPreset`
      invariants (F-006).
- [ ] **♻️ Reuse:** Bitmap presentation adapter modeled on _Paranormal Image_'s
      (`FrameBuffer` → `ImageBitmap`).
- [ ] Debug "drawing lab": sliders pick a few bank indices + placements → see the
      strokes composite into a Drawing.

**Tests (hard 100% on `:core:composition` + `:data:presets`)**
- [ ] Bounded channels / no overflow for all placement values; no NaN; empty
      Drawing → valid blank buffer.
- [ ] Determinism (same Drawing → byte-identical buffer); order sensitivity;
      placement correctness (translate/scale/rotate); ink presence.
- [ ] Preset invariants reject bad config; Default Preset is valid.

**🔌 Installable artifact:** a drawing lab — place strokes, watch a picture form.

**✅ DoD:** installs via ADB; an evocative Drawing renders; `:core:composition` +
`:data:presets` logic at 100%; ADR 005/006 committed.

---

## M3 — Selection core (pure): index pull + placement + timing + Drawing boundary

**Goal:** the decision logic — which stroke, where, how often, and when a Drawing
completes — fully pure and fully tested, tuning pinned. Implements `EntropySource`
+ `Selection` + `Timing` + `DrawingBoundary` ([spec](spec/interfaces/stroke-selector.md),
ADR 002/004).

- [ ] Spec-refine **F-002/F-006** with concrete Selection Matrix `W`, Placement
      Matrix `M`, ranges, `ε_idx`/`ε_place`, `T_min`/`T_max`/jitter, `A_quiet`,
      `T_quiet`, `MAX_STROKES_PER_DRAWING`, Activity window — named constants.
- [ ] **♻️ Reuse:** `EntropySources` + `SelectionConfig` from Voice `core/selection`
      (verbatim / light adapt); reshape `Selection.mapIndex` from the word-index
      raw-pull.
- [ ] `:core:selection`: `Selection.mapIndex`, `Selection.mapPlacement`,
      `Timing.generationInterval`, and the `DrawingBoundary` lull state machine —
      all pure.
- [ ] Debug "selection lab": signal sliders + an activity slider → a Drawing builds
      live (via M2) and **completes/saves-visually on a simulated lull**; reset for
      the next Drawing (no real sensors yet).

**Tests (ADR 002/004 properties — hard 100%)**
- [ ] Determinism; index coverage; monotonic placement; bounded placement; no-lock.
- [ ] Timing monotonicity vs. activity, clamped within bounds.
- [ ] Lull detection (sustained sub-`A_quiet` for `T_quiet` → exactly one
      completion; activity return resets dwell); cap enforcement; no empty Drawings.
- [ ] Entropy: seedable reproducibility; fallback drift bounded.

**🔌 Installable artifact:** a selection lab — drive signals, watch pictures build
and complete on lulls.

**✅ DoD:** installs via ADB; sliders drive Drawings live; `:core:selection` +
`:core:domain` at **100%**; tuning committed; ADR 002/004 committed.

---

## M4 — Live signal inputs (sensors + mic) drive the Drawing

**Goal:** real device sensors + mic produce a live `SignalSnapshot` +
`ActivityLevel` that visibly select and place strokes and pace Drawing completion.
Implements `SignalInput`, `MicrophoneCapture`, `SignalSnapshotProvider`.

- [ ] **♻️ Reuse:** copy the whole `feature/signals` module from `../ParanormalVoice`
      (sensors, mic, ambient-audio features, activity calculator, normalizer,
      aggregator, snapshot provider) — apply the `Channel`→`Signal` rename. Largest
      near-verbatim win.
- [ ] Runtime permission flow for microphone (and sensor needs); degraded paths
      surfaced explicitly.
- [ ] Wire SnapshotProvider → `StrokeSelector` → composition: the Drawing now
      reacts to the room, and real lulls complete pictures (in-memory for now).
- [ ] On-device performance check: render the accumulating Drawing in real time at
      `T_min` up toward `MAX_STROKES_PER_DRAWING`.

**Tests**
- [ ] Robolectric/JVM: normalization clamps to `[0,1)`; feature math; aggregation;
      activity smoothing; no-signal fallback. 100%.
- [ ] Instrumented: permission grant/deny; real sensors emit; mic feeds features.

**🔌 Installable artifact:** strokes appear and pictures complete as you move the
phone / make sound, then quiet down.

**✅ DoD:** installs via ADB; Drawings respond to environment; pure logic 100%;
instrumented sensor/mic/permission tests green.

---

## M5 — Capture writer: save a clean Drawing as PNG + readings

**Goal:** a `CaptureWriter` renders a completed Drawing and encodes it to a clean
PNG with its readings. Implements `CaptureWriter`
([spec](spec/interfaces/capture-writer.md)), ADR 008.

- [ ] Write **ADR 008**.
- [ ] **♻️ Reuse:** model `CaptureWriter` on _Paranormal Image_'s capture writer +
      reuse Voice `feature/recording` locator/format/decider patterns (encode via
      `Bitmap.compress` to PNG instead of an audio encoder).
- [ ] `CaptureWriter`: full deterministic redraw (via `CanvasRenderer`) → PNG file;
      assemble `Capture` (locator + time span + readings + stroke range);
      `Saved`/`Absent(reason)`; no partial files.
- [ ] Debug screen: build a Drawing, finish it, save a Capture, view the saved file
      + its readings.

**Tests**
- [ ] JVM with fake file sink: encode path, metadata assembly, all `Absent`
      reasons; reproducibility (redraw == live). 100% of logic.
- [ ] Instrumented: real PNG written + decodable; readings round-trip; encode
      failure doesn't stop selection.

**🔌 Installable artifact:** finish a Drawing, save it, view the saved PNG + readings.

**✅ DoD:** installs via ADB; clean saved PNG on device; writer logic 100%;
instrumented image tests green; ADR 008 committed.

---

## M6 — Live Session loop in a foreground service (the box "writes")

**Goal:** start/stop a live Session that selects from real signals, builds Drawings,
completes them on real lulls, and saves each as a Capture — with the screen off.
Implements `:feature:session` foreground service (ADR 007) wiring the whole
pipeline.

- [ ] Implement **F-001 crash/OS-kill recovery** (resolved: on next launch,
      finalize any un-ended Session at its last activity; no auto-resume/discard).
- [ ] **♻️ Reuse:** copy `feature/session` (`SessionCoordinator`, `SessionService`,
      `SessionServiceController`) from `../ParanormalVoice`; swap the Word-Selector→
      TTS leg for StrokeSelector → accumulate Drawing → on-lull → CaptureWriter.
      Foreground-service plumbing ports verbatim.
- [ ] Session coordinator: SnapshotProvider → StrokeSelector → Drawing accumulation
      → DrawingBoundary → CanvasRenderer → CaptureWriter; emit Captures (in-memory
      for now); fallback surfaced.
- [ ] Foreground service + persistent notification; start/stop only (ADR 007); runs
      screen-off / backgrounded.
- [ ] UI: Start/Stop Session; live "now writing" readout (activity, current Drawing,
      drawing count).

**Tests**
- [ ] JVM (virtual time): selection fires at intervals; lull completes a Drawing;
      stop finalizes a non-empty Drawing; fallback with no signals; coordinator
      wiring. 100%.
- [ ] Instrumented: service runs the live loop and keeps writing; stops cleanly;
      notification shows.

**🔌 Installable artifact:** press Start — the box writes on its own, finishing a
picture each time the room goes quiet, hands-free with the screen off.

**✅ DoD:** installs via ADB; full live session works hands-free; coordinator logic
100%; instrumented service tests green; F-001 recovery specced + implemented.

---

## M7 — Persistence: Stroke Log + Capture Log saved

**Goal:** each Session persists a **Stroke Log** (every Selected Stroke) and a
**Capture Log** (each completed Drawing as a saved PNG + readings), sharing the
time base. Implements `StrokeLogStore`, `CaptureStore`, `SessionStore` (ADR 003/014).

- [ ] Write **ADR 014** (already drafted); finalize Stroke/Capture schema.
- [ ] **♻️ Reuse:** copy `data/persistence` from `../ParanormalVoice` (Room DB, DAOs,
      mappers, time conversions, `RoomSessionStore`); reuse Session/Mark tables
      verbatim; adapt `RoomTranscriptStore`→`RoomStrokeLogStore` (Stroke rows); add
      `RoomCaptureStore` modeled on _Paranormal Image_'s capture store.
- [ ] Stores (Room) per data-models; image files on disk with locators in the store.
- [ ] Coordinator writes Strokes + Captures live; finalizes the logs on stop.
- [ ] UI: session list (date, duration, drawing count).

**Tests**
- [ ] Store logic (in-memory/Robolectric): append ordering, grouping by Drawing,
      finalize, marks, delete (cascade incl. image files), unknown-session returns,
      no empty Captures. 100%.
- [ ] Instrumented: real DB round-trips; image files written/cleaned; storage
      failure → `Absent` with reason; Session continues.
- [ ] Time-base alignment: Stroke/Capture offsets monotonic on the Session clock.

**🔌 Installable artifact:** run a session, stop it, see it saved with real Drawing
PNGs + a replayable Stroke Log.

**✅ DoD:** installs via ADB; sessions persist across restarts; PNGs open; store
logic 100%; instrumented persistence tests green; ADR 014 committed.

---

## M8 — Review: gallery of Drawings + stroke replay, Marks, export

**Goal:** review a finalized Session — browse the saved Drawings, replay the Stroke
Log stroke-by-stroke, create/browse Marks, export. Implements F-005.

- [ ] Implement **F-005 export format** (resolved: Drawing PNGs + Stroke-Log/Marks
      JSON + text summary).
- [ ] **♻️ Reuse:** copy `feature/review` Marks/export/time-base pieces from
      `../ParanormalVoice` (`MarkManager`, `SessionExport`, `ExportArtifacts`,
      `SessionShareLauncher`, `TimeBaseFormat`, `ReviewState`); replace the
      audio-player/playback-alignment with a Drawing gallery + Stroke-Log replay
      (re-render via `CanvasRenderer`). Also reuse `feature/hardening` for M9.
- [ ] Review screen: gallery of Captures (Drawings); selecting one shows the image
      + readings + time span; replay its strokes stroke-by-stroke (scrub).
- [ ] Create a Mark at the current moment; browse/delete Marks.
- [ ] Graceful missing/corrupt image path: surface it, re-render from the Stroke Log
      segment as fallback; rest reviewable.
- [ ] Export/share a Session per the chosen format.

**Tests**
- [ ] Review VM (JVM): ordering, capture↔mark alignment, mark create/list/delete,
      replay fidelity (re-render == Capture), missing-image states, export assembly.
      100%.
- [ ] Instrumented/Compose UI: gallery scrolling, replay scrub, mark gestures,
      export intent.

**🔌 Installable artifact:** open a past session, scrub a picture's strokes, drop
Marks on hits, export it.

**✅ DoD:** installs via ADB; full review + replay + mark + export works; review
logic 100%; instrumented UI tests green; F-005 export specced + implemented.

---

## M9 — Hardening, permissions UX, acknowledgements, coverage to target

**Goal:** a release-quality build: every error state surfaced, coverage at target.

- [ ] End-to-end permission UX (mic/sensor) incl. permanent-denial guidance.
- [ ] Audit every contract's error states are user-visible (no silent failures).
- [ ] Battery behavior for the foreground service; long-session footprint checks.
      **Every Selected Stroke is logged and every completed Drawing saved — no
      thinning/dropping** (ADR 003); surface storage usage to the Investigator
      rather than mitigating by discarding (F-004).
- [ ] On-device look pass: confirm the Default Preset produces evocative,
      pareidolia-friendly Drawings (F-006); tune named constants if needed
      (spec-refine).
- [ ] Acknowledgements screen (any third-party libs/licenses).
- [ ] Push coverage to target; release build config (signing, R8); regression pass.

**Tests**
- [ ] Full suite green; merged coverage meets the target gate.
- [ ] End-to-end instrumented happy-path + key failure paths.

**🔌 Installable artifact:** the finished app — install, grant permissions,
investigate, review, export.

**✅ DoD:** release APK installs via ADB and passes the on-device regression pass;
coverage at target; all specs/ADRs reconciled with shipped behavior.

---

## Definition of "milestone complete" (applies to every milestone)

1. [ ] All milestone tasks checked.
2. [ ] `./gradlew installDebug` succeeds; app launches via ADB on the device.
3. [ ] Unit + Robolectric + instrumented tests green.
4. [ ] `jacocoCoverageVerification` passes (100% on pure modules; target overall).
5. [ ] Manual on-device smoke test of the milestone's artifact passes.
6. [ ] Specs/ADRs updated to match anything decided during the milestone.

_Last updated: 2026-05-31_
