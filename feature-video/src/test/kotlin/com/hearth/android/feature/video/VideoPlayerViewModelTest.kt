package com.hearth.android.feature.video

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import com.hearth.android.core.api.DirectPlayStream
import com.hearth.android.core.api.InMemoryPlaybackPreferencesStore
import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.model.AudioTrackOption
import com.hearth.android.core.model.NextEpisodeInfo
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackNegotiationResult
import com.hearth.android.core.model.PlaybackProgressState
import com.hearth.android.core.model.PlaybackQuality
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.SubtitleTrackOption
import com.hearth.android.core.player.HearthPlayerFactory
import com.hearth.android.core.player.HearthPlayerHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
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
                HearthPlayerHolder(
                    playerFactory =
                        object : HearthPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    applyAudioTrackSelection = { _, _ -> },
                    applySubtitleTrackSelection = { _, _, _ -> },
                )
            val repo =
                object : PlaybackRepository {
                    override suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream> =
                        Result.success(DirectPlayStream("http://192.168.0.100:8009/api/v1/stream/file-1"))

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
            val vm = VideoPlayerViewModel(holder, repo, InMemoryPlaybackPreferencesStore())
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
                HearthPlayerHolder(
                    playerFactory =
                        object : HearthPlayerFactory {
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
                    override suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream> =
                        Result.success(DirectPlayStream("http://192.168.0.100:8009/api/v1/stream/file-1"))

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

            val vm = VideoPlayerViewModel(holder, repo, prefsStore)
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
    fun `openItem resumes from saved position and releasePlayer reports stopped progress`() =
        runTest {
            val holder =
                HearthPlayerHolder(
                    playerFactory =
                        object : HearthPlayerFactory {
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
                    override suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream> =
                        Result.success(DirectPlayStream("http://192.168.0.100:8009/api/v1/stream/file-1"))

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

            val vm = VideoPlayerViewModel(holder, repo, InMemoryPlaybackPreferencesStore())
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
                HearthPlayerHolder(
                    playerFactory =
                        object : HearthPlayerFactory {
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
                    override suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream> =
                        Result.success(DirectPlayStream("http://192.168.0.100:8009/api/v1/stream/file-1"))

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

                    override suspend fun getNextEpisodeForItem(itemId: String): NextEpisodeInfo? {
                        return if (itemId == "ep-1") nextEp else null
                    }

                    override suspend fun markWatched(
                        itemId: String,
                        watched: Boolean,
                    ): Result<Boolean> {
                        if (watched) markedWatched += itemId
                        return Result.success(watched)
                    }
                }

            val vm = VideoPlayerViewModel(holder, repo, InMemoryPlaybackPreferencesStore())
            val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

            vm.openItem("ep-1", "Episode One")
            advanceUntilIdle()

            capturedListener?.onPlaybackStateChanged(Player.STATE_ENDED)
            advanceUntilIdle()

            assertEquals(listOf("ep-1"), markedWatched)
            assertEquals(nextEp, vm.uiState.value.nextEpisode)

            vm.playNextEpisode()
            advanceUntilIdle()

            assertEquals(listOf("ep-1", "ep-2"), openedItems)
            assertNull(vm.uiState.value.nextEpisode)

            collectJob.cancel()
            vm.releasePlayer()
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
                "hashCode" -> 0
                "equals" -> false
                "toString" -> "FakePlayer"
                else -> Unit
            }
        } as Player
}
