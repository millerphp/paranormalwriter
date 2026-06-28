# 012 — Build & UI Stack

- **Status:** Accepted
- **Date:** 2026-05-31
- **Deciders:** christopher@phparch.com

## Context

The app must match the suite's toolchain so the large body of reusable code from
`../ParanormalVoice` (and the layout shared with `../ParanormalImage` /
`../ParanormalVox`) ports cleanly, and so coverage tooling behaves identically.

## Decision

- **Language/Build:** Kotlin `2.0.21`, Android Gradle Plugin `8.7.3`, Gradle
  Kotlin DSL, a `gradle/libs.versions.toml` version catalog, KSP `2.0.21-1.0.28`.
- **SDKs:** `minSdk 26`, `targetSdk 35`, `compileSdk 35`. `minSdk 26` gives native
  `java.time` (ADR 011) — no desugaring.
- **UI:** Jetpack **Compose** (Compose BOM `2024.10.01`, Material 3). The
  accumulating Canvas is shown by rasterizing the Frame Buffer to an
  `ImageBitmap` (ADR 008).
- **JVM target:** 17.
- **Coverage:** **JaCoCo**, with a 100% hard gate on the pure modules
  (`:core:domain`, `:core:selection`, `:core:composition`, `:data:strokebank`,
  `:data:presets`) and a root `jacocoCoverageVerification` aggregate.
- **Application id:** `com.paranormalwriter`.

## Consequences

- The whole Gradle/version-catalog/coverage setup is copied from `../ParanormalVoice`
  and rebranded — fast, consistent (see PLAN.md M0 reuse).
- Module list mirrors the suite's clean-architecture layout (see PLAN.md).

## Supersedes / Superseded by

None. Mirrors the sibling apps.
