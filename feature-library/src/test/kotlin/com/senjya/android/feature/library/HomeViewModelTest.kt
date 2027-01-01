package com.senjya.android.feature.library

import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.HomeRepository
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.DownloadStatus
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.DownloadedSubtitle
import com.senjya.android.core.model.HomeShelves
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.PendingProgressSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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
class HomeViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `empty shelves emit Empty state`() =
        runTest {
            val vm = HomeViewModel(FakeHomeRepo { Result.success(HomeShelves()) }, uiStrings = TestUiStrings)
            advanceUntilIdle()
            assertEquals(HomeUiState.Empty, vm.uiState.value)
        }

    @Test
    fun `non-empty shelves emit Loaded state`() =
        runTest {
            val shelves =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Frieren", type = MediaItemType.SERIES)),
                )
            val vm = HomeViewModel(FakeHomeRepo { Result.success(shelves) }, uiStrings = TestUiStrings)
            advanceUntilIdle()
            assertEquals(HomeUiState.Loaded(shelves), vm.uiState.value)
        }

    @Test
    fun `cached shelves render before network refresh completes`() =
        runTest {
            val cached =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Cached", type = MediaItemType.SERIES)),
                )
            val fresh =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("2", "Fresh", type = MediaItemType.SERIES)),
                )
            val vm =
                HomeViewModel(
                    FakeHomeRepo(
                        cached = cached,
                        block = { Result.success(fresh) },
                    ),
                    uiStrings = TestUiStrings,
                )
            advanceUntilIdle()
            assertEquals(HomeUiState.Loaded(fresh, isRefreshing = false), vm.uiState.value)
        }

    @Test
    fun `removeFromContinueWatching immediately removes item and empties state when last`() =
        runTest {
            val shelves =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Frieren", type = MediaItemType.SERIES)),
                )
            val vm = HomeViewModel(FakeHomeRepo { Result.success(shelves) }, uiStrings = TestUiStrings)
            advanceUntilIdle()

            vm.removeFromContinueWatching("1")

            assertEquals(HomeUiState.Empty, vm.uiState.value)
        }

    @Test
    fun `removeFromContinueReading immediately removes only matching book`() =
        runTest {
            val book1 = MediaItemSummary("b1", "Spice and Wolf", type = MediaItemType.BOOK)
            val book2 = MediaItemSummary("b2", "Ascendance of a Bookworm", type = MediaItemType.BOOK)
            val shelves = HomeShelves(continueReading = listOf(book1, book2))
            val vm = HomeViewModel(FakeHomeRepo { Result.success(shelves) }, uiStrings = TestUiStrings)
            advanceUntilIdle()

            vm.removeFromContinueReading("b1")

            assertEquals(
                HomeUiState.Loaded(HomeShelves(continueReading = listOf(book2))),
                vm.uiState.value,
            )
        }

    @Test
    fun `network failure with cached shelves keeps cached content`() =
        runTest {
            val cached =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Cached", type = MediaItemType.SERIES)),
                )
            val vm =
                HomeViewModel(
                    FakeHomeRepo(
                        cached = cached,
                        block = { Result.failure(IllegalStateException("Offline")) },
                    ),
                    uiStrings = TestUiStrings,
                )
            advanceUntilIdle()
            assertEquals(
                HomeUiState.Loaded(cached, isRefreshing = false, refreshErrorMessage = "Offline"),
                vm.uiState.value,
            )
        }

    @Test
    fun `network failure without cache falls back to completed downloads with error banner`() =
        runTest {
            val movie =
                DownloadedItem(
                    itemId = "m1",
                    mediaType = DownloadMediaType.VIDEO,
                    title = "Offline Movie",
                    remoteUrl = "http://localhost/m1",
                    localFilePath = "/tmp/m1.bin",
                    status = DownloadStatus.COMPLETED,
                )
            val episode =
                DownloadedItem(
                    itemId = "ep1",
                    mediaType = DownloadMediaType.VIDEO,
                    title = "Episode 1",
                    seriesTitle = "Show",
                    parentId = "show-1",
                    remoteUrl = "http://localhost/ep1",
                    localFilePath = "/tmp/ep1.bin",
                    status = DownloadStatus.COMPLETED,
                )
            val queued =
                DownloadedItem(
                    itemId = "m-queued",
                    mediaType = DownloadMediaType.VIDEO,
                    title = "Queued Movie",
                    remoteUrl = "http://localhost/mq",
                    localFilePath = "/tmp/mq.bin",
                    status = DownloadStatus.QUEUED,
                )
            val vm =
                HomeViewModel(
                    homeRepository = FakeHomeRepo { Result.failure(IllegalStateException("Offline")) },
                    downloadRepository = FakeDownloadRepo(listOf(movie, episode, queued)),
                    uiStrings = TestUiStrings,
                )
            advanceUntilIdle()

            val loaded = vm.uiState.value as HomeUiState.Loaded
            assertEquals("Offline", loaded.refreshErrorMessage)
            assertEquals(listOf("m1"), loaded.shelves.continueWatching.map { it.id })
            assertEquals(listOf("ep1"), loaded.shelves.nextUp.map { it.id })
        }

    private class FakeHomeRepo(
        private val cached: HomeShelves? = null,
        private val block: suspend () -> Result<HomeShelves>,
    ) : HomeRepository {
        override suspend fun getCachedHomeShelves(limit: Int): HomeShelves? = cached

        override suspend fun getHomeShelves(limit: Int): Result<HomeShelves> = block()
    }

    private class FakeDownloadRepo(
        initial: List<DownloadedItem>,
    ) : DownloadRepository {
        private val items = MutableStateFlow(initial)

        override fun observeAllDownloads(): Flow<List<DownloadedItem>> = items

        override fun observeDownload(itemId: String): Flow<DownloadedItem?> = items.map { list -> list.firstOrNull { it.itemId == itemId } }

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItem>> = flowOf(emptyList())

        override suspend fun getDownload(itemId: String): DownloadedItem? = items.value.firstOrNull { it.itemId == itemId }

        override suspend fun getCompletedDownload(itemId: String): DownloadedItem? =
            items.value.firstOrNull { it.itemId == itemId && it.isCompleted }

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

        override suspend fun totalBytesUsed(): Long = 0L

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
}
