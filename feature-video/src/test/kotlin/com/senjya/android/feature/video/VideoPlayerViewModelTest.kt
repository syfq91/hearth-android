package com.senjya.android.feature.video

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import com.senjya.android.core.api.InMemoryPlaybackPreferencesStore
import com.senjya.android.core.api.PlaybackPreferences
import com.senjya.android.core.api.PlaybackRepository
import com.senjya.android.core.api.TestUiStrings
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.AutoPlayNextMode
import com.senjya.android.core.model.ChapterInfo
import com.senjya.android.core.model.EpisodeQueue
import com.senjya.android.core.model.NextEpisodeInfo
import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackNegotiationResult
import com.senjya.android.core.model.PlaybackProgressState
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.PlaybackSession
import com.senjya.android.core.model.PlaybackTrackSelection
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.player.SenjyaPlayerFactory
import com.senjya.android.core.player.SenjyaPlayerHolder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class VideoPlayerViewModelTest {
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
    fun `openItem negotiates session and releasePlayer clears holder`() =
        runTest {
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult =
                        PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                            ),
                        )

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }
            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            vm.openItem("item-1", "Spirited Away")
            advanceUntilIdle()

            assertEquals("item-1", holder.state.value.itemId)
            assertEquals("Spirited Away", holder.state.value.title)

            vm.releasePlayer()
            assertNull(holder.currentPlayerOrNull())
        }

    @Test
    fun `track selection applies saved preferences and persists updates`() =
        runTest {
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val prefsStore =
                InMemoryPlaybackPreferencesStore().apply {
                    saveAudioLanguage("jpn")
                    saveSubtitlePreference(language = "eng", enabled = true)
                }
            val audioTracks =
                listOf(
                    AudioTrackOption(index = 0, codec = "aac", language = "eng", title = "English"),
                    AudioTrackOption(index = 1, codec = "aac", language = "jpn", title = "Japanese"),
                )
            val subTracks =
                listOf(
                    SubtitleTrackOption(
                        id = "sub-0",
                        streamIndex = 2,
                        label = "English",
                        language = "eng",
                        format = "ass",
                        isExternal = false,
                    ),
                )
            var negotiatedAudioIndices = mutableListOf<Int?>()
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        negotiatedAudioIndices += audioTrackIndex
                        return PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.TRANSCODE_HLS,
                                streamUrl = "http://192.168.0.100:8009/api/v1/hls/s1/master.m3u8",
                                sessionId = "s1",
                                audioTracks = audioTracks,
                                subtitleTracks = subTracks,
                            ),
                        )
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }

            val vm = VideoPlayerViewModel(holder, repo, prefsStore, ioDispatcher = Dispatchers.Unconfined, uiStrings = TestUiStrings)
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("item-1", "Spirited Away")
            advanceUntilIdle()

            assertEquals(1, vm.uiState.value.selectedAudioIndex)
            assertEquals("sub-0", vm.uiState.value.selectedSubtitleId)

            vm.selectAudioTrack(audioTracks[0])
            advanceUntilIdle()
            assertEquals(0, vm.uiState.value.selectedAudioIndex)
            assertEquals("eng", prefsStore.get().preferredAudioLanguage)
            assertTrue(negotiatedAudioIndices.contains(0))

            vm.selectSubtitleTrack(null)
            advanceUntilIdle()
            assertNull(vm.uiState.value.selectedSubtitleId)
            assertFalse(prefsStore.get().subtitlesEnabled)

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `openItem applies initialTrackSelection including explicit subtitles off`() =
        runTest {
            val audioTracks =
                listOf(
                    AudioTrackOption(index = 0, codec = "aac", language = "eng"),
                    AudioTrackOption(index = 1, codec = "aac", language = "jpn"),
                )
            val subTracks =
                listOf(
                    SubtitleTrackOption("sub-0", 2, "English", "eng", "ass", isExternal = false),
                    SubtitleTrackOption("sub-1", 3, "Japanese", "jpn", "ass", isExternal = false),
                )
            val prefsStore =
                InMemoryPlaybackPreferencesStore().apply {
                    saveAudioLanguage("jpn")
                    saveSubtitlePreference(language = "eng", enabled = true)
                }
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val negotiatedArgs = mutableListOf<Triple<Int?, Int?, String?>>()
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        negotiatedArgs += Triple(audioTrackIndex, subtitleTrackIndex, subtitleId)
                        return PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.TRANSCODE_HLS,
                                streamUrl = "http://192.168.0.100:8009/api/v1/hls/s1/master.m3u8",
                                sessionId = "s1",
                                audioTracks = audioTracks,
                                subtitleTracks = subTracks,
                            ),
                        )
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }

            val vm = VideoPlayerViewModel(holder, repo, prefsStore, ioDispatcher = Dispatchers.Unconfined, uiStrings = TestUiStrings)
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem(
                itemId = "item-1",
                title = "Spirited Away",
                initialTrackSelection =
                    PlaybackTrackSelection(
                        audioTrackIndex = 0,
                        subtitleTrackId = "sub-1",
                        subtitleStreamIndex = 3,
                    ),
            )
            advanceUntilIdle()

            assertEquals(Triple(0, 3, "sub-1"), negotiatedArgs.last())
            assertEquals(0, vm.uiState.value.selectedAudioIndex)
            assertEquals("sub-1", vm.uiState.value.selectedSubtitleId)

            vm.releasePlayer()
            vm.openItem(
                itemId = "item-2",
                title = "Princess Mononoke",
                initialTrackSelection =
                    PlaybackTrackSelection(
                        audioTrackIndex = 0,
                        subtitlesDisabled = true,
                    ),
            )
            advanceUntilIdle()

            assertEquals(Triple(0, null, null), negotiatedArgs.last())
            assertNull(vm.uiState.value.selectedSubtitleId)

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `openItem resumes from saved position and releasePlayer reports stopped progress`() =
        runTest {
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val negotiatedStartPositions = mutableListOf<Long>()
            val reportedStates = mutableListOf<Pair<Long, PlaybackProgressState>>()
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        negotiatedStartPositions += startPositionMs
                        return PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                            ),
                        )
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit

                    override suspend fun getSavedPositionMs(itemId: String): Long = 123_456L

                    override suspend fun reportProgress(
                        itemId: String,
                        positionMs: Long,
                        durationMs: Long?,
                        state: PlaybackProgressState,
                    ): Result<Boolean> {
                        reportedStates += positionMs to state
                        return Result.success(false)
                    }
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            vm.openItem("item-1", "Spirited Away")
            advanceUntilIdle()

            assertEquals(listOf(123_456L), negotiatedStartPositions)
            assertEquals(123_456L, holder.state.value.positionMs)

            vm.releasePlayer()
            advanceUntilIdle()

            assertTrue(reportedStates.any { it.second == PlaybackProgressState.STOPPED })
        }

    @Test
    fun `episode completion marks watched, offers next episode, and playNextEpisode starts next`() =
        runTest {
            var capturedListener: Player.Listener? = null
            val capturingPlayer =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "addListener" -> {
                            capturedListener = args?.firstOrNull() as? Player.Listener
                            Unit
                        }
                        "isPlaying" -> false
                        "getDuration" -> 1_400_000L
                        "getCurrentPosition" -> 1_400_000L
                        "getPlaybackState" -> Player.STATE_IDLE
                        "getPlayWhenReady" -> false
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "CapturingFakePlayer"
                        else -> Unit
                    }
                } as Player

            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = capturingPlayer
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val markedWatched = mutableListOf<String>()
            val openedItems = mutableListOf<String>()
            val nextEp =
                NextEpisodeInfo(
                    episodeId = "ep-2",
                    seriesId = "series-1",
                    title = "Episode Two",
                    seriesTitle = "Frieren",
                    seasonNumber = 1,
                    episodeNumber = 2,
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        openedItems += itemId
                        return PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                            ),
                        )
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit

                    override suspend fun getNextEpisodeForItem(itemId: String): NextEpisodeInfo? = if (itemId == "ep-1") nextEp else null

                    override suspend fun markWatched(
                        itemId: String,
                        watched: Boolean,
                    ): Result<Boolean> {
                        if (watched) markedWatched += itemId
                        return Result.success(watched)
                    }
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("ep-1", "Episode One")
            advanceUntilIdle()

            capturedListener?.onPlaybackStateChanged(Player.STATE_ENDED)
            advanceUntilIdle()

            assertEquals(listOf("ep-1"), markedWatched)
            assertEquals(nextEp, vm.uiState.value.nextEpisode)
            assertFalse(vm.uiState.value.playbackCompleted)

            vm.playNextEpisode()
            advanceUntilIdle()

            assertEquals(listOf("ep-1", "ep-2"), openedItems)
            assertNull(vm.uiState.value.nextEpisode)
            assertFalse(vm.uiState.value.playbackCompleted)

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `dismissing next episode closes player when video ends`() =
        runTest {
            var capturedListener: Player.Listener? = null
            val capturingPlayer =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "addListener" -> {
                            capturedListener = args?.firstOrNull() as? Player.Listener
                            Unit
                        }
                        "isPlaying" -> false
                        "getDuration" -> 1_400_000L
                        "getCurrentPosition" -> 1_400_000L
                        "getPlaybackState" -> Player.STATE_IDLE
                        "getPlayWhenReady" -> false
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "DismissNextEpisodeFakePlayer"
                        else -> Unit
                    }
                } as Player

            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = capturingPlayer
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val nextEp =
                NextEpisodeInfo(
                    episodeId = "ep-2",
                    seriesId = "series-1",
                    title = "Episode Two",
                    seriesTitle = "Frieren",
                    seasonNumber = 1,
                    episodeNumber = 2,
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult =
                        PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                            ),
                        )

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit

                    override suspend fun getNextEpisodeForItem(itemId: String): NextEpisodeInfo? = nextEp

                    override suspend fun getAutoPlayNextMode(): AutoPlayNextMode = AutoPlayNextMode.YES
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("ep-1", "Episode One")
            advanceUntilIdle()
            vm.dismissNextEpisode()

            capturedListener?.onPlaybackStateChanged(Player.STATE_ENDED)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.playbackCompleted)

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `playback completion without next episode sets playbackCompleted`() =
        runTest {
            var capturedListener: Player.Listener? = null
            val capturingPlayer =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "addListener" -> {
                            capturedListener = args?.firstOrNull() as? Player.Listener
                            Unit
                        }
                        "isPlaying" -> false
                        "getDuration" -> 600_000L
                        "getCurrentPosition" -> 600_000L
                        "getPlaybackState" -> Player.STATE_IDLE
                        "getPlayWhenReady" -> false
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "EndedFakePlayer"
                        else -> Unit
                    }
                } as Player

            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = capturingPlayer
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult =
                        PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                            ),
                        )

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("movie-1", "Movie")
            advanceUntilIdle()

            capturedListener?.onPlaybackStateChanged(Player.STATE_ENDED)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.playbackCompleted)

            vm.releasePlayer()
            advanceUntilIdle()
            assertFalse(vm.uiState.value.playbackCompleted)

            collectJob.cancel()
        }

    @Test
    fun `playback completion with auto play disabled sets playbackCompleted`() =
        runTest {
            var capturedListener: Player.Listener? = null
            val capturingPlayer =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "addListener" -> {
                            capturedListener = args?.firstOrNull() as? Player.Listener
                            Unit
                        }
                        "isPlaying" -> false
                        "getDuration" -> 1_400_000L
                        "getCurrentPosition" -> 1_400_000L
                        "getPlaybackState" -> Player.STATE_IDLE
                        "getPlayWhenReady" -> false
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "AutoPlayOffFakePlayer"
                        else -> Unit
                    }
                } as Player

            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = capturingPlayer
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val nextEp =
                NextEpisodeInfo(
                    episodeId = "ep-2",
                    seriesId = "series-1",
                    title = "Episode Two",
                    seriesTitle = "Frieren",
                    seasonNumber = 1,
                    episodeNumber = 2,
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult =
                        PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-1",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                            ),
                        )

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit

                    override suspend fun getNextEpisodeForItem(itemId: String): NextEpisodeInfo? = nextEp

                    override suspend fun getAutoPlayNextMode(): AutoPlayNextMode = AutoPlayNextMode.NO
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("ep-1", "Episode One")
            advanceUntilIdle()
            assertFalse(vm.uiState.value.playbackCompleted)

            capturedListener?.onPlaybackStateChanged(Player.STATE_ENDED)
            advanceUntilIdle()

            assertTrue(vm.uiState.value.playbackCompleted)

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `chapter skip and credits skip seek to expected positions`() =
        runTest {
            val seekPositions = mutableListOf<Long>()
            var currentPosition = 0L
            val player =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "isPlaying" -> false
                        "getDuration" -> 120_000L
                        "getCurrentPosition" -> currentPosition
                        "getPlaybackState" -> Player.STATE_READY
                        "getPlayWhenReady" -> true
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "seekTo" -> {
                            val pos = (args?.lastOrNull() as? Long) ?: 0L
                            currentPosition = pos
                            seekPositions += pos
                            Unit
                        }
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "ChapterFakePlayer"
                        else -> Unit
                    }
                } as Player

            val testDispatcher = UnconfinedTestDispatcher(testScheduler)
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = player
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val chapters =
                listOf(
                    ChapterInfo(startMs = 0L, endMs = 30_000L, title = "Intro"),
                    ChapterInfo(startMs = 30_000L, endMs = 90_000L, title = "Part 1"),
                    ChapterInfo(startMs = 90_000L, endMs = 120_000L, title = "End Credits", isCredits = true),
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ) = PlaybackNegotiationResult.Success(
                        PlaybackSession(
                            itemId = itemId,
                            fileId = "file-1",
                            mode = PlaybackMode.DIRECT_PLAY,
                            streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                            durationMs = 120_000L,
                            chapters = chapters,
                        ),
                    )

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("item-ch", "Movie")
            advanceUntilIdle()

            // Start at 0ms -> skip next goes to 30_000L
            vm.skipToNextChapter()
            assertEquals(30_000L, seekPositions.last())

            // Within 3s of chapter start (31s) -> skip prev goes to 0L
            vm.seekTo(31_000L)
            vm.skipToPreviousChapter()
            assertEquals(0L, seekPositions.last())

            // More than 3s into chapter 2 (40s) -> skip prev restarts chapter 2 (30_000L)
            vm.seekTo(40_000L)
            vm.skipToPreviousChapter()
            assertEquals(30_000L, seekPositions.last())

            // Enter credits at 95s -> activeCreditsChapter is non-null, skipCredits seeks to 120_000L
            vm.seekTo(95_000L)
            advanceUntilIdle()
            val activeCredits = vm.uiState.value.activeCreditsChapter()
            assertEquals("End Credits", activeCredits?.title)

            vm.dismissCreditsSkip()
            advanceUntilIdle()
            assertNull(vm.uiState.value.activeCreditsChapter())

            vm.skipCredits()
            assertEquals(120_000L, seekPositions.last())

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `episode queue exposes previous and next, and autoPlayNext YES advances once on end`() =
        runTest {
            var capturedListener: Player.Listener? = null
            val player =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "addListener" -> {
                            capturedListener = args?.firstOrNull() as? Player.Listener
                            Unit
                        }
                        "isPlaying" -> false
                        "getDuration" -> 60_000L
                        "getCurrentPosition" -> 0L
                        "getPlaybackState" -> Player.STATE_READY
                        "getPlayWhenReady" -> true
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "QueueFakePlayer"
                        else -> Unit
                    }
                } as Player

            val testDispatcher = UnconfinedTestDispatcher(testScheduler)
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = player
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val openedItems = mutableListOf<String>()
            val ep1 = NextEpisodeInfo("ep-1", "s1", "Ep 1", "Series", 1, 1)
            val ep2 = NextEpisodeInfo("ep-2", "s1", "Ep 2", "Series", 1, 2)
            val ep3 = NextEpisodeInfo("ep-3", "s1", "Ep 3", "Series", 1, 3)

            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        openedItems += itemId
                        return PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-$itemId",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-$itemId",
                            ),
                        )
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit

                    override suspend fun getAutoPlayNextMode() = AutoPlayNextMode.YES

                    override suspend fun getEpisodeQueueForItem(itemId: String): EpisodeQueue =
                        when (itemId) {
                            "ep-2" -> EpisodeQueue(previous = ep1, next = ep3)
                            "ep-3" -> EpisodeQueue(previous = ep2, next = null)
                            else -> EpisodeQueue(previous = null, next = ep2)
                        }
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("ep-2", "Ep 2")
            advanceUntilIdle()

            assertEquals(ep1, vm.uiState.value.previousEpisode)
            assertEquals(ep3, vm.uiState.value.nextEpisode)
            assertEquals(AutoPlayNextMode.YES, vm.uiState.value.autoPlayNextMode)

            // Playback ends -> auto-advances to ep-3 once
            capturedListener?.onPlaybackStateChanged(Player.STATE_ENDED)
            advanceUntilIdle()
            assertEquals(listOf("ep-2", "ep-3"), openedItems)

            // Play previous -> goes back to ep-2
            vm.playPreviousEpisode()
            advanceUntilIdle()
            assertEquals(listOf("ep-2", "ep-3", "ep-2"), openedItems)

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `decoder error on direct play renegotiates as HD transcode once`() =
        runTest {
            var capturedListener: Player.Listener? = null
            val player =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "addListener" -> {
                            capturedListener = args?.firstOrNull() as? Player.Listener
                            Unit
                        }
                        "isPlaying" -> false
                        "getDuration" -> 0L
                        "getCurrentPosition" -> 0L
                        "getPlaybackState" -> Player.STATE_IDLE
                        "getPlayWhenReady" -> false
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "DecoderFallbackFakePlayer"
                        else -> Unit
                    }
                } as Player

            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = player
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val negotiatedQualities = mutableListOf<PlaybackQuality>()
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        negotiatedQualities += quality
                        return if (quality == PlaybackQuality.HD) {
                            PlaybackNegotiationResult.Success(
                                PlaybackSession(
                                    itemId = itemId,
                                    fileId = "file-1",
                                    mode = PlaybackMode.TRANSCODE_HLS,
                                    streamUrl = "http://192.168.0.100:8009/api/v1/hls/s1/master.m3u8",
                                    sessionId = "s1",
                                ),
                            )
                        } else {
                            PlaybackNegotiationResult.Success(
                                PlaybackSession(
                                    itemId = itemId,
                                    fileId = "file-1",
                                    mode = PlaybackMode.DIRECT_PLAY,
                                    streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                                ),
                            )
                        }
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }

            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("item-1", "Episode 22")
            advanceUntilIdle()
            assertEquals(listOf(PlaybackQuality.AUTO), negotiatedQualities)
            assertEquals(
                PlaybackMode.DIRECT_PLAY,
                vm.uiState.value.session
                    ?.mode,
            )

            capturedListener?.onPlayerError(decoderError())
            advanceUntilIdle()

            assertEquals(listOf(PlaybackQuality.AUTO, PlaybackQuality.HD), negotiatedQualities)
            assertEquals(PlaybackQuality.HD, vm.uiState.value.quality)
            assertEquals(
                PlaybackMode.TRANSCODE_HLS,
                vm.uiState.value.session
                    ?.mode,
            )

            capturedListener?.onPlayerError(decoderError())
            advanceUntilIdle()
            assertEquals(2, negotiatedQualities.size)

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `discovered container tracks merge into downloaded session and auto-select`() {
        val discovered =
            listOf(
                SubtitleTrackOption(
                    id = "container:3",
                    label = "English",
                    language = "eng",
                    format = "ass",
                    isExternal = false,
                ),
                SubtitleTrackOption(
                    id = "container:2",
                    label = "Spanish",
                    language = "spa",
                    format = "srt",
                    isExternal = false,
                ),
            )
        val session =
            PlaybackSession(
                itemId = "item-1",
                fileId = "file-1",
                mode = PlaybackMode.DIRECT_PLAY,
                streamUrl = "file:///tmp/opencode/item-1.bin",
            )

        val merged =
            mergeDiscoveredSubtitles(
                session = session,
                discovered = discovered,
                selectedSubtitleId = null,
                prefs = PlaybackPreferences(),
            )
        assertEquals(discovered, merged?.first?.subtitleTracks)
        assertEquals("container:3", merged?.second?.id)

        val prefLangSession =
            mergeDiscoveredSubtitles(
                session = session,
                discovered = discovered,
                selectedSubtitleId = null,
                prefs = PlaybackPreferences(preferredSubtitleLanguage = "spa"),
            )
        assertEquals("container:2", prefLangSession?.second?.id)

        val noMatch =
            mergeDiscoveredSubtitles(
                session = session,
                discovered = discovered,
                selectedSubtitleId = null,
                prefs = PlaybackPreferences(preferredSubtitleLanguage = "jpn"),
            )
        assertEquals(discovered, noMatch?.first?.subtitleTracks)
        assertNull(noMatch?.second)

        val streaming =
            mergeDiscoveredSubtitles(
                session = session.copy(streamUrl = "http://192.168.0.100:8009/stream/file-1.mkv"),
                discovered = discovered,
                selectedSubtitleId = null,
                prefs = PlaybackPreferences(),
            )
        assertNull(streaming)

        val alreadyKnown =
            mergeDiscoveredSubtitles(
                session = session.copy(subtitleTracks = discovered),
                discovered = discovered,
                selectedSubtitleId = null,
                prefs = PlaybackPreferences(),
            )
        assertNull(alreadyKnown)
    }

    @Test
    fun `decoder fallback renegotiation preserves selected subtitle`() =
        runTest {
            var capturedListener: Player.Listener? = null
            val player =
                Proxy.newProxyInstance(
                    Player::class.java.classLoader,
                    arrayOf(Player::class.java),
                ) { _, method, args ->
                    when (method.name) {
                        "addListener" -> {
                            capturedListener = args?.firstOrNull() as? Player.Listener
                            Unit
                        }
                        "isPlaying" -> false
                        "getDuration" -> 0L
                        "getCurrentPosition" -> 0L
                        "getPlaybackState" -> Player.STATE_IDLE
                        "getPlayWhenReady" -> false
                        "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                        "getCurrentTracks" -> androidx.media3.common.Tracks.EMPTY
                        "hashCode" -> 0
                        "equals" -> false
                        "toString" -> "DecoderSubtitleFakePlayer"
                        else -> Unit
                    }
                } as Player
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = player
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val prefsStore =
                InMemoryPlaybackPreferencesStore().apply {
                    saveSubtitlePreference(language = "eng", enabled = true)
                }
            val subTracks =
                listOf(
                    SubtitleTrackOption(
                        id = "emb:2",
                        streamIndex = 2,
                        label = "English subs",
                        language = "eng",
                        format = "ass",
                        isExternal = false,
                        url = null,
                    ),
                )
            val negotiatedSubtitleIndices = mutableListOf<Int?>()
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        negotiatedSubtitleIndices += subtitleTrackIndex
                        return if (quality == PlaybackQuality.HD) {
                            PlaybackNegotiationResult.Success(
                                PlaybackSession(
                                    itemId = itemId,
                                    fileId = "file-1",
                                    mode = PlaybackMode.TRANSCODE_HLS,
                                    streamUrl = "http://192.168.0.100:8009/api/v1/hls/s1/master.m3u8",
                                    sessionId = "s1",
                                    subtitleTracks = subTracks,
                                ),
                            )
                        } else {
                            PlaybackNegotiationResult.Success(
                                PlaybackSession(
                                    itemId = itemId,
                                    fileId = "file-1",
                                    mode = PlaybackMode.DIRECT_PLAY,
                                    streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-1",
                                    subtitleTracks = subTracks,
                                ),
                            )
                        }
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }
            val vm = VideoPlayerViewModel(holder, repo, prefsStore, ioDispatcher = Dispatchers.Unconfined, uiStrings = TestUiStrings)
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("item-1", "Episode 22")
            advanceUntilIdle()
            capturedListener?.onPlayerError(decoderError())
            advanceUntilIdle()

            assertEquals(listOf(null, 2), negotiatedSubtitleIndices)
            assertEquals(
                PlaybackMode.TRANSCODE_HLS,
                vm.uiState.value.session
                    ?.mode,
            )

            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `late negotiation for a previous item is ignored`() =
        runTest {
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val aGate = CompletableDeferred<PlaybackNegotiationResult>()
            val bGate = CompletableDeferred<PlaybackNegotiationResult>()
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        val result = if (itemId == "item-a") aGate.await() else bGate.await()
                        return result
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit
                }

            fun session(itemId: String) =
                PlaybackNegotiationResult.Success(
                    PlaybackSession(
                        itemId = itemId,
                        fileId = "file-$itemId",
                        mode = PlaybackMode.DIRECT_PLAY,
                        streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-$itemId",
                    ),
                )
            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("item-a", "Movie A")
            runCurrent()
            vm.openItem("item-b", "Movie B")
            runCurrent()

            bGate.complete(session("item-b"))
            runCurrent()
            aGate.complete(session("item-a"))
            advanceUntilIdle()

            assertEquals("item-b", holder.state.value.itemId)
            assertEquals("Movie B", holder.state.value.title)
            val shownSession = vm.uiState.value.session
            assertEquals("item-b", shownSession?.itemId)
            assertFalse(vm.uiState.value.isResolvingStream)
            collectJob.cancel()
            vm.releasePlayer()
        }

    @Test
    fun `playPreviousEpisode resumes from its saved position`() =
        runTest {
            val holder =
                SenjyaPlayerHolder(
                    playerFactory =
                        object : SenjyaPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val negotiatedStartPositions = mutableListOf<Long>()
            val prev = NextEpisodeInfo(episodeId = "ep-1", seriesId = "series-1", title = "Episode 1")
            val repo =
                object : PlaybackRepository {
                    override suspend fun negotiatePlayback(
                        itemId: String,
                        quality: PlaybackQuality,
                        audioTrackIndex: Int?,
                        subtitleTrackIndex: Int?,
                        subtitleId: String?,
                        startPositionMs: Long,
                        forceBurnInSubtitles: Boolean,
                        maxBitrateOverride: Int?,
                    ): PlaybackNegotiationResult {
                        negotiatedStartPositions += startPositionMs
                        return PlaybackNegotiationResult.Success(
                            PlaybackSession(
                                itemId = itemId,
                                fileId = "file-$itemId",
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = "http://192.168.0.100:8009/api/v1/stream/file-$itemId",
                            ),
                        )
                    }

                    override suspend fun seekHlsSession(
                        sessionId: String,
                        positionSeconds: Double,
                    ) = Unit

                    override suspend fun stopHlsSession(sessionId: String) = Unit

                    override suspend fun getEpisodeQueueForItem(itemId: String): EpisodeQueue = EpisodeQueue(previous = prev)

                    override suspend fun getSavedPositionMs(itemId: String): Long = if (itemId == "ep-1") 25_000L else 0L
                }
            val vm =
                VideoPlayerViewModel(
                    holder,
                    repo,
                    InMemoryPlaybackPreferencesStore(),
                    ioDispatcher = Dispatchers.Unconfined,
                    uiStrings = TestUiStrings,
                )
            vm.openItem("ep-2", "Episode 2")
            advanceUntilIdle()

            vm.playPreviousEpisode()
            advanceUntilIdle()

            assertEquals("ep-1", holder.state.value.itemId)
            assertEquals(listOf(0L, 25_000L), negotiatedStartPositions)
            vm.releasePlayer()
        }

    private fun decoderError(): PlaybackException {
        // PlaybackException's constructor reads android.os.SystemClock, which
        // is not mocked in host unit tests. Allocate without it and set the
        // message directly; the NO_EXCEEDS_CAPABILITIES marker is what the
        // decoder-error classifier keys on.
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val unsafeField = unsafeClass.getDeclaredField("theUnsafe")
        unsafeField.isAccessible = true
        val unsafe = unsafeField.get(null)
        val error =
            unsafeClass
                .getMethod("allocateInstance", Class::class.java)
                .invoke(unsafe, PlaybackException::class.java) as PlaybackException
        val messageField = Throwable::class.java.getDeclaredField("detailMessage")
        val messageOffset =
            unsafeClass
                .getMethod("objectFieldOffset", java.lang.reflect.Field::class.java)
                .invoke(unsafe, messageField) as Long
        unsafeClass
            .getMethod(
                "putObject",
                Any::class.java,
                java.lang.Long.TYPE,
                Any::class.java,
            ).invoke(
                unsafe,
                error,
                messageOffset,
                "MediaCodecVideoRenderer error, format_supported=NO_EXCEEDS_CAPABILITIES",
            )
        return error
    }

    private fun fakePlayer(): Player =
        Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "isPlaying" -> false
                "getDuration" -> 0L
                "getCurrentPosition" -> 0L
                "getPlaybackState" -> Player.STATE_IDLE
                "getPlayWhenReady" -> false
                "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                "getCurrentTracks" -> androidx.media3.common.Tracks.EMPTY
                "hashCode" -> 0
                "equals" -> false
                "toString" -> "FakePlayer"
                else -> Unit
            }
        } as Player
}
