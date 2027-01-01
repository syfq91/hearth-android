package com.senjya.android.feature.video

import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.IoDispatcher
import com.senjya.android.core.api.PlaybackPreferences
import com.senjya.android.core.api.PlaybackPreferencesStore
import com.senjya.android.core.api.PlaybackRepository
import com.senjya.android.core.api.SubtitleMode
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.resolve
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.AutoPlayNextMode
import com.senjya.android.core.model.ChapterInfo
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.MediaSegmentInfo
import com.senjya.android.core.model.NextEpisodeInfo
import com.senjya.android.core.model.PendingProgressSync
import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackNegotiationResult
import com.senjya.android.core.model.PlaybackProgressState
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.PlaybackSession
import com.senjya.android.core.model.PlaybackState
import com.senjya.android.core.model.PlaybackTrackSelection
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.activeAt
import com.senjya.android.core.model.toFileUriString
import com.senjya.android.core.player.FinalPlaybackPosition
import com.senjya.android.core.player.FinalPlaybackPositionWriter
import com.senjya.android.core.player.SenjyaPlayerHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import com.senjya.android.core.api.R as ApiR

data class VideoPlayerUiState(
    val playback: PlaybackState = PlaybackState(),
    val session: PlaybackSession? = null,
    val quality: PlaybackQuality = PlaybackQuality.AUTO,
    val selectedAudioIndex: Int? = null,
    val selectedSubtitleId: String? = null,
    val isResolvingStream: Boolean = false,
    val resolveError: String? = null,
    val previousEpisode: NextEpisodeInfo? = null,
    val nextEpisode: NextEpisodeInfo? = null,
    val nextEpisodeDismissed: Boolean = false,
    val creditsDismissed: Boolean = false,
    val autoPlayNextMode: AutoPlayNextMode = AutoPlayNextMode.PROMPT,
    val playbackCompleted: Boolean = false,
) {
    val chapters: List<ChapterInfo>
        get() = session?.chapters.orEmpty()

    val segments: List<MediaSegmentInfo>
        get() = session?.segments.orEmpty()

    fun activeSegment(positionMs: Long = playback.positionMs): MediaSegmentInfo? = segments.activeAt(positionMs)

    fun currentChapter(positionMs: Long = playback.positionMs): ChapterInfo? {
        val list = chapters
        if (list.isEmpty()) return null
        val candidate = list.lastOrNull { it.startMs <= positionMs } ?: return null
        val endMs = candidate.endMs
        return if (endMs == null || positionMs < endMs) candidate else null
    }

    fun activeCreditsChapter(): ChapterInfo? = if (creditsDismissed) null else currentChapter()?.takeIf { it.isCredits }
}

