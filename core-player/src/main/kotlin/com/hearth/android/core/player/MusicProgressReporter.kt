package com.hearth.android.core.player

import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.PlaybackProgressState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reports music playback progress to the Hearth server (which drives
 * watch state and server-side ListenBrainz scrobbling) and retries
 * decoder failures once with the server-transcoded stream.
 *
 * This lives in `core-player`, observing the shared [MusicPlayerController]
 * state for the process lifetime, so progress is reported identically
 * however playback was started: phone UI, TV, notification controls, or
 * Android Auto with no Activity/ViewModel alive. It is anchored from
 * [HearthPlaybackService] (injected there) and starts collecting on
 * construction.
 */
@Singleton
class MusicProgressReporter(
    private val playerController: MusicPlayerController,
    private val playbackRepository: PlaybackRepository,
    private val scope: CoroutineScope,
) {
    @Inject
    constructor(
        playerController: MusicPlayerController,
        playbackRepository: PlaybackRepository,
    ) : this(
        playerController,
        playbackRepository,
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    )

    private var progressSyncJob: Job? = null
    private var reportedTrackId: String? = null
    private var wasPlaying: Boolean = false
    private var lastTrack: MusicTrack? = null
    private var lastPositionMs: Long = 0L
    private var lastQueueTrackIds: List<String> = emptyList()
    private val transcodeRetryTrackIds = mutableSetOf<String>()
    private val reportQueue = Channel<ProgressReport>(Channel.UNLIMITED)

    init {
        scope.launch {
            playerController.state.collect { playback ->
                onPlaybackState(playback)
            }
        }
        // Send reports one at a time so the server sees state transitions in
        // the order they happened (a late STOPPED must not overtake PLAYING).
        scope.launch {
            for (report in reportQueue) {
                try {
                    reportProgressWith(report.track, report.positionMs, report.state)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best effort: a failed report must not stop later reports.
                }
            }
        }
    }

    private fun onPlaybackState(playback: MusicPlaybackState) {
        val queueIds = playback.queue.items.map { it.id }
        if (queueIds != lastQueueTrackIds) {
            // A structurally new queue gets a fresh transcode-retry budget.
            // A retry rebuilds the queue with the same ids, so it does not
            // clear the budget it just consumed.
            if (lastQueueTrackIds.isNotEmpty()) transcodeRetryTrackIds.clear()
            lastQueueTrackIds = queueIds
        }

        if (playback.isDecoderError) {
            maybeRetryCurrentTrackWithTranscode(playback)
        }

        val track = playback.currentTrack
        var trackChanged = false
        if (track != null) {
            lastTrack = track
            lastPositionMs = playback.positionMs
            if (track.id != reportedTrackId) {
                trackChanged = true
                reportedTrackId = track.id
                reportProgress(
                    track,
                    0L,
                    if (playback.isPlaying) PlaybackProgressState.PLAYING else PlaybackProgressState.PAUSED,
                )
            }
        } else {
            // The queue was emptied (player released): close out the last
            // track with a STOPPED report, once.
            val stopped = lastTrack
            if (stopped != null) {
                lastTrack = null
                reportedTrackId = null
                wasPlaying = false
                stopProgressSync()
                reportProgress(stopped, lastPositionMs, PlaybackProgressState.STOPPED)
                return
            }
        }

        if (playback.isPlaying && !wasPlaying) {
            startProgressSync()
        } else if (!playback.isPlaying && !trackChanged && wasPlaying && !playback.isBuffering && track != null) {
            stopProgressSync()
            reportProgress(track, playback.positionMs, PlaybackProgressState.PAUSED)
        } else if (!playback.isPlaying && trackChanged) {
            stopProgressSync()
        }
        // Keep "was playing" across buffering so finishing a rebuffer while
        // paused is still reported as a pause.
        if (!playback.isBuffering) {
            wasPlaying = playback.isPlaying
        }
    }

    /**
     * The device decoder rejected the current stream (e.g. a codec the
     * probed capabilities did not cover): restart the current track once
     * from its server-transcoded variant instead of failing. Local
     * (downloaded) files and tracks already on their transcode URL are
     * never retried, and each track gets at most one retry per queue.
     */
    private fun maybeRetryCurrentTrackWithTranscode(playback: MusicPlaybackState) {
        val track = playback.currentTrack ?: return
        val transcodeUrl = track.transcodeStreamUrl ?: return
        if (transcodeUrl == track.streamUrl) return
        if (track.streamUrl.startsWith("file:")) return
        if (track.id in transcodeRetryTrackIds) return
        transcodeRetryTrackIds += track.id

        val retryQueue =
            MusicQueue(
                items =
                    playback.queue.items.mapIndexed { index, item ->
                        if (index == playback.currentIndex) {
                            item.copy(streamUrl = transcodeUrl)
                        } else {
                            item
                        }
                    },
            )
        playerController.playQueue(queue = retryQueue, startIndex = playback.currentIndex)
        if (playback.positionMs > 0L) {
            playerController.seekTo(playback.positionMs)
        }
    }

    private fun startProgressSync() {
        if (progressSyncJob?.isActive == true) return
        progressSyncJob =
            scope.launch {
                while (isActive) {
                    delay(PROGRESS_SYNC_INTERVAL_MS)
                    val playback = playerController.state.value
                    val track = playback.currentTrack ?: continue
                    if (playback.isPlaying) {
                        reportProgress(track, playback.positionMs, PlaybackProgressState.PLAYING)
                    }
                }
            }
    }

    private fun stopProgressSync() {
        progressSyncJob?.cancel()
        progressSyncJob = null
    }

    private fun reportProgress(
        track: MusicTrack,
        positionMs: Long,
        state: PlaybackProgressState,
    ) {
        reportQueue.trySend(ProgressReport(track, positionMs, state))
    }

    private data class ProgressReport(
        val track: MusicTrack,
        val positionMs: Long,
        val state: PlaybackProgressState,
    )

    private suspend fun reportProgressWith(
        track: MusicTrack,
        positionMs: Long,
        state: PlaybackProgressState,
    ) {
        playbackRepository.reportProgress(
            itemId = track.id,
            positionMs = positionMs,
            durationMs = track.durationMs.takeIf { it > 0L },
            state = state,
        )
    }

    private companion object {
        const val PROGRESS_SYNC_INTERVAL_MS = 10_000L
    }
}
