package com.paranormalwriter.feature.review

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Pure tests for `mm:ss.mmm` time-base formatting (F-005). Gated to 100%. */
class TimeBaseFormatTest {

    @Test
    fun `zero offset`() {
        assertEquals("00:00.000", TimeBaseFormat.format(0.seconds))
    }

    @Test
    fun `pads each field`() {
        assertEquals("00:03.007", TimeBaseFormat.format(3.seconds + 7.milliseconds))
    }

    @Test
    fun `minutes and seconds`() {
        assertEquals("01:05.250", TimeBaseFormat.format(1.minutes + 5.seconds + 250.milliseconds))
    }

    @Test
    fun `minutes are not capped at sixty`() {
        assertEquals("73:04.250", TimeBaseFormat.format(73.minutes + 4.seconds + 250.milliseconds))
    }

    @Test
    fun `whole hours roll into minutes`() {
        assertEquals("60:00.000", TimeBaseFormat.format(1.hours))
    }

    @Test
    fun `negative offset clamps to zero`() {
        assertEquals("00:00.000", TimeBaseFormat.format((-5).seconds))
    }

    @Test
    fun `separators are the named constants`() {
        assertEquals(":", TimeBaseFormat.FIELD_SEPARATOR)
        assertEquals(".", TimeBaseFormat.MILLIS_SEPARATOR)
    }
}
