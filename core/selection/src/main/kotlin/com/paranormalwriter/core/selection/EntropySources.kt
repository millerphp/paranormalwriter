package com.paranormalwriter.core.selection

import com.paranormalwriter.core.domain.EntropySource
import java.security.SecureRandom
import kotlin.random.Random

/**
 * Deterministic [EntropySource] for tests/reproducibility — seeded `kotlin.random`.
 */
class SeedableEntropySource(seed: Long) : EntropySource {
    private val rng = Random(seed)
    override fun nextUnitDouble(): Double = rng.nextDouble()
    override fun dither(magnitude: Double): Double = (rng.nextDouble() * 2.0 - 1.0) * magnitude
}

/**
 * Production [EntropySource] backed by `SecureRandom` (ADR 013 wiring).
 */
class SecureRandomEntropySource(private val rng: SecureRandom = SecureRandom()) : EntropySource {
    override fun nextUnitDouble(): Double = rng.nextDouble()
    override fun dither(magnitude: Double): Double = (rng.nextDouble() * 2.0 - 1.0) * magnitude
}
