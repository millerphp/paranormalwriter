package com.paranormalwriter.core.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class AudioFrameTest {

    private val at: Instant = Instant.ofEpochMilli(1_000)

    @Test
    fun exposes_pcm_and_captured_at() {
        val pcm = shortArrayOf(1, 2, 3)
        val frame = AudioFrame(pcm, at)
        assertEquals(pcm, frame.pcm)
        assertEquals(at, frame.capturedAt)
    }

    @Test
    fun equal_when_same_instance() {
        val frame = AudioFrame(shortArrayOf(1, 2), at)
        @Suppress("KotlinConstantConditions")
        assertTrue(frame == frame)
    }

    @Test
    fun equal_when_contents_and_instant_match() {
        val a = AudioFrame(shortArrayOf(1, 2, 3), at)
        val b = AudioFrame(shortArrayOf(1, 2, 3), at)
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }

    @Test
    fun not_equal_to_other_type() {
        val frame = AudioFrame(shortArrayOf(1), at)
        assertTrue(!frame.equals("not a frame"))
    }

    @Test
    fun not_equal_when_pcm_differs() {
        val a = AudioFrame(shortArrayOf(1, 2, 3), at)
        val b = AudioFrame(shortArrayOf(9, 9, 9), at)
        assertNotEquals(a, b)
    }

    @Test
    fun not_equal_when_instant_differs() {
        val a = AudioFrame(shortArrayOf(1, 2, 3), at)
        val b = AudioFrame(shortArrayOf(1, 2, 3), Instant.ofEpochMilli(2_000))
        assertNotEquals(a, b)
    }

    @Test
    fun to_string_reports_sample_count_and_instant() {
        val frame = AudioFrame(shortArrayOf(1, 2, 3), at)
        assertEquals("AudioFrame(pcm=3 samples, capturedAt=$at)", frame.toString())
    }
}
