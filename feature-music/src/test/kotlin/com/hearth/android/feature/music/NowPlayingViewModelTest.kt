package com.hearth.android.feature.music

import com.hearth.android.core.api.DetailRepository
import com.hearth.android.core.api.MusicRepository
import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.LyricLine
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.ParsedLyrics
import com.hearth.android.core.model.PlaybackProgressState
import com.hearth.android.core.player.MusicPlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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

            val vm = NowPlayingViewModel(repo, controller, FakePlaybackRepository(), FakeDetailRepository())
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
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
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
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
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
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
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
    fun `playing reports progress periodically and on pause`() =
        runTest {
            val queue = MusicQueue(listOf(track("a")))
            val controller = FakeMusicPlayerController()
            val repo = FakePlaybackRepository()
            val vm = NowPlayingViewModel(FakeMusicRepository(Result.failure(Exception())), controller, repo, FakeDetailRepository())
            backgroundScope.launch { vm.uiState.collect {} }

            controller.mutableState.value =
                MusicPlaybackState(queue = queue, currentIndex = 0, isPlaying = true, positionMs = 1_000L)
            runCurrent()

            assertTrue(repo.reports.any { it.first == "a" && it.third == PlaybackProgressState.PLAYING })

            advanceTimeBy(10_000L)
            runCurrent()
            val periodic = repo.reports.count { it.first == "a" && it.third == PlaybackProgressState.PLAYING }
            assertTrue(periodic >= 2)

            controller.mutableState.value =
                controller.mutableState.value.copy(isPlaying = false, positionMs = 5_000L)
            runCurrent()
            assertTrue(repo.reports.any { it.first == "a" && it.third == PlaybackProgressState.PAUSED })
        }

    @Test
    fun `decoder error retries the current track once with its transcode stream`() =
        runTest {
            val transcodeUrl = "http://localhost/a/transcode?format=aac&bitrate=192"
            val failing =
                track("a").copy(transcodeStreamUrl = transcodeUrl)
            val queue = MusicQueue(listOf(failing, track("b")))
            val controller = FakeMusicPlayerController()
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
                )
            backgroundScope.launch { vm.uiState.collect {} }

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = queue,
                    currentIndex = 0,
                    positionMs = 5_000L,
                    errorMessage = "decoder failed",
                    isDecoderError = true,
                )
            runCurrent()

            assertEquals(1, controller.playQueueCalls)
            assertEquals(
                transcodeUrl,
                controller.lastQueue
                    ?.items
                    ?.firstOrNull()
                    ?.streamUrl,
            )
            assertEquals(
                "b",
                controller.lastQueue
                    ?.items
                    ?.getOrNull(1)
                    ?.id,
            )
            assertEquals(0, controller.lastStartIndex)
            assertEquals(5_000L, controller.lastSeek)

            // A decoder error on the transcoded stream must not loop a retry.
            controller.mutableState.value =
                controller.mutableState.value.copy(isDecoderError = true)
            runCurrent()

            assertEquals(1, controller.playQueueCalls)
        }

    @Test
    fun `decoder error on a local file track is not retried`() =
        runTest {
            val local =
                track("a").copy(
                    streamUrl = "file:///music/a.flac",
                    transcodeStreamUrl = "http://localhost/a/transcode?format=aac&bitrate=192",
                )
            val controller = FakeMusicPlayerController()
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
                )
            backgroundScope.launch { vm.uiState.collect {} }

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(local)),
                    currentIndex = 0,
                    isDecoderError = true,
                )
            runCurrent()

            assertEquals(0, controller.playQueueCalls)
        }

    @Test
    fun `decoder error without a transcode stream is not retried`() =
        runTest {
            val controller = FakeMusicPlayerController()
            val vm =
                NowPlayingViewModel(
                    FakeMusicRepository(Result.failure(Exception())),
                    controller,
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
                )
            backgroundScope.launch { vm.uiState.collect {} }

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(track("a"))),
                    currentIndex = 0,
                    isDecoderError = true,
                )
            runCurrent()

            assertEquals(0, controller.playQueueCalls)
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
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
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
            val repo =
                FakeMusicRepository(
                    Result.failure(Exception()),
                    lyricsByTrackId = mapOf("a" to fetched),
                )
            val vm = NowPlayingViewModel(repo, controller, FakePlaybackRepository(), FakeDetailRepository())
            backgroundScope.launch { vm.uiState.collect {} }

            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 0)
            runCurrent()
            advanceUntilIdle()

            assertEquals(fetched, vm.uiState.value.lyrics)
            assertEquals(false, vm.uiState.value.showLyrics)

            // A track the server has no lyrics for stays null.
            controller.mutableState.value = MusicPlaybackState(queue = queue, currentIndex = 1)
            runCurrent()
            advanceUntilIdle()
            assertEquals(null, vm.uiState.value.lyrics)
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
                    FakePlaybackRepository(),
                    FakeDetailRepository(),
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
                    FakePlaybackRepository(),
                    details,
                )
            backgroundScope.launch { vm.uiState.collect {} }
            runCurrent()

            assertFalse(vm.uiState.value.isFavorite)

            vm.toggleFavorite()
            runCurrent()

            assertTrue(vm.uiState.value.isFavorite)
            assertEquals(listOf("a" to true), details.favorites)
        }

    private class FakeDetailRepository : DetailRepository {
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
            return Result.success(favorite)
        }
    }

    private class FakeMusicRepository(
        private val album: Result<MusicAlbum>,
        private val lyricsByTrackId: Map<String, ParsedLyrics?> = emptyMap(),
    ) : MusicRepository {
        override suspend fun getAlbum(albumId: String): Result<MusicAlbum> = album

        override suspend fun getTrack(trackId: String): Result<MusicTrack> = Result.failure(UnsupportedOperationException())

        override suspend fun getLyrics(trackId: String): Result<ParsedLyrics?> = Result.success(lyricsByTrackId[trackId])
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

    private class FakePlaybackRepository : PlaybackRepository {
        val reports = mutableListOf<Triple<String, Long, PlaybackProgressState>>()

        override suspend fun getDirectPlayStream(itemId: String) =
            Result.failure<com.hearth.android.core.api.DirectPlayStream>(
                UnsupportedOperationException(),
            )

        override suspend fun negotiatePlayback(
            itemId: String,
            quality: com.hearth.android.core.model.PlaybackQuality,
            audioTrackIndex: Int?,
            subtitleTrackIndex: Int?,
            subtitleId: String?,
            startPositionMs: Long,
            forceBurnInSubtitles: Boolean,
            maxBitrateOverride: Int?,
        ) = com.hearth.android.core.model.PlaybackNegotiationResult
            .Error("n/a")

        override suspend fun seekHlsSession(
            sessionId: String,
            positionSeconds: Double,
        ) = Unit

        override suspend fun stopHlsSession(sessionId: String) = Unit

        override suspend fun reportProgress(
            itemId: String,
            positionMs: Long,
            durationMs: Long?,
            state: PlaybackProgressState,
        ): Result<Boolean> {
            reports += Triple(itemId, positionMs, state)
            return Result.success(true)
        }
    }
}
