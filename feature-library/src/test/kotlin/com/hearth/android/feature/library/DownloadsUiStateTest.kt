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
                            remoteUrl = "",
                            localFilePath = "/tmp/v1.bin",
                            totalBytes = 1000L,
                            status = DownloadStatus.COMPLETED,
                        ),
                        DownloadedItem(
                            itemId = "v2",
                            mediaType = DownloadMediaType.VIDEO,
                            title = "Movie 2",
                            remoteUrl = "",
                            localFilePath = "/tmp/v2.bin",
                            totalBytes = 500L,
                            status = DownloadStatus.COMPLETED,
                        ),
                        DownloadedItem(
                            itemId = "b1",
                            mediaType = DownloadMediaType.BOOK,
                            title = "Book 1",
                            remoteUrl = "",
                            localFilePath = "/tmp/b1.epub",
                            totalBytes = 200L,
                            status = DownloadStatus.COMPLETED,
                        ),
                    ),
                totalBytesUsed = 1700L,
            )

        assertEquals(
            listOf(
                DownloadLibraryGroup(DownloadMediaType.VIDEO, itemCount = 2, totalBytes = 1500L),
                DownloadLibraryGroup(DownloadMediaType.BOOK, itemCount = 1, totalBytes = 200L),
            ),
            state.libraryGroups,
        )
        assertEquals(2, state.itemsFor(DownloadMediaType.VIDEO).size)
        assertTrue(state.itemsFor(DownloadMediaType.MUSIC_TRACK).isEmpty())
        assertEquals(1, state.itemsFor(DownloadMediaType.BOOK).size)
    }

    @Test
    fun libraryGroupsIsEmptyWhenNoDownloads() {
        assertTrue(DownloadsUiState().libraryGroups.isEmpty())
    }
}
