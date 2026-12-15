package com.hearth.android.feature.music

import com.hearth.android.core.api.MusicRepository
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicArtist
import com.hearth.android.core.model.MusicGenre
import com.hearth.android.core.model.MusicMostPlayed
import com.hearth.android.core.model.MusicPaged
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicSearch
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.ParsedLyrics
import com.hearth.android.core.player.MusicPlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
    private lateinit var viewModel: MusicBrowseViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeMusicRepository()
        playerController = FakeMusicPlayerController()
        viewModel = MusicBrowseViewModel(repository, playerController)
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
    fun selectArtistFiltersAlbumsAndClearRestores() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()

            viewModel.selectArtist(artist)
            advanceUntilIdle()

            assertEquals("ar1", repository.lastArtistId)
            assertNull(repository.lastGenre)
            val filtered = viewModel.uiState.value
            assertEquals(MusicBrowseTab.ALBUMS, filtered.selectedTab)
            assertEquals("ar1", filtered.artistFilterId)
            assertEquals(listOf(album1), filtered.albums)

            viewModel.clearAlbumFilter()
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.artistFilterId)
            assertEquals(listOf(album1, album2), viewModel.uiState.value.albums)
        }

    @Test
    fun selectGenreFiltersAlbums() =
        runTest(dispatcher) {
            viewModel.openLibrary(Library("lib1", "Music", LibraryType.MUSIC))
            advanceUntilIdle()

            viewModel.selectGenre(genre)
            advanceUntilIdle()

            assertEquals("Rock", repository.lastGenre)
            assertNull(repository.lastArtistId)
            assertEquals("Rock", viewModel.uiState.value.genreFilter)
            assertEquals(listOf(album2), viewModel.uiState.value.albums)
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
        ): Result<MusicPaged<MusicTrack>> =
            Result.success(
                MusicPaged(
                    listOf(
                        MusicTrack(
                            id = "t1",
                            title = "Song One",
                            albumId = "a1",
                            artistName = "Artist One",
                            streamUrl = "http://localhost/audio/1",
                        ),
                    ),
                    1,
                ),
            )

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
