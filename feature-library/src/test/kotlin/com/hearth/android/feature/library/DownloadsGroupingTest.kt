package com.hearth.android.feature.library

import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadsGroupingTest {
    private fun item(
        id: String,
        mediaType: DownloadMediaType = DownloadMediaType.VIDEO,
        libraryId: String? = null,
        libraryName: String? = null,
        totalBytes: Long = 100L,
    ) = DownloadedItem(
        itemId = id,
        mediaType = mediaType,
        title = "Title $id",
        libraryId = libraryId,
        libraryName = libraryName,
        remoteUrl = "",
        localFilePath = "/tmp/$id.bin",
        totalBytes = totalBytes,
        status = DownloadStatus.COMPLETED,
    )

    @Test
    fun `groups downloads by server library and omits empty libraries`() {
        val libraries =
            listOf(
                Library("lib-movies", "Movies", LibraryType.MOVIE),
                Library("lib-empty", "Documentaries", LibraryType.MOVIE),
                Library("lib-anime", "Anime", LibraryType.TV),
            )
        val items =
            listOf(
                item("1", libraryId = "lib-anime", libraryName = "Old Anime Name", totalBytes = 200L),
                item("2", libraryId = "lib-movies", libraryName = "Movies", totalBytes = 300L),
                item("3", libraryId = "lib-anime", libraryName = "Old Anime Name", totalBytes = 400L),
            )

        val groups = groupDownloadsByLibrary(items = items, libraries = libraries)

        assertEquals(listOf("lib-movies", "lib-anime"), groups.map { it.libraryId })
        assertEquals(listOf("Movies", "Anime"), groups.map { it.libraryName })
        assertEquals(listOf(LibraryType.MOVIE, LibraryType.TV), groups.map { it.libraryType })
        assertEquals(listOf(300L, 600L), groups.map { it.totalBytes })
        assertEquals(listOf("2"), groups[0].items.map { it.itemId })
        assertEquals(listOf("1", "3"), groups[1].items.map { it.itemId })
    }

    @Test
    fun `omits downloads without libraryId`() {
        val items =
            listOf(
                item("1", mediaType = DownloadMediaType.VIDEO, libraryId = null),
                item("2", mediaType = DownloadMediaType.BOOK, libraryId = ""),
            )

        assertEquals(emptyList<DownloadedLibraryGroup>(), groupDownloadsByLibrary(items = items))
    }

    @Test
    fun `empty downloads produce no library groups`() {
        val libraries = listOf(Library("lib-movies", "Movies", LibraryType.MOVIE))
        assertEquals(emptyList<DownloadedLibraryGroup>(), groupDownloadsByLibrary(emptyList(), libraries))
    }

    @Test
    fun `uses stored libraryName when offline and library list is unavailable`() {
        val items =
            listOf(
                item("1", mediaType = DownloadMediaType.VIDEO, libraryId = "lib-movies", libraryName = "My Movies"),
            )

        val groups = groupDownloadsByLibrary(items = items, libraries = emptyList())

        assertEquals(1, groups.size)
        assertEquals("lib:lib-movies", groups[0].key)
        assertEquals("My Movies", groups[0].libraryName)
    }
}
