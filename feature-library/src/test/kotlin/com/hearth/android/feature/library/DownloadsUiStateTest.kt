package com.hearth.android.feature.library

import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsUiStateTest {
    @Test
    fun libraryGroupsOmitsEmptyMediaTypesAndSumsBytes() {
        val state =
            DownloadsUiState(
                items =
                    listOf(
                        DownloadedItem(
                            itemId = "v1",
                            mediaType = DownloadMediaType.VIDEO,
                            title = "Movie 1",
                            libraryId = "lib-videos",
                            libraryName = "Videos",
                            remoteUrl = "",
                            localFilePath = "/tmp/v1.bin",
                            totalBytes = 1000L,
                            status = DownloadStatus.COMPLETED,
                        ),
                        DownloadedItem(
                            itemId = "v2",
                            mediaType = DownloadMediaType.VIDEO,
                            title = "Movie 2",
                            libraryId = "lib-videos",
                            libraryName = "Videos",
                            remoteUrl = "",
                            localFilePath = "/tmp/v2.bin",
                            totalBytes = 500L,
                            status = DownloadStatus.COMPLETED,
                        ),
                        DownloadedItem(
                            itemId = "b1",
                            mediaType = DownloadMediaType.BOOK,
                            title = "Book 1",
                            libraryId = "lib-books",
                            libraryName = "Books",
                            remoteUrl = "",
                            localFilePath = "/tmp/b1.epub",
                            totalBytes = 200L,
                            status = DownloadStatus.COMPLETED,
                        ),
                    ),
                totalBytesUsed = 1700L,
            )

        assertEquals(2, state.libraryGroups.size)
        val bookGroup = state.libraryGroups[0]
        assertEquals("lib:lib-books", bookGroup.key)
        assertEquals("lib-books", bookGroup.libraryId)
        assertEquals(1, bookGroup.items.size)
        assertEquals(200L, bookGroup.totalBytes)

        val videoGroup = state.libraryGroups[1]
        assertEquals("lib:lib-videos", videoGroup.key)
        assertEquals("lib-videos", videoGroup.libraryId)
        assertEquals(2, videoGroup.items.size)
        assertEquals(1500L, videoGroup.totalBytes)
        assertTrue(state.musicTracks.isEmpty())
    }

    @Test
    fun libraryGroupsIsEmptyWhenNoDownloads() {
        assertTrue(DownloadsUiState().libraryGroups.isEmpty())
    }
}
