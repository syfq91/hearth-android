package com.hearth.android.feature.library

import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeShelvesGroupingTest {
    @Test
    fun `empty input returns empty shelves`() {
        assertTrue(groupRecentlyAddedByType(emptyList()).isEmpty())
    }

    @Test
    fun `groups recently added items into separate rows per type in stable order`() {
        val book = MediaItemSummary(id = "b1", title = "Book 1", type = MediaItemType.BOOK)
        val movie1 = MediaItemSummary(id = "m1", title = "Movie 1", type = MediaItemType.MOVIE)
        val episode = MediaItemSummary(id = "e1", title = "Episode 1", type = MediaItemType.EPISODE)
        val movie2 = MediaItemSummary(id = "m2", title = "Movie 2", type = MediaItemType.MOVIE)
        val album = MediaItemSummary(id = "a1", title = "Album 1", type = MediaItemType.ALBUM)

        val shelves = groupRecentlyAddedByType(listOf(book, movie1, episode, movie2, album))

        assertEquals(
            listOf(
                MediaItemType.MOVIE,
                MediaItemType.EPISODE,
                MediaItemType.ALBUM,
                MediaItemType.BOOK,
            ),
            shelves.map { it.type },
        )
        assertEquals(listOf(movie1, movie2), shelves[0].items)
        assertEquals(R.string.home_recently_added_movies, shelves[0].titleRes)
        assertEquals(R.string.home_recently_added_episodes, shelves[1].titleRes)
        assertEquals(R.string.home_recently_added_albums, shelves[2].titleRes)
        assertEquals(R.string.home_recently_added_books, shelves[3].titleRes)
    }
}
