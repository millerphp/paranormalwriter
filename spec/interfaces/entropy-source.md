# Contract: EntropySource

> Status: **DRAFT** · Last updated: 2026-05-31 · Governed by
> [ADR 002](../decisions/002-environmental-stroke-selection.md)

## Purpose

Supplies the small non-deterministic terms the model needs: the bounded **dither**
added to the selection index and to each mapped placement attribute (so a static
room never freezes the pen dead), the **jitter** on the Generation Rate, the
per-Stroke **seed material**, plus the **uniform fallback** used when no Signal
Inputs are available. It knows nothing about geometry or Signals. Ported
near-verbatim from `../ParanormalVoice`.

## GLOSSARY terms

Entropy Source, Activity Level.

## Contract

```kotlin
interface EntropySource {
    /** A uniform double in [0,1). Source of jitter, seed material, and fallback values. */
    fun nextUnitDouble(): Double

    /**
     * A bounded dither in [-magnitude, +magnitude]. `magnitude` is a named config
     * (ε_idx for the index pull, ε_place per placement attribute; ADR 002).
     */
    fun dither(magnitude: Double): Double
}
```

Two implementations are expected (ADR 013 wiring):

- **Seedable** (test) — deterministic, for reproducible unit tests.
- **`SecureRandom`-backed** (production) — the runtime source.

## Notes

- The dither is deliberately *small and bounded* — it adds life at the margin; it
  does not drive the output. The room drives the output (ADR 002).

## Error states

- None. Pure value production; never throws.
