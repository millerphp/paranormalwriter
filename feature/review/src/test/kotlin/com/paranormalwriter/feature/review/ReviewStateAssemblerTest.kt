package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.Mark
import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.Session
import com.paranormalwriter.core.domain.SessionId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

/** Pure tests for Review-state assembly: gallery, image availability, mark alignment (F-005). 100%. */
class ReviewStateAssemblerTest {

    private val sessionId = SessionId("s-1")
    private val start = Instant.parse("2026-05-31T12:00:00Z")

    /** A probe driven by explicit existence/readability sets keyed by locator. */
    private class FakeProbe(
        private val readableLocations: Set<String> = emptySet(),
        private val existingLocations: Set<String> = emptySet(),
    ) : ImageProbe {
        override suspend fun exists(location: String): Boolean = location in existingLocations
        override suspend fun readable(location: String): Boolean = location in readableLocations
    }

    private fun assembler(store: FakeSessionStore, probe: ImageProbe) =
        ReviewStateAssembler(store, store, probe)

    private suspend fun seedSession(store: FakeSessionStore): Session {
        val session = Session(sessionId, start, start.plusSeconds(30), 2)
        store.put(session)
        return session
    }

    @Test
    fun `unknown session is not found and empty`() = runTest {
        val store = FakeSessionStore()
        val model = assembler(store, FakeProbe()).assemble(sessionId)

        assertFalse(model.found)
        assertNull(model.session)
        assertTrue(model.gallery.isEmpty())
        assertTrue(model.marks.isEmpty())
        assertTrue(model.isEmpty)
    }

    @Test
    fun `empty session is a valid empty review`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        val model = assembler(store, FakeProbe()).assemble(sessionId)

        assertTrue(model.found)
        assertTrue(model.isEmpty)
        assertTrue(model.gallery.isEmpty())
    }

    @Test
    fun `gallery is ordered by start offset`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        store.add(sessionId, capture("c-2", drawingIndex = 1, startOffset = 20.seconds, endOffset = 25.seconds, imageLocation = "/img/1.png"))
        store.add(sessionId, capture("c-1", drawingIndex = 0, startOffset = 2.seconds, endOffset = 8.seconds, imageLocation = "/img/0.png"))

        val probe = FakeProbe(readableLocations = setOf("/img/0.png", "/img/1.png"))
        val model = assembler(store, probe).assemble(sessionId)

        assertEquals(listOf("/img/0.png", "/img/1.png"), model.gallery.map { it.capture.imageLocation })
        assertEquals(listOf(0, 1), model.gallery.map { it.capture.drawingIndex })
    }

    @Test
    fun `readable image is available and not flagged for fallback`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        store.add(sessionId, capture("c-1", 0, 2.seconds, 8.seconds, "/img/0.png"))
        val model = assembler(store, FakeProbe(readableLocations = setOf("/img/0.png"))).assemble(sessionId)

        val item = model.gallery.single()
        assertEquals(ImageAvailability.AVAILABLE, item.availability)
        assertFalse(item.renderFromStrokeLog)
    }

    @Test
    fun `existing but undecodable image is corrupt and flagged for fallback`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        store.add(sessionId, capture("c-1", 0, 2.seconds, 8.seconds, "/img/0.png"))
        val probe = FakeProbe(existingLocations = setOf("/img/0.png"))
        val model = assembler(store, probe).assemble(sessionId)

        val item = model.gallery.single()
        assertEquals(ImageAvailability.CORRUPT, item.availability)
        assertTrue(item.renderFromStrokeLog)
    }

    @Test
    fun `missing image is reported and flagged for fallback`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        store.add(sessionId, capture("c-1", 0, 2.seconds, 8.seconds, "/img/gone.png"))
        val model = assembler(store, FakeProbe()).assemble(sessionId)

        val item = model.gallery.single()
        assertEquals(ImageAvailability.MISSING, item.availability)
        assertTrue(item.renderFromStrokeLog)
    }

    @Test
    fun `marks align to the nearest capture by start offset`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        store.add(sessionId, capture("c-1", 0, 2.seconds, 8.seconds, "/img/0.png"))
        store.add(sessionId, capture("c-2", 1, 20.seconds, 25.seconds, "/img/1.png"))
        store.addMark(sessionId, Mark(MarkId("m-1"), 3.seconds, "near first"))
        store.addMark(sessionId, Mark(MarkId("m-2"), 19.seconds, "near second"))
        val probe = FakeProbe(readableLocations = setOf("/img/0.png", "/img/1.png"))

        val model = assembler(store, probe).assemble(sessionId)

        assertEquals(listOf(0, 1), model.marks.map { it.galleryIndex })
        assertEquals(listOf(MarkId("m-1"), MarkId("m-2")), model.marks.map { it.mark.id })
    }

    @Test
    fun `mark tie aligns to the earlier capture`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        store.add(sessionId, capture("c-1", 0, 0.seconds, 4.seconds, "/img/0.png"))
        store.add(sessionId, capture("c-2", 1, 10.seconds, 14.seconds, "/img/1.png"))
        store.addMark(sessionId, Mark(MarkId("m-1"), 5.seconds, null)) // equidistant
        val probe = FakeProbe(readableLocations = setOf("/img/0.png", "/img/1.png"))

        val model = assembler(store, probe).assemble(sessionId)

        assertEquals(0, model.marks.single().galleryIndex)
    }

    @Test
    fun `marks with no captures align to NONE`() = runTest {
        val store = FakeSessionStore()
        seedSession(store)
        store.addMark(sessionId, Mark(MarkId("m-1"), 5.seconds, null))
        val model = assembler(store, FakeProbe()).assemble(sessionId)

        assertEquals(StrokeAlignment.NONE, model.marks.single().galleryIndex)
    }

    @Test
    fun `availability enum exposes its entries`() {
        assertEquals(3, ImageAvailability.entries.size)
        assertEquals(ImageAvailability.AVAILABLE, ImageAvailability.valueOf("AVAILABLE"))
    }
}
