package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/** Reads every Review value-object accessor so the data holders are fully covered. */
class ReviewModelTest {

    private val sessionId = SessionId("s-1")
    private val session = Session(sessionId, Instant.parse("2026-05-31T12:00:00Z"), null, 1)

    @Test
    fun `gallery item exposes capture and fallback flag`() {
        val cap = capture("c-1", 0, 1.seconds, 2.seconds, "/img/0.png")
        val available = GalleryItem(cap, ImageAvailability.AVAILABLE)
        val corrupt = GalleryItem(cap, ImageAvailability.CORRUPT)

        assertEquals(cap, available.capture)
        assertEquals(ImageAvailability.AVAILABLE, available.availability)
        assertFalse(available.renderFromStrokeLog)
        assertTrue(corrupt.renderFromStrokeLog)
    }

    @Test
    fun `aligned mark exposes its mark and gallery index`() {
        val mark = Mark(MarkId("m-1"), 3.seconds, "x")
        val aligned = AlignedMark(mark, 2)
        assertEquals(mark, aligned.mark)
        assertEquals(2, aligned.galleryIndex)
    }

    @Test
    fun `review model found and isEmpty reflect contents`() {
        val item = GalleryItem(capture("c-1", 0, 1.seconds, 2.seconds, "/img/0.png"), ImageAvailability.AVAILABLE)
        val aligned = AlignedMark(Mark(MarkId("m-1"), 1.seconds, null), 0)
        val populated = ReviewModel(session, listOf(item), listOf(aligned))

        assertTrue(populated.found)
        assertFalse(populated.isEmpty)
        assertEquals(session, populated.session)
        assertEquals(listOf(item), populated.gallery)
        assertEquals(listOf(aligned), populated.marks)

        val empty = ReviewModel(null, emptyList(), emptyList())
        assertFalse(empty.found)
        assertTrue(empty.isEmpty)
    }

    @Test
    fun `session export hasImages reflects locations`() {
        assertTrue(SessionExport("t", "{}", listOf("/img/0.png")).hasImages)
        val none = SessionExport("t", "{}", emptyList())
        assertFalse(none.hasImages)
        assertEquals("t", none.summaryText)
        assertEquals("{}", none.bundleJson)
        assertTrue(none.imageLocations.isEmpty())
    }
}
