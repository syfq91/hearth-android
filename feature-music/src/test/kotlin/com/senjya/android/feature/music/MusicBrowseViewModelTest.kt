package com.senjya.android.feature.music

import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.MusicRepository
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.DownloadedSubtitle
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicArtist
import com.senjya.android.core.model.MusicGenre
import com.senjya.android.core.model.MusicMostPlayed
import com.senjya.android.core.model.MusicPaged
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicSearch
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.ParsedLyrics
import com.senjya.android.core.model.PendingProgressSync
import com.senjya.android.core.player.MusicPlayerController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MusicBrowseViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private val album1 = MusicAlbum(id = "a1", title = "Album One", artistName = "Artist One")
    private val album2 = MusicAlbum(id = "a2", title = "Album Two", artistName = "Artist Two")
    private val artist = MusicArtist(id = "ar1", name = "Artist One", albumCount = 1, trackCount = 9)
    private val track =
        MusicTrack(id = "t1", title = "Song One", albumId = "a1", artistName = "Artist One", streamUrl = "http://localhost/audio/1")
    private val genre = MusicGenre(name = "Rock", albumCount = 2, trackCount = 18)

    private lateinit var repository: FakeMusicRepository
    private lateinit var playerController: FakeMusicPlayerController
    private lateinit var downloadRepository: FakeDownloadRepository
    private lateinit var viewModel: MusicBrowseViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeMusicRepository()
        playerController = FakeMusicPlayerController()
        downloadRepository = FakeDownloadRepository()
        viewModel = MusicBrowseViewModel(repository, playerController, downloadRepository, uiStrings = TestUiStrings)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun openLibraryLoadsFirstAlbumsPage() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(listOf(album1, album2), state.albums)
            assertEquals(2, state.albumsTotal)
            assertTrue(!state.isLoading)
        }

    @Test
    fun selectTabLoadsArtistsSongsAndGenres() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()

            viewModel.selectTab(MusicBrowseTab.ARTISTS)
            advanceUntilIdle()
            assertEquals(listOf(artist), viewModel.uiState.value.artists)

            viewModel.selectTab(MusicBrowseTab.SONGS)
            advanceUntilIdle()
            assertEquals(listOf(track), viewModel.uiState.value.tracks)

            viewModel.selectTab(MusicBrowseTab.GENRES)
            advanceUntilIdle()
            assertEquals(listOf(genre), viewModel.uiState.value.genres)
        }

    @Test
    fun `late albums response does not switch back to the selected tab`() =
        runTest(dispatcher) {
            val gate = CompletableDeferred<Unit>()
            repository.albumsGate = gate
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            runCurrent()

            viewModel.selectTab(MusicBrowseTab.SONGS)
            advanceUntilIdle()
            gate.complete(Unit)
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(MusicBrowseTab.SONGS, state.selectedTab)
            assertEquals(listOf(track), state.tracks)
            assertTrue(!state.isLoading)
        }

    @Test
    fun selectArtistShowsAlbumsInArtistsTabAndClearRestores() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()
            viewModel.selectTab(MusicBrowseTab.ARTISTS)
            advanceUntilIdle()

            viewModel.selectArtist(artist)
            advanceUntilIdle()

            assertEquals("ar1", repository.lastArtistId)
            assertNull(repository.lastGenre)
            val filtered = viewModel.uiState.value
            assertEquals(MusicBrowseTab.ARTISTS, filtered.selectedTab)
            assertEquals(artist, filtered.selectedArtist)
            assertEquals(listOf(album1), filtered.artistAlbums)
            assertEquals(listOf(album1, album2), filtered.albums)

            viewModel.clearAlbumFilter()
            advanceUntilIdle()

            assertEquals(MusicBrowseTab.ARTISTS, viewModel.uiState.value.selectedTab)
            assertNull(viewModel.uiState.value.selectedArtist)
            assertEquals(listOf(artist), viewModel.uiState.value.artists)
        }

    @Test
    fun selectGenreShowsTracksInGenresTabAndClearRestores() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()
            viewModel.selectTab(MusicBrowseTab.GENRES)
            advanceUntilIdle()

            viewModel.selectGenre(genre)
            advanceUntilIdle()

            assertEquals("Rock", repository.lastGenre)
            assertNull(repository.lastArtistId)
            val filtered = viewModel.uiState.value
            assertEquals(MusicBrowseTab.GENRES, filtered.selectedTab)
            assertEquals(genre, filtered.selectedGenre)
            assertEquals(listOf("t-rock-1"), filtered.genreTracks.map { it.id })
            assertEquals(1, filtered.genreTracksTotal)
            assertEquals(1, filtered.currentTabItemCount)
            assertEquals(listOf(album1, album2), filtered.albums)

            viewModel.clearAlbumFilter()
            advanceUntilIdle()

            assertEquals(MusicBrowseTab.GENRES, viewModel.uiState.value.selectedTab)
            assertNull(viewModel.uiState.value.selectedGenre)
            assertTrue(
                viewModel.uiState.value.genreTracks
                    .isEmpty(),
            )
            assertEquals(listOf(genre), viewModel.uiState.value.genres)
        }

    @Test
    fun playAllOnAlbumsResolvesAlbumTracksInOrder() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()

            var started = false
            viewModel.playAll(shuffle = false) { started = true }
            advanceUntilIdle()

            assertTrue(started)
            assertEquals(0, playerController.lastStartIndex)
            assertEquals(
                listOf("t-a1-1", "t-a1-2", "t-a2-1"),
                playerController.lastQueue?.items?.map { it.id },
            )
            assertTrue(!viewModel.uiState.value.isResolvingPlayback)
        }

    @Test
    fun shuffleAllOnAlbumsQueuesSameTracksShuffled() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()

            var started = false
            viewModel.playAll(shuffle = true) { started = true }
            advanceUntilIdle()

            assertTrue(started)
            assertEquals(
                setOf("t-a1-1", "t-a1-2", "t-a2-1"),
                playerController.lastQueue
                    ?.items
                    ?.map { it.id }
                    ?.toSet(),
            )
            assertEquals(3, playerController.lastQueue?.items?.size)
        }

    @Test
    fun playAllOnSongsQueuesListedTracks() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()
            viewModel.selectTab(MusicBrowseTab.SONGS)
            advanceUntilIdle()

            viewModel.playAll(shuffle = false) {}
            advanceUntilIdle()

            assertEquals(listOf("t1"), playerController.lastQueue?.items?.map { it.id })
        }

    @Test
    fun downloadAllOnSelectedArtistEnqueuesAllTracks() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()
            viewModel.selectTab(MusicBrowseTab.ARTISTS)
            advanceUntilIdle()
            viewModel.selectArtist(artist)
            advanceUntilIdle()

            viewModel.downloadAll()
            advanceUntilIdle()

            assertEquals(listOf("t-a1-1", "t-a1-2"), downloadRepository.enqueuedTracks.map { it.id })
            assertEquals("Queued 2 tracks for download.", viewModel.uiState.value.downloadStatusMessage)
            assertTrue(!viewModel.uiState.value.isQueueingDownloads)
        }

    private class FakeDownloadRepository : DownloadRepository {
        val enqueuedTracks = mutableListOf<MusicTrack>()

        override fun observeAllDownloads(): Flow<List<DownloadedItem>> = emptyFlow()

        override fun observeDownload(itemId: String): Flow<DownloadedItem?> = emptyFlow()

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItem>> = emptyFlow()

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
        ): Result<Unit> {
            enqueuedTracks += track
            return Result.success(Unit)
        }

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

        override fun authenticatedOkHttpClient(): Nothing = throw UnsupportedOperationException()
    }

    private class FakeMusicPlayerController : MusicPlayerController {
        private val mutableState = MutableStateFlow(MusicPlaybackState())
        override val state: StateFlow<MusicPlaybackState> = mutableState

        var lastQueue: MusicQueue? = null
        var lastStartIndex: Int = -1

        override fun playQueue(
            queue: MusicQueue,
            startIndex: Int,
            autoplay: Boolean,
        ) {
            lastQueue = queue
            lastStartIndex = startIndex
            mutableState.value = mutableState.value.copy(queue = queue, currentIndex = startIndex)
        }

        override fun togglePlayPause() = Unit

        override fun next() = Unit

        override fun previous() = Unit

        override fun seekTo(positionMs: Long) = Unit

        override fun addNext(track: MusicTrack) = Unit

        override fun addToEnd(tracks: List<MusicTrack>) = Unit

        override fun removeAt(index: Int) = Unit

        override fun move(
            from: Int,
            to: Int,
        ) = Unit

        override fun toggleShuffle() = Unit

        override fun cycleRepeatMode() = Unit

        override fun sessionPlayer(): androidx.media3.common.Player = throw UnsupportedOperationException()

        override fun release() = Unit
    }

    private class FakeMusicRepository : MusicRepository {
        var lastArtistId: String? = null
        var lastGenre: String? = null
        var albumsGate: CompletableDeferred<Unit>? = null

        private val allAlbums =
            listOf(
                MusicAlbum(id = "a1", title = "Album One", artistName = "Artist One"),
                MusicAlbum(id = "a2", title = "Album Two", artistName = "Artist Two"),
            )
        private val artistAlbums = mapOf("ar1" to listOf(allAlbums[0]))
        private val genreAlbums = mapOf("Rock" to listOf(allAlbums[1]))

        private val albumDetails =
            mapOf(
                "a1" to
                    allAlbums[0].copy(
                        tracks =
                            listOf(
                                MusicTrack(id = "t-a1-1", title = "One", albumId = "a1", streamUrl = "http://localhost/audio/a1-1"),
                                MusicTrack(id = "t-a1-2", title = "Two", albumId = "a1", streamUrl = "http://localhost/audio/a1-2"),
                            ),
                    ),
                "a2" to
                    allAlbums[1].copy(
                        tracks =
                            listOf(
                                MusicTrack(id = "t-a2-1", title = "Three", albumId = "a2", streamUrl = "http://localhost/audio/a2-1"),
                            ),
                    ),
            )

        override suspend fun getAlbum(albumId: String): Result<MusicAlbum> =
            albumDetails[albumId]?.let { Result.success(it) }
                ?: Result.failure(IllegalStateException("missing"))

        override suspend fun getTrack(trackId: String): Result<MusicTrack> = Result.failure(UnsupportedOperationException())

        override suspend fun getRecentlyAddedAlbums(limit: Int): Result<List<MusicAlbum>> = Result.failure(UnsupportedOperationException())

        override suspend fun getMostPlayed(limit: Int): Result<MusicMostPlayed> = Result.failure(UnsupportedOperationException())

        override suspend fun getAlbums(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<MusicPaged<MusicAlbum>> {
            albumsGate?.await()
            lastArtistId = artistId
            lastGenre = genre
            val filtered =
                when {
                    artistId != null -> artistAlbums[artistId].orEmpty()
                    genre != null -> genreAlbums[genre].orEmpty()
                    else -> allAlbums
                }
            return Result.success(MusicPaged(filtered.drop(offset).take(limit), filtered.size))
        }

        override suspend fun getArtists(
            limit: Int,
            offset: Int,
        ): Result<MusicPaged<MusicArtist>> =
            Result.success(MusicPaged(listOf(MusicArtist(id = "ar1", name = "Artist One", albumCount = 1, trackCount = 9)), 1))

        override suspend fun getTracks(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<MusicPaged<MusicTrack>> {
            lastArtistId = artistId
            lastGenre = genre
            val items =
                if (genre != null) {
                    listOf(
                        MusicTrack(
                            id = "t-rock-1",
                            title = "Rock Song",
                            albumId = "a2",
                            artistName = "Artist Two",
                            streamUrl = "http://localhost/audio/rock-1",
                        ),
                    )
                } else {
                    listOf(
                        MusicTrack(
                            id = "t1",
                            title = "Song One",
                            albumId = "a1",
                            artistName = "Artist One",
                            streamUrl = "http://localhost/audio/1",
                        ),
                    )
                }
            return Result.success(MusicPaged(items.drop(offset).take(limit), items.size))
        }

        override suspend fun getGenres(
            limit: Int,
            offset: Int,
        ): Result<MusicPaged<MusicGenre>> =
            Result.success(MusicPaged(listOf(MusicGenre(name = "Rock", albumCount = 2, trackCount = 18)), 1))

        override suspend fun searchMusic(
            query: String,
            limit: Int,
        ): Result<MusicSearch> = Result.failure(UnsupportedOperationException())

        override suspend fun getLyrics(trackId: String): Result<ParsedLyrics?> = Result.success(null)
    }
}
