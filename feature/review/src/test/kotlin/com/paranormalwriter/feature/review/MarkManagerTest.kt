package com.paranormalwriter.feature.review

import com.paranormalwriter.core.domain.MarkId
import com.paranormalwriter.core.domain.SessionId
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Pure tests for Review-time Mark management over a fake store (F-005). 100%. */
class MarkManagerTest {

    private val session = SessionId("s-1")

    @Test
    fun `creates a mark at the replay moment with sequential ids`() = runTest {
        val store = FakeSessionStore()
        val manager = MarkManager(store)

        val first = manager.createMark(session, 3.seconds, note = "knock")
        val second = manager.createMark(session, 8.seconds)

        assertEquals(MarkId("m-1"), first.id)
        assertEquals(3.seconds, first.offset)
        assertEquals("knock", first.note)
        assertEquals(MarkId("m-2"), second.id)
        assertNull(second.note)
    }

    @Test
    fun `lists marks ordered by offset`() = runTest {
        val store = FakeSessionStore()
        val manager = MarkManager(store)

        manager.createMark(session, 10.seconds)
        manager.createMark(session, 2.seconds)
        manager.createMark(session, 6.seconds)

        assertEquals(
            listOf(2.seconds, 6.seconds, 10.seconds),
            manager.marks(session).map { it.offset },
        )
    }

    @Test
    fun `negative position clamps to zero`() = runTest {
        val store = FakeSessionStore()
        val manager = MarkManager(store)

        val mark = manager.createMark(session, (-4).seconds)

        assertEquals(Duration.ZERO, mark.offset)
    }

    @Test
    fun `deletes a mark by id`() = runTest {
        val store = FakeSessionStore()
        val manager = MarkManager(store)
        val a = manager.createMark(session, 1.seconds)
        val b = manager.createMark(session, 2.seconds)

        manager.deleteMark(session, a.id)

        assertEquals(listOf(b.id), manager.marks(session).map { it.id })
    }

    @Test
    fun `deleting an unknown mark is a no-op`() = runTest {
        val store = FakeSessionStore()
        val manager = MarkManager(store)
        manager.createMark(session, 1.seconds)

        manager.deleteMark(session, MarkId("nope"))

        assertEquals(1, manager.marks(session).size)
    }

    @Test
    fun `default sequential mark ids increment from m-1`() {
        val ids = SequentialMarkIds()
        assertEquals(MarkId("m-1"), ids())
        assertEquals(MarkId("m-2"), ids())
        assertEquals("m-", SequentialMarkIds.DEFAULT_PREFIX)
    }

    @Test
    fun `sequential mark ids honor a custom prefix`() {
        val ids = SequentialMarkIds(prefix = "z")
        assertEquals(MarkId("z1"), ids())
        assertEquals(MarkId("z2"), ids())
    }

    @Test
    fun `uses an injected id factory`() = runTest {
        val store = FakeSessionStore()
        val manager = MarkManager(store) { MarkId("fixed") }
        val mark = manager.createMark(session, 1.seconds)
        assertEquals(MarkId("fixed"), mark.id)
        assertTrue(store.marksOf(session).isNotEmpty())
    }
}
