package com.hearth.android.feature.library

import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesGroupingTest {
    private fun item(
        id: String,
        type: MediaItemType = MediaItemType.MOVIE,
        libraryId: String? = null,
        libraryName: String? = null,
    ) = MediaItemSummary(
        id = id,
        title = "Title $id",
        type = type,
        libraryId = libraryId,
        libraryName = libraryName,
    )

    @Test
    fun `groups favorites by library preserving shelf and item order`() {
        val favorites =
            listOf(
                item("1", libraryId = "lib-movies", libraryName = "Movies"),
                item("2", MediaItemType.SERIES, libraryId = "lib-anime", libraryName = "Anime"),
                item("3", libraryId = "lib-movies", libraryName = "Movies"),
            )

        val shelves = groupFavoritesByLibrary(favorites)

        assertEquals(listOf("lib-movies", "lib-anime"), shelves.map { it.libraryId })
        assertEquals(listOf("Movies", "Anime"), shelves.map { it.libraryName })
        assertEquals(listOf("1", "3"), shelves[0].items.map { it.id })
        assertEquals(listOf("2"), shelves[1].items.map { it.id })
    }

    @Test
    fun `items without library form single shelf and name falls back to later item`() {
        val favorites =
            listOf(
                item("1", libraryId = "lib-movies"),
                item("2"),
                item("3", libraryId = "lib-movies", libraryName = "Movies"),
                item("4"),
            )

        val shelves = groupFavoritesByLibrary(favorites)

        assertEquals(2, shelves.size)
        assertEquals("Movies", shelves[0].libraryName)
        assertEquals(listOf("1", "3"), shelves[0].items.map { it.id })
        assertEquals(null, shelves[1].libraryId)
        assertEquals(null, shelves[1].libraryName)
        assertEquals(listOf("2", "4"), shelves[1].items.map { it.id })
    }

    @Test
    fun `empty favorites produce no shelves`() {
        assertEquals(emptyList<FavoritesLibraryShelf>(), groupFavoritesByLibrary(emptyList()))
    }
}
