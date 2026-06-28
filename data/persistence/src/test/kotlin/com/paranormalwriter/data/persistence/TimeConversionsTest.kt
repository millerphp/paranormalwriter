package com.paranormalwriter.data.persistence

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

class TimeConversionsTest {

    @Test
    fun `instant round-trips through epoch millis`() {
        val instant = Instant.ofEpochMilli(1_717_000_000_123)
        val millis = TimeConversions.instantToEpochMillis(instant)
        assertEquals(1_717_000_000_123, millis)
        assertEquals(instant, TimeConversions.epochMillisToInstant(millis))
    }

    @Test
    fun `duration round-trips through nanos with sub-millisecond precision`() {
        val duration = 3.seconds + 123_456.nanoseconds
        val nanos = TimeConversions.durationToNanos(duration)
        assertEquals(3_000_123_456L, nanos)
        assertEquals(duration, TimeConversions.nanosToDuration(nanos))
    }

    @Test
    fun `zero values round-trip`() {
        assertEquals(0L, TimeConversions.durationToNanos(0.seconds))
        assertEquals(0.seconds, TimeConversions.nanosToDuration(0L))
        assertEquals(Instant.EPOCH, TimeConversions.epochMillisToInstant(0L))
        assertEquals(0L, TimeConversions.instantToEpochMillis(Instant.EPOCH))
    }
}
