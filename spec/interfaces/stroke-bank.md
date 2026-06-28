# Contract: StrokeBank

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 010](../decisions/010-stroke-bank-as-reference-data.md),
> [ADR 015](../decisions/015-stroke-bank-generation-and-asset-format.md)

## Purpose

The bundled, read-only, indexed set of abstract **Stroke Primitives** that the
Signal index pull selects from — the direct analog of `../ParanormalVoice`'s Word
Bank. Provides **O(1) lookup by index**.

## GLOSSARY terms

Stroke Bank, Stroke Primitive.

## Contract

```kotlin
interface StrokeBank {
    /** Number of Stroke Primitives in the Bank (== STROKE_BANK_SIZE, F-006). */
    val size: Int

    /**
     * The Stroke Primitive at [index] in O(1). [index] must be in [0, size).
     * The returned path is normalized within [0,1]² (ADR 010).
     */
    fun primitiveAt(index: Int): StrokePrimitive
}
```

## Notes

- The production implementation loads a packed asset (ADR 015) into an in-memory
  index (`AssetStrokeBank.load(assets)` → `InMemoryStrokeBank`), mirroring Voice's
  `AssetWordBank`/`InMemoryWordBank`.
- The selection core (`:core:selection`) depends only on `size` for the index
  pull; primitives are resolved at composition/render time (DIP).

## Error states

- `index` out of `[0, size)` → throws `IndexOutOfBoundsException` (a programming
  error; selection guarantees valid indices, F-002).
- Missing / wrong-version / undecodable asset → load fails loudly with an explicit
  error (ADR 015); no silent fallback.
