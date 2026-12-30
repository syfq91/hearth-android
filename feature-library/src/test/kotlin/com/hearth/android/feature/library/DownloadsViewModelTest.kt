package com.hearth.android.feature.library

import com.hearth.android.core.api.DownloadRepository
import com.hearth.android.core.api.LibraryRepository
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.DownloadedSubtitle
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.PendingProgressSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `disk usage is only recomputed when items or status change`() =
        runTest(dispatcher) {
            val repo = CountingDownloadRepository()
            val vm = DownloadsViewModel(repo, FakeLibraryRepository())
            advanceUntilIdle()
            assertEquals(1, repo.totalBytesUsedCalls)

            val downloading = item("v1", DownloadStatus.DOWNLOADING, bytes = 100L)
            repo.items.value = listOf(downloading)
            advanceUntilIdle()
            assertEquals(2, repo.totalBytesUsedCalls)

            // Progress ticks keep the same item and status.
            repo.items.value = listOf(downloading.copy(bytesDownloaded = 500L))
            advanceUntilIdle()
            repo.items.value = listOf(downloading.copy(bytesDownloaded = 900L))
            advanceUntilIdle()
            assertEquals(2, repo.totalBytesUsedCalls)

            repo.items.value = listOf(downloading.copy(status = DownloadStatus.COMPLETED, bytesDownloaded = 1000L))
            advanceUntilIdle()
            assertEquals(3, repo.totalBytesUsedCalls)
        }

    private fun item(
        id: String,
        status: DownloadStatus,
        bytes: Long = 0L,
    ) = DownloadedItem(
        itemId = id,
        mediaType = DownloadMediaType.VIDEO,
        title = id,
        remoteUrl = "http://localhost/$id",
        localFilePath = "/tmp/$id.bin",
        status = status,
        bytesDownloaded = bytes,
        totalBytes = bytes,
    )

    private class CountingDownloadRepository : DownloadRepository {
        val items = MutableStateFlow<List<DownloadedItem>>(emptyList())
        var totalBytesUsedCalls: Int = 0

        override fun observeAllDownloads(): Flow<List<DownloadedItem>> = items

        override fun observeDownload(itemId: String): Flow<DownloadedItem?> = items.map { list -> list.firstOrNull { it.itemId == itemId } }

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItem>> = items.map { emptyList() }

        override suspend fun getDownload(itemId: String): DownloadedItem? = null

        override suspend fun getCompletedDownload(itemId: String): DownloadedItem? = null

        override suspend fun enqueueVideoDownload(
            itemId: String,
            title: String,
            subtitle: String?,
            seriesTitle: String?,
            seasonNumber: Int?,
            episodeNumber: Int?,
            parentId: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
            isSmartDownload: Boolean,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueMusicTrackDownload(
            track: MusicTrack,
            albumTitle: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueAlbumDownload(album: MediaDetail.Album): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueBookDownload(
            book: MediaDetail.Book,
            format: String,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun retryDownload(itemId: String) = Unit

        override suspend fun cancelOrDeleteDownload(itemId: String) = Unit

        override suspend fun clearAllDownloads() = Unit

        override suspend fun totalBytesUsed(): Long {
            totalBytesUsedCalls += 1
            return 0L
        }

        override suspend fun markDownloading(
            itemId: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) = Unit

        override suspend fun markCompleted(
            itemId: String,
            localArtworkPath: String?,
            subtitles: List<DownloadedSubtitle>,
            totalBytes: Long,
        ) = Unit

        override suspend fun markFailed(
            itemId: String,
            errorMessage: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) = Unit

        override suspend fun getCompletedMusicTracks(): List<MusicTrack> = emptyList()

        override suspend fun queueOfflineProgress(sync: PendingProgressSync) = Unit

        override suspend fun flushPendingProgress(): Result<Int> = Result.success(0)

        override fun authenticatedOkHttpClient(): OkHttpClient = OkHttpClient()
    }

    private class FakeLibraryRepository : LibraryRepository {
        override suspend fun getLibraries(): Result<List<Library>> = Result.success(emptyList())

        override suspend fun getCachedLibraries(): List<Library>? = null
    }
}
