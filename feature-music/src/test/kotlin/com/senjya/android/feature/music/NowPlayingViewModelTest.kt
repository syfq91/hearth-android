package com.senjya.android.feature.music

import com.senjya.android.core.api.DetailRepository
import com.senjya.android.core.api.MusicRepository
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.LyricLine
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.ParsedLyrics
import com.senjya.android.core.player.MusicPlayerController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NowPlayingViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun track(id: String) = MusicTrack(id = id, title = id, durationMs = 1_000L, streamUrl = "http://localhost/$id")

    @Test
    fun `playAlbum queues all tracks and starts at the requested track`() =
        runTest {
            val album =
                MusicAlbum(
                    id = "album",
                    title = "Album",
                    tracks = listOf(track("a"), track("b"), track("c")),
                )
            val repo = FakeMusicRepository(Result.success(album))
            val controller = FakeMusicPlayerController()
            val vm = NowPlayingViewModel(repo, controller, FakeDetailRepository(), uiStrings = TestUiStrings)

            vm.playAlbum("album", startTrackId = "b")
            advanceUntilIdle()

            assertEquals(listOf("a", "b", "c"), controller.lastQueue?.items?.map { it.id })
            assertEquals(1, controller.lastStartIndex)
        }

    @Test
    fun `playAlbum reports an error for an empty album and does not play`() =
        runTest {
            val album = MusicAlbum(id = "album", title = "Album", tracks = emptyList())
            val controller = FakeMusicPlayerController()

            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.success(album)),
                    controller,
                    FakeDetailRepository(),
                    uiStrings = TestUiStrings,
                )
            backgroundScope.launch { vm.uiState.collect {} }
            vm.playAlbum("album")
            advanceUntilIdle()

            assertEquals(null, controller.lastQueue)
            assertEquals("This album has no playable tracks.", vm.uiState.value.errorMessage)
        }

    @Test
    fun `playAlbum surfaces repository failures`() =
        runTest {
            val controller = FakeMusicPlayerController()
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(IllegalStateException("boom"))),
                    controller,
                    FakeDetailRepository(),
                    uiStrings = TestUiStrings,
                )
            backgroundScope.launch { vm.uiState.collect {} }
            vm.playAlbum("album")
            advanceUntilIdle()

            assertEquals("boom", vm.uiState.value.errorMessage)
            assertTrue(controller.lastQueue == null)
        }

    @Test
    fun `transport commands delegate to the player controller`() =
        runTest {
            val controller = FakeMusicPlayerController()
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    FakeDetailRepository(),
                    uiStrings = TestUiStrings,
                )

            vm.togglePlayPause()
            vm.next()
            vm.previous()
            vm.seekTo(5_000L)
            vm.toggleShuffle()
            vm.cycleRepeatMode()

            assertEquals(1, controller.toggleCalls)
            assertEquals(1, controller.nextCalls)
            assertEquals(1, controller.previousCalls)
            assertEquals(5_000L, controller.lastSeek)
            assertEquals(1, controller.shuffleCalls)
            assertEquals(1, controller.repeatCalls)
        }

    @Test
    fun `uiState carries parsed lyrics for the current track and toggles visibility`() =
        runTest {
            val withLyrics = track("a").copy(lyrics = "[00:10.00]Hello\n[00:20.00]World")
            val withoutLyrics = track("b")
            val queue = MusicQueue(listOf(withLyrics, withoutLyrics))
            val controller =
                FakeMusicPlayerController().apply {
                    mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 0)
                }
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    FakeDetailRepository(),
                    uiStrings = TestUiStrings,
                )
            backgroundScope.launch { vm.uiState.collect {} }
            runCurrent()

            val synced = vm.uiState.value.lyrics as ParsedLyrics.Synced
            assertEquals(2, synced.lines.size)
            assertEquals("Hello", synced.lines[0].text)
            assertEquals(false, vm.uiState.value.showLyrics)

            vm.toggleLyrics()
            runCurrent()
            assertEquals(true, vm.uiState.value.showLyrics)

            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 1)
            runCurrent()
            assertEquals(null, vm.uiState.value.lyrics)
        }

    @Test
    fun `uiState fetches lyrics from the repository for streamed tracks`() =
        runTest {
            val fetched =
                ParsedLyrics.Synced(
                    listOf(
                        LyricLine(10_000L, "Fetched line"),
                    ),
                )
            val queue = MusicQueue(listOf(track("a"), track("b")))
            val controller = FakeMusicPlayerController()
            val lyricsGate = CompletableDeferred<Unit>()
            val repo =
                FakeMusicRepository(
                    Result.failure(Exception()),
                    lyricsByTrackId = mapOf("a" to fetched),
                ).apply { this.lyricsGate = lyricsGate }
            val vm = NowPlayingViewModel(repo, controller, FakeDetailRepository(), uiStrings = TestUiStrings)
            backgroundScope.launch { vm.uiState.collect {} }

            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 0)
            runCurrent()
            assertTrue(vm.uiState.value.isLoadingLyrics)
            lyricsGate.complete(Unit)
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isLoadingLyrics)
            assertEquals(fetched, vm.uiState.value.lyrics)
            assertEquals(false, vm.uiState.value.showLyrics)

            // A track the server has no lyrics for stays null.
            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 1)
            runCurrent()
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isLoadingLyrics)
            assertEquals(null, vm.uiState.value.lyrics)
        }

    @Test
    fun `failed lyrics fetch is retried when the track plays again`() =
        runTest {
            val fetched =
                ParsedLyrics.Synced(
                    listOf(
                        LyricLine(10_000L, "Fetched line"),
                    ),
                )
            val queue = MusicQueue(listOf(track("a"), track("b")))
            val controller = FakeMusicPlayerController()
            val repo =
                FakeMusicRepository(
                    Result.failure(Exception()),
                    lyricsByTrackId = mapOf("a" to fetched),
                ).apply { failLyrics = true }
            val vm = NowPlayingViewModel(repo, controller, FakeDetailRepository(), uiStrings = TestUiStrings)
            backgroundScope.launch { vm.uiState.collect {} }

            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 0)
            runCurrent()
            advanceUntilIdle()
            assertEquals(null, vm.uiState.value.lyrics)

            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 1)
            runCurrent()
            advanceUntilIdle()

            repo.failLyrics = false
            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 0)
            runCurrent()
            advanceUntilIdle()

            assertEquals(fetched, vm.uiState.value.lyrics)
            assertEquals(listOf("a", "b", "a"), repo.lyricsRequests)
        }

    @Test
    fun `failed favorite toggle reverts and reports an action error`() =
        runTest {
            val queue = MusicQueue(listOf(track("a")))
            val controller = FakeMusicPlayerController().apply { mutableState.value = MusicPlaybackState(queue = queue) }
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    FakeDetailRepository(failFavorite = true),
                    uiStrings = TestUiStrings,
                )
            backgroundScope.launch { vm.uiState.collect {} }
            runCurrent()

            vm.toggleFavorite()
            advanceUntilIdle()

            assertFalse(vm.uiState.value.isFavorite)
            assertEquals("offline", vm.uiState.value.actionErrorMessage)
        }

    @Test
    fun `playTrackAt restarts the queue at the given index`() =
        runTest {
            val queue = MusicQueue(listOf(track("a"), track("b"), track("c")))
            val controller = FakeMusicPlayerController().apply { mutableState.value = MusicPlaybackState(queue = queue) }
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    FakeDetailRepository(),
                    uiStrings = TestUiStrings,
                )

            vm.playTrackAt(2)

            assertEquals(queue, controller.lastQueue)
            assertEquals(2, controller.lastStartIndex)
        }

    @Test
    fun `toggleFavorite optimistically updates and persists the current track`() =
        runTest {
            val queue = MusicQueue(listOf(track("a")))
            val controller = FakeMusicPlayerController().apply { mutableState.value = MusicPlaybackState(queue = queue) }
            val details = FakeDetailRepository()
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    details,
                    uiStrings = TestUiStrings,
                )
            backgroundScope.launch { vm.uiState.collect {} }
            runCurrent()

            assertFalse(vm.uiState.value.isFavorite)

            vm.toggleFavorite()
            runCurrent()

            assertTrue(vm.uiState.value.isFavorite)
            assertEquals(listOf("a" to true), details.favorites)
        }

    private class FakeDetailRepository(
        private val failFavorite: Boolean = false,
    ) : DetailRepository {
        val favorites = mutableListOf<Pair<String, Boolean>>()

        override suspend fun getDetail(
            itemId: String,
            type: MediaItemType,
        ): Result<MediaDetail> = Result.failure(UnsupportedOperationException())

        override suspend fun getSeasonEpisodes(seasonId: String): Result<List<EpisodeInfo>> =
            Result.failure(UnsupportedOperationException())

        override suspend fun setFavorite(
            itemId: String,
            favorite: Boolean,
        ): Result<Boolean> {
            favorites += itemId to favorite
            return if (failFavorite) {
                Result.failure(IllegalStateException("offline"))
            } else {
                Result.success(favorite)
            }
        }
    }

    private class FakeMusicRepository(
        private val album: Result<MusicAlbum>,
        private val lyricsByTrackId: Map<String, ParsedLyrics?> = emptyMap(),
    ) : MusicRepository {
        var failLyrics: Boolean = false
        var lyricsGate: CompletableDeferred<Unit>? = null
        val lyricsRequests = mutableListOf<String>()

        override suspend fun getAlbum(albumId: String): Result<MusicAlbum> = album

        override suspend fun getTrack(trackId: String): Result<MusicTrack> = Result.failure(UnsupportedOperationException())

        override suspend fun getRecentlyAddedAlbums(limit: Int): Result<List<MusicAlbum>> = Result.failure(UnsupportedOperationException())

        override suspend fun getMostPlayed(limit: Int): Result<com.senjya.android.core.model.MusicMostPlayed> =
            Result.failure(UnsupportedOperationException())

        override suspend fun searchMusic(
            query: String,
            limit: Int,
        ): Result<com.senjya.android.core.model.MusicSearch> = Result.failure(UnsupportedOperationException())

        override suspend fun getLyrics(trackId: String): Result<ParsedLyrics?> {
            lyricsRequests += trackId
            lyricsGate?.await()
            return if (failLyrics) {
                Result.failure(java.io.IOException("offline"))
            } else {
                Result.success(lyricsByTrackId[trackId])
            }
        }

        override suspend fun getAlbums(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<com.senjya.android.core.model.MusicPaged<MusicAlbum>> = Result.failure(UnsupportedOperationException())

        override suspend fun getArtists(
            limit: Int,
            offset: Int,
        ): Result<com.senjya.android.core.model.MusicPaged<com.senjya.android.core.model.MusicArtist>> =
            Result.failure(UnsupportedOperationException())

        override suspend fun getTracks(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<com.senjya.android.core.model.MusicPaged<MusicTrack>> = Result.failure(UnsupportedOperationException())

        override suspend fun getGenres(
            limit: Int,
            offset: Int,
        ): Result<com.senjya.android.core.model.MusicPaged<com.senjya.android.core.model.MusicGenre>> =
            Result.failure(UnsupportedOperationException())
    }

    private class FakeMusicPlayerController : MusicPlayerController {
        val mutableState = MutableStateFlow(MusicPlaybackState())
        override val state: StateFlow<MusicPlaybackState> = mutableState

        var lastQueue: MusicQueue? = null
        var lastStartIndex: Int = -1
        var playQueueCalls = 0
        var toggleCalls = 0
        var nextCalls = 0
        var previousCalls = 0
        var lastSeek: Long? = null
        var shuffleCalls = 0
        var repeatCalls = 0

        override fun playQueue(
            queue: MusicQueue,
            startIndex: Int,
            autoplay: Boolean,
        ) {
            playQueueCalls++
            lastQueue = queue
            lastStartIndex = startIndex
            mutableState.value = mutableState.value.copy(queue = queue, currentIndex = startIndex)
        }

        override fun togglePlayPause() {
            toggleCalls++
        }

        override fun next() {
            nextCalls++
        }

        override fun previous() {
            previousCalls++
        }

        override fun seekTo(positionMs: Long) {
            lastSeek = positionMs
        }

        override fun addNext(track: MusicTrack) = Unit

        override fun addToEnd(tracks: List<MusicTrack>) = Unit

        override fun removeAt(index: Int) = Unit

        override fun move(
            from: Int,
            to: Int,
        ) = Unit

        override fun toggleShuffle() {
            shuffleCalls++
        }

        override fun cycleRepeatMode() {
            repeatCalls++
        }

        override fun sessionPlayer(): androidx.media3.common.Player = throw UnsupportedOperationException()

        override fun release() = Unit
    }
}
