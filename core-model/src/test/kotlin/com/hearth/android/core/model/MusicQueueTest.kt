package com.hearth.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicQueueTest {
    private fun track(id: String) = MusicTrack(id = id, title = id, streamUrl = "http://localhost/$id")

    @Test
    fun `addNext inserts directly after the current index`() {
        var queue = MusicQueue(listOf(track("a"), track("b")))
        queue = queue.addNext(currentIndex = 0, track = track("x"))
        assertEquals(listOf("a", "x", "b"), queue.items.map { it.id })
    }

    @Test
    fun `sanitizePathSegment strips separators and traversal names`() {
        assertEquals("emb:3", sanitizePathSegment("emb:3"))
        assertEquals("a_b", sanitizePathSegment("a/b"))
        assertEquals("a_b", sanitizePathSegment("a\\b"))
        assertEquals("_..", sanitizePathSegment(".."))
        assertEquals("_.", sanitizePathSegment("."))
        assertEquals("_", sanitizePathSegment(""))
        assertEquals("a_.._.._b?c", sanitizePathSegment("a/../../b?c"))
    }

    @Test
    fun `queueItemKeys gives duplicate tracks distinct stable keys`() {
        val items = listOf(track("a"), track("b"), track("a"))
        assertEquals(listOf("a#0", "b#0", "a#1"), items.queueItemKeys())

        val reordered = listOf(track("b"), track("a"), track("a"))
        assertEquals(listOf("b#0", "a#0", "a#1"), reordered.queueItemKeys())
    }

    @Test
    fun `addNext on an empty queue seeds the queue`() {
        val queue = MusicQueue().addNext(currentIndex = -1, track = track("a"))
        assertEquals(listOf("a"), queue.items.map { it.id })
    }

    @Test
    fun `addToEnd appends tracks in order`() {
        val queue = MusicQueue(listOf(track("a"))).addToEnd(listOf(track("b"), track("c")))
        assertEquals(listOf("a", "b", "c"), queue.items.map { it.id })
    }

    @Test
    fun `removeAt drops the track and ignores out of range indexes`() {
        val queue = MusicQueue(listOf(track("a"), track("b"), track("c")))
        assertEquals(listOf("a", "c"), queue.removeAt(1).items.map { it.id })
        assertEquals(listOf("a", "b", "c"), queue.removeAt(9).items.map { it.id })
    }

    @Test
    fun `move reorders and ignores invalid ranges`() {
        val queue = MusicQueue(listOf(track("a"), track("b"), track("c")))
        assertEquals(listOf("b", "a", "c"), queue.move(from = 1, to = 0).items.map { it.id })
        assertEquals(listOf("a", "b", "c"), queue.move(from = -1, to = 0).items.map { it.id })
        assertEquals(listOf("a", "b", "c"), queue.move(from = 0, to = 0).items.map { it.id })
    }

    @Test
    fun `ofAlbum keeps disc and track order`() {
        val album =
            MusicAlbum(
                id = "album",
                title = "Album",
                tracks = listOf(track("t1"), track("t2"), track("t3")),
            )
        assertEquals(listOf("t1", "t2", "t3"), MusicQueue.ofAlbum(album).items.map { it.id })
    }

    @Test
    fun `startIndexFor finds the requested track and falls back to zero`() {
        val album =
            MusicAlbum(
                id = "album",
                title = "Album",
                tracks = listOf(track("t1"), track("t2"), track("t3")),
            )
        assertEquals(1, MusicQueue.startIndexFor(album, "t2"))
        assertEquals(0, MusicQueue.startIndexFor(album, "missing"))
        assertEquals(0, MusicQueue.startIndexFor(album, null))
    }

    @Test
    fun `queue reports emptiness`() {
        assertTrue(MusicQueue().isEmpty)
    }
}
