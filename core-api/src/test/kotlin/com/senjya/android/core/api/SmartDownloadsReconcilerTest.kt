package com.senjya.android.core.api

import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.DownloadStatus
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.DownloadedSubtitle
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.HomeShelves
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.PendingProgressSync
import com.senjya.android.core.model.SeasonInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SmartDownloadsReconcilerTest {
    @Test
    fun `disabled smart downloads is a no-op`() =
        runTest {
            val prefs = InMemoryDownloadPreferencesStore(DownloadPreferences(smartDownloadsEnabled = false))
            val downloads = FakeDownloadRepository()
            val reconciler =
                SmartDownloadsReconciler(
                    preferencesStore = prefs,
                    homeRepository = FakeHomeRepository(Result.success(HomeShelves())),
                    detailRepository = FakeDetailRepository(),
                    downloadRepository = downloads,
                    ioDispatcher = Dispatchers.IO,
                )

            val report = reconciler.reconcile().getOrThrow()

            assertEquals(SmartDownloadsReport(enqueuedCount = 0, deletedCount = 0), report)
            assertEquals(0, downloads.flushCount)
            assertTrue(downloads.enqueued.isEmpty())
            assertTrue(downloads.deleted.isEmpty())
        }

    @Test
    fun `flushes pending progress before reconciling and aborts if flush fails`() =
        runTest {
            val prefs = InMemoryDownloadPreferencesStore(DownloadPreferences(smartDownloadsEnabled = true))
            val downloads =
                FakeDownloadRepository(
                    initial = listOf(videoDownload("m-old", isSmart = true)),
                    flushResult = Result.failure(IOException("offline")),
                )
            val reconciler =
                SmartDownloadsReconciler(
                    preferencesStore = prefs,
                    homeRepository = FakeHomeRepository(Result.success(HomeShelves())),
                    detailRepository = FakeDetailRepository(),
                    downloadRepository = downloads,
                    ioDispatcher = Dispatchers.IO,
                )

            val result = reconciler.reconcile()

            assertTrue(result.isFailure)
            assertEquals(1, downloads.flushCount)
            assertTrue(downloads.deleted.isEmpty())
        }

    @Test
    fun `enqueues next episodes and movies, deletes watched smart downloads, keeps manual downloads`() =
        runTest {
            val prefs =
                InMemoryDownloadPreferencesStore(
                    DownloadPreferences(
                        smartDownloadsEnabled = true,
                        smartDownloadEpisodesPerShow = 2,
                        smartDownloadMaxShows = 3,
                        smartDownloadMaxMovies = 2,
                    ),
                )
            val shelves =
                HomeShelves(
                    continueWatching =
                        listOf(
                            MediaItemSummary(id = "movie-inprog", title = "In Progress", type = MediaItemType.MOVIE),
                        ),
                    favorites =
                        listOf(
                            MediaItemSummary(id = "movie-fav", title = "Favorite Movie", type = MediaItemType.MOVIE),
                            MediaItemSummary(id = "movie-extra", title = "Extra Movie", type = MediaItemType.MOVIE),
                        ),
                    nextUp =
                        listOf(
                            MediaItemSummary(id = "ep-2", title = "Episode 2", type = MediaItemType.EPISODE),
                        ),
                )
            val details =
                FakeDetailRepository(
                    items =
                        mapOf(
                            "ep-2" to
                                MediaDetail.Movie(
                                    id = "ep-2",
                                    title = "Episode 2",
                                    seriesId = "show-1",
                                    seriesTitle = "Show One",
                                ),
                            "show-1" to
                                MediaDetail.Series(
                                    id = "show-1",
                                    title = "Show One",
                                    seasons =
                                        listOf(
                                            SeasonInfo(
                                                id = "s-1",
                                                seasonNumber = 1,
                                                title = "Season 1",
                                                episodeCount = 4,
                                            ),
                                        ),
                                ),
                        ),
                    seasonEpisodes =
                        mapOf(
                            "s-1" to
                                listOf(
                                    EpisodeInfo(id = "ep-1", episodeNumber = 1, title = "Ep 1", watched = true),
                                    EpisodeInfo(id = "ep-2", episodeNumber = 2, title = "Ep 2", watched = false),
                                    EpisodeInfo(id = "ep-3", episodeNumber = 3, title = "Ep 3", watched = false),
                                    EpisodeInfo(id = "ep-4", episodeNumber = 4, title = "Ep 4", watched = false),
                                ),
                        ),
                )
            val downloads =
                FakeDownloadRepository(
                    initial =
                        listOf(
                            videoDownload("ep-1", isSmart = true),
                            videoDownload("manual-old", isSmart = false),
                            videoDownload("ep-2", isSmart = true),
                        ),
                )
            val reconciler =
                SmartDownloadsReconciler(
                    preferencesStore = prefs,
                    homeRepository = FakeHomeRepository(Result.success(shelves)),
                    detailRepository = details,
                    downloadRepository = downloads,
                    ioDispatcher = Dispatchers.IO,
                )

            val report = reconciler.reconcile().getOrThrow()

            assertEquals(1, downloads.flushCount)
            assertEquals(listOf("ep-1"), downloads.deleted)
            assertEquals(setOf("movie-inprog", "movie-fav", "ep-3"), downloads.enqueued.toSet())
            assertEquals(SmartDownloadsReport(enqueuedCount = 3, deletedCount = 1), report)
            assertTrue(downloads.smartFlags.values.all { it })
        }

    private fun videoDownload(
        id: String,
        isSmart: Boolean,
    ): DownloadedItem =
        DownloadedItem(
            itemId = id,
            mediaType = DownloadMediaType.VIDEO,
            title = id,
            remoteUrl = "http://localhost/$id",
            localFilePath = "/tmp/$id.bin",
            status = DownloadStatus.COMPLETED,
            isSmartDownload = isSmart,
        )

    private class FakeHomeRepository(
        private val result: Result<HomeShelves>,
    ) : HomeRepository {
        override suspend fun getHomeShelves(limit: Int): Result<HomeShelves> = result
    }

    private class FakeDetailRepository(
        private val items: Map<String, MediaDetail> = emptyMap(),
        private val seasonEpisodes: Map<String, List<EpisodeInfo>> = emptyMap(),
    ) : DetailRepository {
        override suspend fun getDetail(
            itemId: String,
            type: MediaItemType,
        ): Result<MediaDetail> =
            items[itemId]?.let { Result.success(it) }
                ?: Result.failure(NoSuchElementException("No detail for $itemId"))

        override suspend fun getSeasonEpisodes(seasonId: String): Result<List<EpisodeInfo>> =
            Result.success(seasonEpisodes[seasonId].orEmpty())

        override suspend fun setFavorite(
            itemId: String,
            favorite: Boolean,
        ): Result<Boolean> = Result.success(favorite)
    }

    private class FakeDownloadRepository(
        initial: List<DownloadedItem> = emptyList(),
        private val flushResult: Result<Int> = Result.success(0),
    ) : DownloadRepository {
        private val items = MutableStateFlow(initial)
        var flushCount = 0
        val enqueued = mutableListOf<String>()
        val smartFlags = mutableMapOf<String, Boolean>()
        val deleted = mutableListOf<String>()

        override fun observeAllDownloads(): Flow<List<DownloadedItem>> = items

        override fun observeDownload(itemId: String): Flow<DownloadedItem?> = items.map { list -> list.firstOrNull { it.itemId == itemId } }

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItem>> =
            items.map { list -> list.filter { it.parentId == parentId } }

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
        ): Result<Unit> {
            enqueued += itemId
            smartFlags[itemId] = isSmartDownload
            return Result.success(Unit)
        }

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

        override suspend fun cancelOrDeleteDownload(itemId: String) {
            deleted += itemId
            items.value = items.value.filterNot { it.itemId == itemId }
        }

        override suspend fun clearAllDownloads() {
            items.value = emptyList()
        }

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

        override suspend fun flushPendingProgress(): Result<Int> {
            flushCount++
            return flushResult
        }

        override fun authenticatedOkHttpClient(): OkHttpClient = OkHttpClient()
    }
}
