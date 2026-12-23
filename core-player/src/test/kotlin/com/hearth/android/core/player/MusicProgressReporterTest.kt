package com.hearth.android.core.player

import com.hearth.android.core.api.DirectPlayStream
import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.PlaybackNegotiationResult
import com.hearth.android.core.model.PlaybackProgressState
import com.hearth.android.core.model.PlaybackQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MusicProgressReporterTest {
    private fun track(id: String) = MusicTrack(id = id, title = id, durationMs = 1_000L, streamUrl = "http://localhost/$id")

    private fun reporter(
        controller: FakeMusicPlayerController,
        repo: FakePlaybackRepository,
        scope: CoroutineScope,
    ) = MusicProgressReporter(controller, repo, scope)

    @Test
    fun `playing reports progress on track start, periodically, and on pause`() =
        runTest {
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val controller = FakeMusicPlayerController()
            val repo = FakePlaybackRepository()
            reporter(controller, repo, scope)

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(track("a"))),
                    currentIndex = 0,
                    isPlaying = true,
                    positionMs = 1_000L,
                )
            runCurrent()

            assertTrue(repo.reports.any { it.first == "a" && it.second == 0L && it.third == PlaybackProgressState.PLAYING })

            advanceTimeBy(10_000L)
            runCurrent()
            val periodic = repo.reports.count { it.first == "a" && it.third == PlaybackProgressState.PLAYING }
            assertTrue(periodic >= 2)

            controller.mutableState.value =
                controller.mutableState.value.copy(isPlaying = false, positionMs = 5_000L)
            runCurrent()
            assertTrue(
                repo.reports.any {
                    it.first == "a" && it.second == 5_000L && it.third == PlaybackProgressState.PAUSED
                },
            )
        }

    @Test
    fun `paused track change reports PAUSED and buffering is not reported as pause`() =
        runTest {
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val controller = FakeMusicPlayerController()
            val repo = FakePlaybackRepository()
            reporter(controller, repo, scope)

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(track("a"), track("b"))),
                    currentIndex = 0,
                    isPlaying = true,
                )
            runCurrent()

            // Moving to a paused track reports PAUSED for it, never PLAYING.
            controller.mutableState.value =
                controller.mutableState.value.copy(currentIndex = 1, isPlaying = false, isBuffering = false)
            runCurrent()
            val bReports = repo.reports.filter { it.first == "b" }
            assertTrue(bReports.any { it.third == PlaybackProgressState.PAUSED })
            assertTrue(bReports.none { it.third == PlaybackProgressState.PLAYING })

            // A rebuffer after playback started is not a pause.
            repo.reports.clear()
            controller.mutableState.value =
                controller.mutableState.value.copy(isPlaying = true, isBuffering = false)
            runCurrent()
            controller.mutableState.value =
                controller.mutableState.value.copy(isPlaying = false, isBuffering = true)
            runCurrent()
            assertTrue(repo.reports.none { it.third == PlaybackProgressState.PAUSED })

            // Finishing the rebuffer while paused is reported as a pause.
            controller.mutableState.value =
                controller.mutableState.value.copy(isPlaying = false, isBuffering = false)
            runCurrent()
            assertTrue(repo.reports.any { it.third == PlaybackProgressState.PAUSED })
        }

    @Test
    fun `emptying the queue reports STOPPED for the last track once`() =
        runTest {
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val controller = FakeMusicPlayerController()
            val repo = FakePlaybackRepository()
            reporter(controller, repo, scope)

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(track("a"))),
                    currentIndex = 0,
                    isPlaying = true,
                    positionMs = 7_000L,
                )
            runCurrent()

            controller.mutableState.value = MusicPlaybackState()
            runCurrent()

            val stopped = repo.reports.filter { it.first == "a" && it.third == PlaybackProgressState.STOPPED }
            assertEquals(1, stopped.size)
            assertEquals(7_000L, stopped.single().second)
        }

    @Test
    fun `decoder error retries the current track once with its transcode stream`() =
        runTest {
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val transcodeUrl = "http://localhost/a/transcode?format=aac&bitrate=192"
            val failing = track("a").copy(transcodeStreamUrl = transcodeUrl)
            val controller = FakeMusicPlayerController()
            reporter(controller, FakePlaybackRepository(), scope)

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(failing, track("b"))),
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
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val local =
                track("a").copy(
                    streamUrl = "file:///music/a.flac",
                    transcodeStreamUrl = "http://localhost/a/transcode?format=aac&bitrate=192",
                )
            val controller = FakeMusicPlayerController()
            reporter(controller, FakePlaybackRepository(), scope)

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
            val scope = CoroutineScope(StandardTestDispatcher(testScheduler))
            val controller = FakeMusicPlayerController()
            reporter(controller, FakePlaybackRepository(), scope)

            controller.mutableState.value =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(track("a"))),
                    currentIndex = 0,
                    isDecoderError = true,
                )
            runCurrent()

            assertEquals(0, controller.playQueueCalls)
        }

    private class FakeMusicPlayerController : MusicPlayerController {
        val mutableState = MutableStateFlow(MusicPlaybackState())
        override val state: StateFlow<MusicPlaybackState> = mutableState

        var lastQueue: MusicQueue? = null
        var lastStartIndex: Int = -1
        var playQueueCalls = 0
        var lastSeek: Long? = null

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

        override fun togglePlayPause() = Unit

        override fun next() = Unit

        override fun previous() = Unit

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

        override fun toggleShuffle() = Unit

        override fun cycleRepeatMode() = Unit

        override fun sessionPlayer(): androidx.media3.common.Player = throw UnsupportedOperationException()

        override fun release() = Unit
    }

    private class FakePlaybackRepository : PlaybackRepository {
        val reports = mutableListOf<Triple<String, Long, PlaybackProgressState>>()

        override suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream> = Result.failure(UnsupportedOperationException())

        override suspend fun negotiatePlayback(
            itemId: String,
            quality: PlaybackQuality,
            audioTrackIndex: Int?,
            subtitleTrackIndex: Int?,
            subtitleId: String?,
            startPositionMs: Long,
            forceBurnInSubtitles: Boolean,
            maxBitrateOverride: Int?,
        ): PlaybackNegotiationResult = PlaybackNegotiationResult.Error("n/a")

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
