package com.senjya.android.feature.library

import com.senjya.android.core.api.DetailRepository
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.DownloadStatus
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.DownloadedSubtitle
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.PendingProgressSync
import com.senjya.android.core.model.SeasonInfo
import com.senjya.android.core.model.SubtitleTrackOption
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ItemDetailViewModelTest {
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
    fun `loading series automatically loads first season episodes`() =
        runTest {
            val series =
                MediaDetail.Series(
                    id = "s1",
                    title = "Frieren",
                    seasons =
                        listOf(
                            SeasonInfo("season-1", 1, "Season 1", 28),
                            SeasonInfo("season-2", 2, "Season 2", 12),
                        ),
                )
            val ep1 = EpisodeInfo("e1", 1, "Episode 1")
            val ep2 = EpisodeInfo("e2", 1, "Season 2 Ep 1")
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = series,
                        episodesBySeason = mapOf("season-1" to listOf(ep1), "season-2" to listOf(ep2)),
                    ),
                    FakeDownloadRepo(),
                    uiStrings = TestUiStrings,
                )
            vm.load("s1", MediaItemType.SERIES)
            advanceUntilIdle()

            assertEquals("season-1", vm.uiState.value.selectedSeasonId)
            assertEquals(listOf(ep1), vm.uiState.value.episodes)

            vm.selectSeason("season-2")
            advanceUntilIdle()
            assertEquals("season-2", vm.uiState.value.selectedSeasonId)
            assertEquals(listOf(ep2), vm.uiState.value.episodes)
        }

    @Test
    fun `toggleFavorite updates state on success and reverts on failure`() =
        runTest {
            val movie = MediaDetail.Movie(id = "m1", title = "Spirited Away", isFavorite = false)
            var shouldFail = false
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = movie,
                        episodesBySeason = emptyMap(),
                        onSetFavorite = { _, fav ->
                            if (shouldFail) Result.failure(IllegalStateException("Network")) else Result.success(fav)
                        },
                    ),
                    FakeDownloadRepo(),
                    uiStrings = TestUiStrings,
                )
            vm.load("m1", MediaItemType.MOVIE)
            advanceUntilIdle()
            assertFalse(
                vm.uiState.value.detail
                    ?.isFavorite == true,
            )

            vm.toggleFavorite()
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.detail
                    ?.isFavorite == true,
            )

            shouldFail = true
            vm.toggleFavorite()
            advanceUntilIdle()
            assertTrue(
                vm.uiState.value.detail
                    ?.isFavorite == true,
            )
        }

    @Test
    fun `downloadDetail enqueues movie download and updates uiState`() =
        runTest {
            val movie = MediaDetail.Movie(id = "m1", title = "Spirited Away", year = 2001)
            val downloadRepo = FakeDownloadRepo()
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(detail = movie, episodesBySeason = emptyMap()),
                    downloadRepo,
                    uiStrings = TestUiStrings,
                )
            vm.load("m1", MediaItemType.MOVIE)
            advanceUntilIdle()

            vm.downloadDetail()
            advanceUntilIdle()

            assertEquals(
                DownloadStatus.QUEUED,
                vm.uiState.value.downloadItem
                    ?.status,
            )
            assertEquals(
                "Spirited Away",
                vm.uiState.value.downloadItem
                    ?.title,
            )
        }

    @Test
    fun `toggleWatched updates movie watched state`() =
        runTest {
            val movie = MediaDetail.Movie(id = "m1", title = "Spirited Away", watched = false)
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(detail = movie, episodesBySeason = emptyMap()),
                    FakeDownloadRepo(),
                    uiStrings = TestUiStrings,
                )
            vm.load("m1", MediaItemType.MOVIE)
            advanceUntilIdle()
            assertFalse((vm.uiState.value.detail as? MediaDetail.Movie)?.watched == true)

            vm.toggleWatched()
            advanceUntilIdle()
            assertTrue((vm.uiState.value.detail as? MediaDetail.Movie)?.watched == true)
        }

    @Test
    fun `downloadDetail and downloadEpisode preserve series metadata and parentId`() =
        runTest {
            val episodeDetail =
                MediaDetail.Movie(
                    id = "ep-1",
                    title = "Pilot",
                    seriesId = "ser-1",
                    seriesTitle = "Show",
                    seasonNumber = 1,
                    episodeNumber = 2,
                )
            val downloadRepo = FakeDownloadRepo()
            val episodeVm = ItemDetailViewModel(FakeDetailRepo(episodeDetail, emptyMap()), downloadRepo, uiStrings = TestUiStrings)
            episodeVm.load("ep-1", MediaItemType.EPISODE)
            advanceUntilIdle()
            episodeVm.downloadDetail()
            advanceUntilIdle()
            val fromDetail = downloadRepo.getDownload("ep-1")
            assertEquals("ser-1", fromDetail?.parentId)
            assertEquals("Show", fromDetail?.seriesTitle)
            assertEquals(1, fromDetail?.seasonNumber)
            assertEquals(2, fromDetail?.episodeNumber)
            assertEquals("S01E02", fromDetail?.subtitle)

            val series =
                MediaDetail.Series(
                    id = "ser-2",
                    title = "Other Show",
                    seasons = listOf(SeasonInfo(id = "s-2", seasonNumber = 2, title = "Season 2", episodeCount = 1)),
                )
            val ep = EpisodeInfo(id = "ep-2", episodeNumber = 3, title = "Third")
            val seriesVm = ItemDetailViewModel(FakeDetailRepo(series, mapOf("s-2" to listOf(ep))), downloadRepo, uiStrings = TestUiStrings)
            seriesVm.load("ser-2", MediaItemType.SERIES)
            advanceUntilIdle()
            seriesVm.downloadEpisode(ep)
            advanceUntilIdle()
            val fromSeries = downloadRepo.getDownload("ep-2")
            assertEquals("ser-2", fromSeries?.parentId)
            assertEquals("Other Show", fromSeries?.seriesTitle)
            assertEquals(2, fromSeries?.seasonNumber)
            assertEquals(3, fromSeries?.episodeNumber)
            assertEquals("S02E03", fromSeries?.subtitle)
        }

    @Test
    fun `track selection updates state and resets on load`() =
        runTest {
            val movie = MediaDetail.Movie(id = "m1", title = "Spirited Away")
            val vm = ItemDetailViewModel(FakeDetailRepo(movie, emptyMap()), FakeDownloadRepo(), uiStrings = TestUiStrings)
            vm.load("m1", MediaItemType.MOVIE)
            advanceUntilIdle()

            assertEquals(null, vm.uiState.value.activeTrackSelection)

            val audioTrack = AudioTrackOption(index = 2, codec = "aac", language = "eng", title = "English")
            val subTrack =
                SubtitleTrackOption(
                    id = "emb:3",
                    streamIndex = 3,
                    label = "Japanese",
                    language = "jpn",
                    format = "ass",
                    isExternal = false,
                )

            vm.selectAudioTrack(audioTrack)
            vm.selectSubtitleTrack(subTrack)
            val selected = vm.uiState.value.activeTrackSelection
            assertEquals(2, selected?.audioTrackIndex)
            assertEquals("emb:3", selected?.subtitleTrackId)
            assertEquals(3, selected?.subtitleStreamIndex)
            assertFalse(selected?.subtitlesDisabled == true)

            vm.selectSubtitleTrack(null)
            val disabled = vm.uiState.value.activeTrackSelection
            assertEquals(2, disabled?.audioTrackIndex)
            assertEquals(null, disabled?.subtitleTrackId)
            assertEquals(null, disabled?.subtitleStreamIndex)
            assertTrue(disabled?.subtitlesDisabled == true)

            vm.load("m1", MediaItemType.MOVIE)
            assertEquals(null, vm.uiState.value.activeTrackSelection)
        }

    @Test
    fun `offline movie detail falls back to completed download when server and cache fail`() =
        runTest {
            val downloads = FakeDownloadRepo()
            downloads.seedCompleted(
                DownloadedItem(
                    itemId = "m-offline",
                    mediaType = DownloadMediaType.VIDEO,
                    title = "Downloaded Movie",
                    durationMs = 7_200_000L,
                    remoteUrl = "http://localhost/m-offline",
                    localFilePath = "/tmp/m-offline.bin",
                    status = DownloadStatus.COMPLETED,
                ),
            )
            val vm =
                ItemDetailViewModel(
                    detailRepository =
                        FakeDetailRepo(
                            detail = MediaDetail.Movie(id = "m-offline", title = "Unused"),
                            episodesBySeason = emptyMap(),
                            onGetDetail = { _, _ -> Result.failure(IllegalStateException("Offline")) },
                        ),
                    downloadRepository = downloads,
                    uiStrings = TestUiStrings,
                )

            vm.load("m-offline", MediaItemType.MOVIE)
            advanceUntilIdle()

            val detail = vm.uiState.value.detail as MediaDetail.Movie
            assertEquals("Downloaded Movie", detail.title)
            assertEquals(7_200, detail.runtimeSeconds)
            assertEquals(null, vm.uiState.value.errorMessage)
        }

    @Test
    fun `offline series detail synthesizes seasons and episodes from completed downloads`() =
        runTest {
            val downloads = FakeDownloadRepo()
            downloads.seedCompleted(
                DownloadedItem(
                    itemId = "ep-1",
                    mediaType = DownloadMediaType.VIDEO,
                    title = "Pilot",
                    seriesTitle = "Offline Show",
                    seasonNumber = 1,
                    episodeNumber = 1,
                    parentId = "show-offline",
                    remoteUrl = "http://localhost/ep-1",
                    localFilePath = "/tmp/ep-1.bin",
                    status = DownloadStatus.COMPLETED,
                ),
            )
            downloads.seedCompleted(
                DownloadedItem(
                    itemId = "ep-2",
                    mediaType = DownloadMediaType.VIDEO,
                    title = "Second",
                    seriesTitle = "Offline Show",
                    seasonNumber = 1,
                    episodeNumber = 2,
                    parentId = "show-offline",
                    remoteUrl = "http://localhost/ep-2",
                    localFilePath = "/tmp/ep-2.bin",
                    status = DownloadStatus.COMPLETED,
                ),
            )
            val vm =
                ItemDetailViewModel(
                    detailRepository =
                        FakeDetailRepo(
                            detail = MediaDetail.Series(id = "show-offline", title = "Unused"),
                            episodesBySeason = emptyMap(),
                            onGetDetail = { _, _ -> Result.failure(IllegalStateException("Offline")) },
                        ),
                    downloadRepository = downloads,
                    uiStrings = TestUiStrings,
                )

            vm.load("show-offline", MediaItemType.SERIES)
            advanceUntilIdle()

            val detail = vm.uiState.value.detail as MediaDetail.Series
            assertEquals("Offline Show", detail.title)
            assertEquals(1, detail.seasons.size)
            assertEquals(
                listOf("ep-1", "ep-2"),
                vm.uiState.value.episodes
                    .map { it.id },
            )
            assertEquals(null, vm.uiState.value.errorMessage)
        }

    private class FakeDownloadRepo : DownloadRepository {
        var failEnqueue: Boolean = false
        private val items = MutableStateFlow<List<DownloadedItem>>(emptyList())

        fun seedCompleted(item: DownloadedItem) {
            items.value = items.value + item
        }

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
            if (failEnqueue) return Result.failure(IllegalStateException("No space left"))
            items.value =
                items.value +
                DownloadedItem(
                    itemId = itemId,
                    mediaType = DownloadMediaType.VIDEO,
                    title = title,
                    subtitle = subtitle,
                    seriesTitle = seriesTitle,
                    seasonNumber = seasonNumber,
                    episodeNumber = episodeNumber,
                    parentId = parentId,
                    libraryId = libraryId,
                    libraryName = libraryName,
                    remoteUrl = "http://localhost/stream/$itemId",
                    localFilePath = "/tmp/$itemId.bin",
                    status = DownloadStatus.QUEUED,
                )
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

        override suspend fun getCompletedMusicTracks(): List<com.senjya.android.core.model.MusicTrack> = emptyList()

        override suspend fun queueOfflineProgress(sync: PendingProgressSync) = Unit

        override suspend fun flushPendingProgress(): Result<Int> = Result.success(0)

        override fun authenticatedOkHttpClient(): OkHttpClient = OkHttpClient()
    }

    @Test
    fun `episode load failure exposes retryable error and retryEpisodes reloads`() =
        runTest {
            val series =
                MediaDetail.Series(
                    id = "s1",
                    title = "Frieren",
                    seasons = listOf(SeasonInfo("season-1", 1, "Season 1", 1)),
                )
            val ep1 = EpisodeInfo("e1", 1, "Episode 1")
            var fail = true
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = series,
                        episodesBySeason = mapOf("season-1" to listOf(ep1)),
                        onGetEpisodes = {
                            if (fail) {
                                Result.failure(IllegalStateException("offline"))
                            } else {
                                Result.success(listOf(ep1))
                            }
                        },
                    ),
                    FakeDownloadRepo(),
                    uiStrings = TestUiStrings,
                )

            vm.load("s1", MediaItemType.SERIES)
            advanceUntilIdle()
            val failedState = vm.uiState.value
            assertEquals("offline", failedState.episodesErrorMessage)
            assertTrue(failedState.episodes.isEmpty())

            fail = false
            vm.retryEpisodes()
            advanceUntilIdle()
            assertNull(vm.uiState.value.episodesErrorMessage)
            assertEquals(listOf(ep1), vm.uiState.value.episodes)
        }

    @Test
    fun `failed download start is exposed as an error`() =
        runTest {
            val movie = MediaDetail.Movie(id = "m1", title = "Spirited Away")
            val repo = FakeDownloadRepo().apply { failEnqueue = true }
            val vm = ItemDetailViewModel(FakeDetailRepo(movie, emptyMap()), repo, uiStrings = TestUiStrings)
            vm.load("m1", MediaItemType.MOVIE)
            advanceUntilIdle()

            vm.downloadDetail()
            advanceUntilIdle()

            assertEquals("No space left", vm.uiState.value.downloadErrorMessage)
            assertFalse(vm.uiState.value.isEnqueuingDownload)
        }

    @Test
    fun `late detail response for a previous item is ignored`() =
        runTest {
            val movieA = MediaDetail.Movie(id = "a", title = "Movie A")
            val movieB = MediaDetail.Movie(id = "b", title = "Movie B")
            val aGate = CompletableDeferred<Result<MediaDetail>>()
            val bGate = CompletableDeferred<Result<MediaDetail>>()
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = movieA,
                        episodesBySeason = emptyMap(),
                        onGetDetail = { itemId, _ ->
                            if (itemId == "a") aGate.await() else bGate.await()
                        },
                    ),
                    FakeDownloadRepo(),
                    uiStrings = TestUiStrings,
                )

            vm.load("a", MediaItemType.MOVIE)
            runCurrent()
            vm.load("b", MediaItemType.MOVIE)
            runCurrent()

            bGate.complete(Result.success(movieB))
            runCurrent()
            aGate.complete(Result.success(movieA))
            advanceUntilIdle()

            val shownDetail = vm.uiState.value.detail
            assertEquals("b", shownDetail?.id)
            assertFalse(vm.uiState.value.isLoading)
        }

    @Test
    fun `late episode response for a previous season is ignored`() =
        runTest {
            val series =
                MediaDetail.Series(
                    id = "s1",
                    title = "Frieren",
                    seasons =
                        listOf(
                            SeasonInfo("season-1", 1, "Season 1", 1),
                            SeasonInfo("season-2", 2, "Season 2", 1),
                        ),
                )
            val ep1 = EpisodeInfo("e1", 1, "Season 1 Episode")
            val ep2 = EpisodeInfo("e2", 2, "Season 2 Episode")
            val seasonOneGate = CompletableDeferred<Result<List<EpisodeInfo>>>()
            val seasonTwoGate = CompletableDeferred<Result<List<EpisodeInfo>>>()
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = series,
                        episodesBySeason = emptyMap(),
                        onGetEpisodes = { seasonId ->
                            if (seasonId == "season-1") seasonOneGate.await() else seasonTwoGate.await()
                        },
                    ),
                    FakeDownloadRepo(),
                    uiStrings = TestUiStrings,
                )

            vm.load("s1", MediaItemType.SERIES)
            runCurrent()
            vm.selectSeason("season-2")
            runCurrent()

            seasonTwoGate.complete(Result.success(listOf(ep2)))
            runCurrent()
            seasonOneGate.complete(Result.success(listOf(ep1)))
            advanceUntilIdle()

            assertEquals("season-2", vm.uiState.value.selectedSeasonId)
            assertEquals(listOf(ep2), vm.uiState.value.episodes)
        }

    @Test
    fun `fresh detail keeps the season the user picked from the cached detail`() =
        runTest {
            val cached =
                MediaDetail.Series(
                    id = "s1",
                    title = "Frieren",
                    seasons =
                        listOf(
                            SeasonInfo("season-1", 1, "Season 1", 1),
                            SeasonInfo("season-2", 2, "Season 2", 1),
                        ),
                )
            val fresh = cached.copy(title = "Frieren (updated)")
            val freshGate = CompletableDeferred<Result<MediaDetail>>()
            val ep1 = EpisodeInfo("e1", 1, "Season 1 Episode")
            val ep2 = EpisodeInfo("e2", 2, "Season 2 Episode")
            val vm =
                ItemDetailViewModel(
                    FakeDetailRepo(
                        detail = fresh,
                        episodesBySeason = mapOf("season-1" to listOf(ep1), "season-2" to listOf(ep2)),
                        onGetDetail = { _, _ -> freshGate.await() },
                        cachedDetail = cached,
                    ),
                    FakeDownloadRepo(),
                    uiStrings = TestUiStrings,
                )

            vm.load("s1", MediaItemType.SERIES)
            runCurrent()
            vm.selectSeason("season-2")
            advanceUntilIdle()
            freshGate.complete(Result.success(fresh))
            advanceUntilIdle()

            val shownDetail = vm.uiState.value.detail
            assertEquals("Frieren (updated)", shownDetail?.title)
            assertEquals("season-2", vm.uiState.value.selectedSeasonId)
            assertEquals(listOf(ep2), vm.uiState.value.episodes)
        }

    private class FakeDetailRepo(
        private val detail: MediaDetail,
        private val episodesBySeason: Map<String, List<EpisodeInfo>>,
        private val onSetFavorite: suspend (String, Boolean) -> Result<Boolean> = { _, fav -> Result.success(fav) },
        private val onGetDetail: (suspend (String, MediaItemType) -> Result<MediaDetail>)? = null,
        private val onGetEpisodes: (suspend (String) -> Result<List<EpisodeInfo>>)? = null,
        private val cachedDetail: MediaDetail? = null,
    ) : DetailRepository {
        override suspend fun getCachedDetail(
            itemId: String,
            type: MediaItemType,
        ): MediaDetail? = cachedDetail

        override suspend fun getDetail(
            itemId: String,
            type: MediaItemType,
        ): Result<MediaDetail> {
            val handler = onGetDetail ?: return Result.success(detail)
            return handler(itemId, type)
        }

        override suspend fun getSeasonEpisodes(seasonId: String): Result<List<EpisodeInfo>> {
            val handler = onGetEpisodes ?: return Result.success(episodesBySeason[seasonId].orEmpty())
            return handler(seasonId)
        }

        override suspend fun setFavorite(
            itemId: String,
            favorite: Boolean,
        ): Result<Boolean> = onSetFavorite(itemId, favorite)
    }
}
