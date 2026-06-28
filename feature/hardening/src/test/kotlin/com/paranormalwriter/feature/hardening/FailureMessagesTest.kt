package com.paranormalwriter.feature.hardening

import com.paranormalwriter.core.domain.ActivityLevel
import com.paranormalwriter.core.domain.CanvasSize
import com.paranormalwriter.core.domain.Capture
import com.paranormalwriter.core.domain.CaptureId
import com.paranormalwriter.core.domain.CaptureResult
import com.paranormalwriter.core.domain.CaptureUnavailable
import com.paranormalwriter.feature.review.ImageAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class FailureMessagesTest {

    private fun savedCapture(): Capture = Capture(
        id = CaptureId("c-1"),
        drawingIndex = 0,
        startOffset = 0.seconds,
        endOffset = 1.seconds,
        imageLocation = "/tmp/drawing.png",
        format = "image/png",
        size = CanvasSize(8, 8),
        signals = emptyMap(),
        activityLevel = ActivityLevel(0.0),
        strokeCount = 1,
    )

    @Test
    fun `saved capture surfaces nothing`() {
        assertNull(FailureMessages.forCapture(CaptureResult.Saved(savedCapture())))
    }

    @Test
    fun `absent capture surfaces the unavailable notice`() {
        val notice = FailureMessages.forCapture(
            CaptureResult.Absent(CaptureUnavailable.STORAGE_UNAVAILABLE),
        )
        assertNotNull(notice)
        assertEquals(FailureMessages.FREE_STORAGE_ACTION, notice!!.action)
    }

    @Test
    fun `every capture unavailable reason maps to a notice`() {
        CaptureUnavailable.entries.forEach { reason ->
            val notice = FailureMessages.forCaptureUnavailable(reason)
            assertTrue(notice.message.isNotBlank())
        }
        assertEquals(
            FailureMessages.FREE_STORAGE_ACTION,
            FailureMessages.forCaptureUnavailable(CaptureUnavailable.STORAGE_UNAVAILABLE).action,
        )
        assertNull(FailureMessages.forCaptureUnavailable(CaptureUnavailable.ENCODER_ERROR).action)
    }

    @Test
    fun `image availability maps missing and corrupt, not available`() {
        assertNull(FailureMessages.forImageAvailability(ImageAvailability.AVAILABLE))
        assertNotNull(FailureMessages.forImageAvailability(ImageAvailability.MISSING))
        assertNotNull(FailureMessages.forImageAvailability(ImageAvailability.CORRUPT))
        ImageAvailability.entries.forEach { availability ->
            // Every non-available case yields a non-blank message.
            FailureMessages.forImageAvailability(availability)?.let {
                assertTrue(it.message.isNotBlank())
            }
        }
    }

    @Test
    fun `failure notice data members are exercised`() {
        val notice = FailureNotice("m", "a")
        assertEquals("m", notice.message)
        assertEquals("a", notice.action)
        assertEquals(notice, notice.copy())
        assertNotEquals(notice, notice.copy(message = "x"))
        assertEquals(notice.hashCode(), notice.copy().hashCode())
        assertTrue(notice.toString().contains("message"))
        assertNull(notice.copy(action = null).action)
    }
}
