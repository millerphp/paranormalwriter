package com.paranormalwriter.data.persistence

import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds

/**
 * Pure, lossless conversions between the domain time types and their persisted
 * primitive columns (ADR 014). Kept out of the Room adapter so they are fully
 * unit-testable on the JVM and gated to 100%.
 *
 * - [Instant] persists as epoch **milliseconds** (`Long`).
 * - [Duration] persists as **nanoseconds** (`Long`) so Session-time-base offsets
 *   keep sub-millisecond precision (ADR 008 alignment).
 */
object TimeConversions {

    /** Epoch-millis column value for [instant]. */
    fun instantToEpochMillis(instant: Instant): Long = instant.toEpochMilli()

    /** Reconstructs an [Instant] from an epoch-millis column value. */
    fun epochMillisToInstant(epochMillis: Long): Instant = Instant.ofEpochMilli(epochMillis)

    /** Nanosecond column value for [duration]. */
    fun durationToNanos(duration: Duration): Long = duration.inWholeNanoseconds

    /** Reconstructs a [Duration] from a nanosecond column value. */
    fun nanosToDuration(nanos: Long): Duration = nanos.nanoseconds
}