@HiltViewModel
class VideoPlayerViewModel
    @Inject
    constructor(
        private val playerHolder: SenjyaPlayerHolder,
        private val playbackRepository: PlaybackRepository,
        private val playbackPreferencesStore: PlaybackPreferencesStore,
        private val downloadRepository: DownloadRepository? = null,
        private val finalPositionWriter: FinalPlaybackPositionWriter? = null,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val resolving = MutableStateFlow(false)
        private val resolveError = MutableStateFlow<String?>(null)
        private val currentSession = MutableStateFlow<PlaybackSession?>(null)
        private val currentQuality = MutableStateFlow(PlaybackQuality.AUTO)
        private val selectedAudioIndex = MutableStateFlow<Int?>(null)
        private val selectedSubtitleId = MutableStateFlow<String?>(null)
        private val previousEpisode = MutableStateFlow<NextEpisodeInfo?>(null)
        private val nextEpisode = MutableStateFlow<NextEpisodeInfo?>(null)
        private val nextEpisodeDismissed = MutableStateFlow(false)
        private val creditsDismissed = MutableStateFlow(false)
        private val autoPlayNextMode = MutableStateFlow(AutoPlayNextMode.PROMPT)
        private val playbackCompleted = MutableStateFlow(false)

        val uiState: StateFlow<VideoPlayerUiState> =
            combine(
                combine(playerHolder.state, currentSession, currentQuality) { playback, session, quality ->
                    Triple(playback, session, quality)
                },
                combine(selectedAudioIndex, selectedSubtitleId, autoPlayNextMode) { audioIdx, subId, autoMode ->
                    Triple(audioIdx, subId, autoMode)
                },
                combine(
                    previousEpisode,
                    nextEpisode,
                    nextEpisodeDismissed,
                    creditsDismissed,
                    playbackCompleted,
                ) { prev, next, dismissed, creditsOff, completed ->
                    EpisodeUiBundle(prev, next, dismissed, creditsOff, completed)
                },
                resolving,
                resolveError,
            ) { (playback, session, quality), (audioIdx, subId, autoMode), episodes, isResolving, err ->
                VideoPlayerUiState(
                    playback = playback,
                    session = session,
                    quality = quality,
                    selectedAudioIndex = audioIdx,
                    selectedSubtitleId = subId,
                    isResolvingStream = isResolving,
                    resolveError = err,
                    previousEpisode = episodes.previous,
                    nextEpisode = episodes.next,
                    nextEpisodeDismissed = episodes.nextDismissed,
                    creditsDismissed = episodes.creditsDismissed,
                    autoPlayNextMode = autoMode,
                    playbackCompleted = episodes.playbackCompleted,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = VideoPlayerUiState(),
            )

        private var activeItemId: String? = null
        private var activeTitle: String = ""
        private var periodicSyncJob: Job? = null
        private var openJob: Job? = null
        private var resolveJob: Job? = null
        private var wasPlaying: Boolean = false
        private var wasEnded: Boolean = false
        private var autoAdvancedForItemId: String? = null
        private var decoderFallbackAttemptedForItemId: String? = null
        private var subtitlesExplicitlyDisabled: Boolean = false

        // Reports that must finish after the ViewModel is cleared. Failures are
        // best effort and must never crash the process on exit.
        private val finalSyncScope =
            CoroutineScope(
                SupervisorJob() + ioDispatcher + CoroutineExceptionHandler { _, _ -> },
            )

        init {
            viewModelScope.launch {
                playerHolder.state.collect { playback ->
                    val itemId = activeItemId
                    val isCurrentItem = itemId != null && playback.itemId == itemId
                    if (isCurrentItem) {
                        if (playback.isDecoderError &&
                            decoderFallbackAttemptedForItemId != itemId &&
                            currentSession.value?.mode == PlaybackMode.DIRECT_PLAY
                        ) {
                            // Decoder rejected direct-play media (e.g. HEVC
                            // Main10 on unsupported hardware, including a
                            // downloaded copy): renegotiate as a transcoded
                            // server stream once instead of failing.
                            decoderFallbackAttemptedForItemId = itemId
                            currentQuality.value = PlaybackQuality.HD
                            // Preserve the subtitle selection in the renegotiated
                            // stream: without it the transcoded session carries
                            // no subtitle the player can show.
                            val fallbackSub =
                                currentSession.value?.let {
                                    resolveSubtitleTrack(it, playbackPreferencesStore.get())
                                }
                            resolveAndPlay(
                                itemId = itemId,
                                title = activeTitle,
                                startPositionMs = playback.positionMs,
                                subtitleTrackIndex = fallbackSub?.streamIndex,
                                subtitleId = fallbackSub?.id,
                                preferDownload = false,
                            )
                        }
                        if (playback.isPlaying && !wasPlaying) {
                            startPeriodicSync()
                        } else if (!playback.isPlaying && wasPlaying && !playback.hasEnded) {
                            stopPeriodicSync()
                            reportProgressSnapshot(itemId, playback, PlaybackProgressState.PAUSED)
                        }
                        if (playback.hasEnded && !wasEnded) {
                            stopPeriodicSync()
                            val endPos = playback.durationMs.takeIf { it > 0L } ?: playback.positionMs
                            reportProgressSnapshot(
                                itemId,
                                playback.copy(positionMs = endPos),
                                PlaybackProgressState.STOPPED,
                            )
                            playbackRepository.markWatched(itemId, watched = true)
                            val resolvedNext =
                                nextEpisode.value
                                    ?: playbackRepository.getNextEpisodeForItem(itemId).also {
                                        nextEpisode.value = it
                                    }
                            if (autoPlayNextMode.value == AutoPlayNextMode.YES &&
                                resolvedNext != null &&
                                !nextEpisodeDismissed.value &&
                                autoAdvancedForItemId != itemId
                            ) {
                                autoAdvancedForItemId = itemId
                                playNextEpisode()
                            } else if (resolvedNext == null ||
                                autoPlayNextMode.value == AutoPlayNextMode.NO ||
                                nextEpisodeDismissed.value
                            ) {
                                playbackCompleted.value = true
                            }
                        } else if (!playback.hasEnded &&
                            autoPlayNextMode.value == AutoPlayNextMode.YES &&
                            nextEpisode.value != null &&
                            autoAdvancedForItemId != itemId &&
                            !creditsDismissed.value &&
                            !nextEpisodeDismissed.value
                        ) {
                            val activeChapter =
                                currentSession.value
                                    ?.chapters
                                    ?.lastOrNull { it.startMs <= playback.positionMs }
                                    ?.takeIf {
                                        val endMs = it.endMs
                                        it.isCredits && (endMs == null || playback.positionMs < endMs)
                                    }
                            if (activeChapter != null) {
                                autoAdvancedForItemId = itemId
                                playNextEpisode()
                            }
                        }
                    } else if (!playback.isPlaying) {
                        stopPeriodicSync()
                    }
                    // Ignore state from a session that no longer belongs to the
                    // active item (e.g. the old episode during a transition), so
                    // its paused tick is not reported against the new episode.
                    if (isCurrentItem || itemId == null) {
                        wasPlaying = playback.isPlaying
                        wasEnded = playback.hasEnded
                    }
                }
            }
            viewModelScope.launch {
                playerHolder.playerSubtitleTracks.collect { discovered ->
                    mergeDiscoveredDownloadedSubtitles(discovered)
                }
            }
        }

        /**
         * Downloaded files whose subtitles were never captured (embedded
         * tracks in the container) start with an empty track list, which also
         * left the text renderer disabled. When the player discovers the
         * container's text tracks, offer them and apply the same
         * preference-based auto-selection as a negotiated session.
         */
        private fun mergeDiscoveredDownloadedSubtitles(discovered: List<SubtitleTrackOption>) {
            val session = currentSession.value ?: return
            val (updated, resolved) =
                mergeDiscoveredSubtitles(
                    session = session,
                    discovered = discovered,
                    selectedSubtitleId = selectedSubtitleId.value,
                    prefs = playbackPreferencesStore.get(),
                ) ?: return
            currentSession.value = updated
            if (resolved != null && !subtitlesExplicitlyDisabled) {
                selectedSubtitleId.value = resolved.id
                playerHolder.selectSubtitleTrack(resolved)
            }
        }

        fun acquirePlayer(): Player = playerHolder.acquirePlayer()

        @OptIn(UnstableApi::class)
        fun attachSubtitleView(subtitleView: SubtitleView) {
            playerHolder.attachSubtitleView(subtitleView)
        }

        fun openItem(
            itemId: String,
            title: String,
            startFromBeginning: Boolean = false,
            initialTrackSelection: PlaybackTrackSelection? = null,
        ) {
            if (activeItemId == itemId && playerHolder.currentPlayerOrNull() != null) return
            activeItemId = itemId
            activeTitle = title
            wasPlaying = false
            wasEnded = false
            autoAdvancedForItemId = null
            decoderFallbackAttemptedForItemId = null
            subtitlesExplicitlyDisabled = initialTrackSelection?.subtitlesDisabled == true
            selectedAudioIndex.value = initialTrackSelection?.audioTrackIndex
            selectedSubtitleId.value =
                if (subtitlesExplicitlyDisabled) null else initialTrackSelection?.subtitleTrackId
            previousEpisode.value = null
            nextEpisode.value = null
            nextEpisodeDismissed.value = false
            creditsDismissed.value = false
            playbackCompleted.value = false
            resolving.value = true
            resolveError.value = null
            resolveJob?.cancel()
            openJob?.cancel()
            openJob =
                viewModelScope.launch {
                    val savedPos = if (startFromBeginning) 0L else playbackRepository.getSavedPositionMs(itemId)
                    if (activeItemId != itemId) return@launch
                    resolveAndPlay(
                        itemId = itemId,
                        title = title,
                        startPositionMs = savedPos,
                        audioTrackIndex = initialTrackSelection?.audioTrackIndex,
                        subtitleTrackIndex =
                            if (subtitlesExplicitlyDisabled) null else initialTrackSelection?.subtitleStreamIndex,
                        subtitleId =
                            if (subtitlesExplicitlyDisabled) null else initialTrackSelection?.subtitleTrackId,
                    )
                    loadEpisodeContext(itemId)
                }
        }

        fun playNextEpisode() {
            val next = nextEpisode.value ?: return
            switchToEpisode(next)
        }

        fun playPreviousEpisode() {
            val prev = previousEpisode.value ?: return
            switchToEpisode(prev, resumeFromSaved = true)
        }

        private fun switchToEpisode(
            target: NextEpisodeInfo,
            resumeFromSaved: Boolean = false,
        ) {
            val previousId = activeItemId
            val snapshot = playerHolder.state.value
            if (previousId != null) {
                viewModelScope.launch(NonCancellable) {
                    reportProgressSnapshot(previousId, snapshot, PlaybackProgressState.STOPPED)
                }
            }
            previousEpisode.value = null
            nextEpisode.value = null
            nextEpisodeDismissed.value = false
            creditsDismissed.value = false
            playbackCompleted.value = false
            activeItemId = target.episodeId
            activeTitle = target.title
            wasPlaying = false
            wasEnded = false
            autoAdvancedForItemId = null
            decoderFallbackAttemptedForItemId = null
            subtitlesExplicitlyDisabled = false
            selectedAudioIndex.value = null
            selectedSubtitleId.value = null
            resolving.value = true
            resolveError.value = null
            resolveJob?.cancel()
            openJob?.cancel()
            openJob =
                viewModelScope.launch {
                    val startPositionMs =
                        if (resumeFromSaved) playbackRepository.getSavedPositionMs(target.episodeId) else 0L
                    if (activeItemId != target.episodeId) return@launch
                    resolveAndPlay(itemId = target.episodeId, title = target.title, startPositionMs = startPositionMs)
                    loadEpisodeContext(target.episodeId)
                }
        }

        private fun loadEpisodeContext(itemId: String) {
            viewModelScope.launch {
                autoPlayNextMode.value = playbackRepository.getAutoPlayNextMode()
                val queue = playbackRepository.getEpisodeQueueForItem(itemId)
                if (activeItemId == itemId) {
                    previousEpisode.value = queue.previous
                    nextEpisode.value = queue.next
                }
            }
        }

        fun dismissNextEpisode() {
            nextEpisodeDismissed.value = true
            if (playerHolder.state.value.hasEnded) {
                playbackCompleted.value = true
            }
        }

        fun changeQuality(quality: PlaybackQuality) {
            if (currentQuality.value == quality) return
            currentQuality.value = quality
            val id = activeItemId ?: return
            val resumePos = playerHolder.state.value.positionMs
            resolveAndPlay(itemId = id, title = activeTitle, startPositionMs = resumePos)
        }

        fun selectAudioTrack(track: AudioTrackOption) {
            selectedAudioIndex.value = track.index
            playbackPreferencesStore.saveAudioLanguage(track.language)
            val session = currentSession.value
            if (session != null && session.mode != PlaybackMode.DIRECT_PLAY) {
                val id = activeItemId ?: return
                val resumePos = playerHolder.state.value.positionMs
                resolveAndPlay(
                    itemId = id,
                    title = activeTitle,
                    startPositionMs = resumePos,
                    audioTrackIndex = track.index,
                )
            } else {
                playerHolder.selectAudioLanguage(track.language)
            }
        }

        fun selectSubtitleTrack(track: SubtitleTrackOption?) {
            subtitlesExplicitlyDisabled = track == null
            selectedSubtitleId.value = track?.id
            playbackPreferencesStore.saveSubtitlePreference(
                language = track?.language,
                enabled = track != null,
            )
            val session = currentSession.value
            if (session != null && session.burnInSubtitles) {
                val id = activeItemId ?: return
                val resumePos = playerHolder.state.value.positionMs
                resolveAndPlay(
                    itemId = id,
                    title = activeTitle,
                    startPositionMs = resumePos,
                    subtitleTrackIndex = track?.streamIndex,
                    subtitleId = track?.id,
                )
            } else {
                playerHolder.selectSubtitleTrack(track)
            }
        }

        fun retry() {
            val id = activeItemId ?: return
            val resumePos = playerHolder.state.value.positionMs
            resolveAndPlay(itemId = id, title = activeTitle, startPositionMs = resumePos)
        }

        fun togglePlayPause() {
            playerHolder.togglePlayPause()
        }

        /** Pauses playback without toggling, e.g. when the app goes to the background. */
        fun pause() {
            if (playerHolder.state.value.isPlaying) {
                playerHolder.pause()
            }
        }

        fun seekTo(positionMs: Long) {
            playerHolder.seekTo(positionMs)
        }

        fun skipToPreviousChapter() {
            val chapters = currentSession.value?.chapters.orEmpty()
            if (chapters.isEmpty()) return
            val posMs = playerHolder.state.value.positionMs
            val currentIdx = chapters.indexOfLast { it.startMs <= posMs }
            val targetMs =
                when {
                    currentIdx < 0 -> chapters.first().startMs
                    posMs - chapters[currentIdx].startMs > CHAPTER_RESTART_THRESHOLD_MS -> chapters[currentIdx].startMs
                    currentIdx > 0 -> chapters[currentIdx - 1].startMs
                    else -> chapters.first().startMs
                }
            seekTo(targetMs)
        }

        fun skipToNextChapter() {
            val chapters = currentSession.value?.chapters.orEmpty()
            if (chapters.isEmpty()) return
            val posMs = playerHolder.state.value.positionMs
            val nextChapter = chapters.firstOrNull { it.startMs > posMs } ?: return
            seekTo(nextChapter.startMs)
        }

        fun skipCredits() {
            val snapshot = playerHolder.state.value
            val credits =
                currentSession.value
                    ?.chapters
                    ?.lastOrNull { it.startMs <= snapshot.positionMs }
                    ?.takeIf {
                        val endMs = it.endMs
                        it.isCredits && (endMs == null || snapshot.positionMs < endMs)
                    }
                    ?: return
            val endMs = credits.endMs
            val durationMs = snapshot.durationMs
            if (endMs != null && (durationMs <= 0L || endMs < durationMs - CREDITS_END_MARGIN_MS)) {
                seekTo(endMs)
            } else if (nextEpisode.value != null) {
                playNextEpisode()
            } else if (durationMs > 0L) {
                seekTo(durationMs)
            }
        }

        fun dismissCreditsSkip() {
            creditsDismissed.value = true
        }

        fun skipActiveSegment() {
            val snapshot = playerHolder.state.value
            val segment = uiState.value.activeSegment(snapshot.positionMs) ?: return
            val targetMs =
                if (snapshot.durationMs > 0L) {
                    minOf(segment.endMs, snapshot.durationMs)
                } else {
                    segment.endMs
                }
            seekTo(targetMs)
        }

        fun releasePlayer() {
            val itemId = activeItemId
            val snapshot = playerHolder.state.value
            stopPeriodicSync()
            resolveJob?.cancel()
            openJob?.cancel()
            resolveJob = null
            openJob = null
            if (itemId != null) {
                val writer = finalPositionWriter
                if (writer != null) {
                    writer.submit(
                        FinalPlaybackPosition(
                            itemId = itemId,
                            positionMs = snapshot.positionMs,
                            durationMs = snapshot.durationMs.takeIf { it > 0L },
                            state = PlaybackProgressState.STOPPED,
                        ),
                    )
                } else {
                    viewModelScope.launch(NonCancellable) {
                        reportProgressSnapshot(itemId, snapshot, PlaybackProgressState.STOPPED)
                    }
                }
            }
            resolving.value = false
            resolveError.value = null
            activeItemId = null
            currentSession.value = null
            selectedAudioIndex.value = null
            selectedSubtitleId.value = null
            subtitlesExplicitlyDisabled = false
            previousEpisode.value = null
            nextEpisode.value = null
            nextEpisodeDismissed.value = false
            creditsDismissed.value = false
            playbackCompleted.value = false
            wasPlaying = false
            wasEnded = false
            autoAdvancedForItemId = null
            playerHolder.release()
        }

        override fun onCleared() {
            val itemId = activeItemId
            val snapshot = playerHolder.state.value
            stopPeriodicSync()
            resolveJob?.cancel()
            openJob?.cancel()
            if (itemId != null) {
                val writer = finalPositionWriter
                if (writer != null) {
                    writer.submit(
                        FinalPlaybackPosition(
                            itemId = itemId,
                            positionMs = snapshot.positionMs,
                            durationMs = snapshot.durationMs.takeIf { it > 0L },
                            state = PlaybackProgressState.STOPPED,
                        ),
                    )
                } else {
                    finalSyncScope.launch {
                        reportProgressSnapshot(itemId, snapshot, PlaybackProgressState.STOPPED)
                    }
                }
            }
            super.onCleared()
            playerHolder.release()
        }

        private fun startPeriodicSync() {
            if (periodicSyncJob?.isActive == true) return
            periodicSyncJob =
                viewModelScope.launch {
                    while (isActive) {
                        delay(PROGRESS_SYNC_INTERVAL_MS)
                        val itemId = activeItemId ?: break
                        val snapshot = playerHolder.state.value
                        if (snapshot.isPlaying && snapshot.itemId == itemId) {
                            reportProgressSnapshot(itemId, snapshot, PlaybackProgressState.PLAYING)
                        }
                    }
                }
        }

        private fun stopPeriodicSync() {
            periodicSyncJob?.cancel()
            periodicSyncJob = null
        }

        private suspend fun reportProgressSnapshot(
            itemId: String,
            snapshot: PlaybackState,
            state: PlaybackProgressState,
        ) {
            val result =
                try {
                    playbackRepository.reportProgress(
                        itemId = itemId,
                        positionMs = snapshot.positionMs,
                        durationMs = snapshot.durationMs.takeIf { it > 0L },
                        state = state,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    null
                }
            if (result == null || result.isFailure) {
                try {
                    val repo = downloadRepository ?: return
                    if (repo.getCompletedDownload(itemId) != null) {
                        val dur = snapshot.durationMs
                        val completed = dur > 0L && snapshot.positionMs >= dur * 0.9
                        repo.queueOfflineProgress(
                            PendingProgressSync(
                                itemId = itemId,
                                mediaType = DownloadMediaType.VIDEO,
                                positionMs = snapshot.positionMs,
                                completed = completed,
                                updatedAtMs = System.currentTimeMillis(),
                            ),
                        )
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Best effort: a failed offline queue must not crash the app.
                }
            }
        }

        private fun resolveAndPlay(
            itemId: String,
            title: String,
            startPositionMs: Long,
            audioTrackIndex: Int? = selectedAudioIndex.value,
            subtitleTrackIndex: Int? = null,
            subtitleId: String? = selectedSubtitleId.value,
            preferDownload: Boolean = true,
        ) {
            resolveJob?.cancel()
            resolving.value = true
            resolveError.value = null
            resolveJob =
                viewModelScope.launch {
                    val downloaded =
                        if (preferDownload) downloadRepository?.getCompletedDownload(itemId) else null
                    if (activeItemId != itemId) return@launch
                    if (downloaded != null) {
                        val localUri = File(downloaded.localFilePath).toFileUriString()
                        val localSubs =
                            downloaded.subtitles.mapNotNull { sub ->
                                val path = sub.localPath ?: return@mapNotNull null
                                val file = File(path)
                                if (!file.exists()) return@mapNotNull null
                                SubtitleTrackOption(
                                    id = sub.id,
                                    streamIndex = null,
                                    label = sub.label,
                                    language = sub.language,
                                    format = sub.format ?: "vtt",
                                    isExternal = true,
                                    url = file.toFileUriString(),
                                )
                            }
                        val offlineSession =
                            PlaybackSession(
                                itemId = itemId,
                                fileId = downloaded.fileId ?: itemId,
                                mode = PlaybackMode.DIRECT_PLAY,
                                streamUrl = localUri,
                                durationMs = downloaded.durationMs,
                                startTimeOffsetMs = startPositionMs,
                                subtitleTracks = localSubs,
                                chapters = downloaded.chapters,
                            )
                        startResolvedSession(offlineSession, title, startPositionMs)
                        return@launch
                    }

                    val result =
                        playbackRepository.negotiatePlayback(
                            itemId = itemId,
                            quality = currentQuality.value,
                            audioTrackIndex = audioTrackIndex,
                            subtitleTrackIndex = subtitleTrackIndex,
                            subtitleId = subtitleId,
                            startPositionMs = startPositionMs,
                        )
                    // A slow negotiation for a previous item or quality must not
                    // start playback after the user moved on or left the player.
                    if (activeItemId != itemId) return@launch
                    when (result) {
                        is PlaybackNegotiationResult.Success -> {
                            startResolvedSession(result.session, title, startPositionMs)
                        }

                        is PlaybackNegotiationResult.CapacityExceeded -> {
                            resolving.value = false
                            resolveError.value =
                                uiStrings.get(ApiR.string.video_transcode_busy_retry_format, result.retryAfterSeconds)
                        }

                        is PlaybackNegotiationResult.Error -> {
                            resolving.value = false
                            resolveError.value = result.message.resolve(uiStrings)
                        }
                    }
                }
        }

        private fun startResolvedSession(
            session: PlaybackSession,
            title: String,
            startPositionMs: Long,
        ) {
            resolving.value = false
            currentSession.value = session
            val prefs = playbackPreferencesStore.get()
            val resolvedAudio =
                session.audioTracks.firstOrNull { it.index == selectedAudioIndex.value }
                    ?: prefs.preferredAudioLanguage?.let { prefLang ->
                        session.audioTracks.firstOrNull {
                            it.language?.equals(prefLang, ignoreCase = true) == true
                        }
                    }
                    ?: session.audioTracks.firstOrNull()
            selectedAudioIndex.value = resolvedAudio?.index

            val resolvedSub = resolveSubtitleTrack(session, prefs)
            selectedSubtitleId.value = resolvedSub?.id

            playerHolder.playSession(
                session = session,
                title = title,
                startPositionMs = startPositionMs,
                initialSubtitleTrack = if (session.burnInSubtitles) null else resolvedSub,
                onHlsSeek = playbackRepository::seekHlsSession,
                onHlsStop = playbackRepository::stopHlsSession,
            )
            if (session.mode == PlaybackMode.DIRECT_PLAY && resolvedAudio?.language != null) {
                playerHolder.selectAudioLanguage(resolvedAudio.language)
            }
            if (!session.burnInSubtitles) {
                playerHolder.selectSubtitleTrack(resolvedSub)
            }
        }

        private fun resolveSubtitleTrack(
            session: PlaybackSession,
            prefs: PlaybackPreferences,
        ): SubtitleTrackOption? {
            if (subtitlesExplicitlyDisabled) return null
            val explicitId = selectedSubtitleId.value
            if (explicitId != null) {
                session.subtitleTracks.firstOrNull { it.id == explicitId }?.let { return it }
            }
            return when {
                !prefs.subtitlesEnabled || prefs.subtitleMode == SubtitleMode.NEVER -> null
                prefs.subtitleMode == SubtitleMode.ALWAYS ->
                    prefs.preferredSubtitleLanguage?.let { prefLang ->
                        session.subtitleTracks.firstOrNull {
                            it.language?.equals(prefLang, ignoreCase = true) == true
                        }
                    } ?: session.subtitleTracks.firstOrNull()
                else ->
                    prefs.preferredSubtitleLanguage?.let { prefLang ->
                        session.subtitleTracks.firstOrNull {
                            it.language?.equals(prefLang, ignoreCase = true) == true
                        }
                    }
            }
        }

        private companion object {
            const val PROGRESS_SYNC_INTERVAL_MS = 10_000L
            const val CHAPTER_RESTART_THRESHOLD_MS = 3_000L
            const val CREDITS_END_MARGIN_MS = 1_000L
        }
    }

/**
 * Merges container-discovered text tracks into a downloaded session that has
 * none, and resolves which track to auto-select from saved preferences.
 * Returns the updated session paired with the track to select, or null when
 * no merge applies (streaming session, tracks already known, none found).
 */
internal fun mergeDiscoveredSubtitles(
    session: PlaybackSession,
    discovered: List<SubtitleTrackOption>,
    selectedSubtitleId: String?,
    prefs: PlaybackPreferences,
): Pair<PlaybackSession, SubtitleTrackOption?>? {
    if (!session.streamUrl.startsWith("file:")) return null
    if (session.subtitleTracks.isNotEmpty() || discovered.isEmpty()) return null
    val resolved =
        if (selectedSubtitleId != null || !prefs.subtitlesEnabled) {
            null
        } else if (prefs.preferredSubtitleLanguage == null) {
            discovered.firstOrNull()
        } else {
            discovered.firstOrNull {
                it.language?.equals(prefs.preferredSubtitleLanguage, ignoreCase = true) == true
            }
        }
    return session.copy(subtitleTracks = discovered) to resolved
}

private data class EpisodeUiBundle(
    val previous: NextEpisodeInfo?,
    val next: NextEpisodeInfo?,
    val nextDismissed: Boolean,
    val creditsDismissed: Boolean,
    val playbackCompleted: Boolean,
)
