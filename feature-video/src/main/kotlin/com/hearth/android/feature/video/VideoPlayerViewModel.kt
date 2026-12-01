package com.hearth.android.feature.video

import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import com.hearth.android.core.api.PlaybackPreferencesStore
import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.model.AudioTrackOption
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackNegotiationResult
import com.hearth.android.core.model.PlaybackQuality
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.PlaybackState
import com.hearth.android.core.model.SubtitleTrackOption
import com.hearth.android.core.player.HearthPlayerHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VideoPlayerUiState(
    val playback: PlaybackState = PlaybackState(),
    val session: PlaybackSession? = null,
    val quality: PlaybackQuality = PlaybackQuality.AUTO,
    val selectedAudioIndex: Int? = null,
    val selectedSubtitleId: String? = null,
    val isResolvingStream: Boolean = false,
    val resolveError: String? = null,
)

@HiltViewModel
class VideoPlayerViewModel
    @Inject
    constructor(
        private val playerHolder: HearthPlayerHolder,
        private val playbackRepository: PlaybackRepository,
        private val playbackPreferencesStore: PlaybackPreferencesStore,
    ) : ViewModel() {
        private val resolving = MutableStateFlow(false)
        private val resolveError = MutableStateFlow<String?>(null)
        private val currentSession = MutableStateFlow<PlaybackSession?>(null)
        private val currentQuality = MutableStateFlow(PlaybackQuality.AUTO)
        private val selectedAudioIndex = MutableStateFlow<Int?>(null)
        private val selectedSubtitleId = MutableStateFlow<String?>(null)

        val uiState: StateFlow<VideoPlayerUiState> =
            combine(
                combine(playerHolder.state, currentSession, currentQuality) { playback, session, quality ->
                    Triple(playback, session, quality)
                },
                combine(selectedAudioIndex, selectedSubtitleId) { audioIdx, subId ->
                    audioIdx to subId
                },
                resolving,
                resolveError,
            ) { (playback, session, quality), (audioIdx, subId), isResolving, err ->
                VideoPlayerUiState(
                    playback = playback,
                    session = session,
                    quality = quality,
                    selectedAudioIndex = audioIdx,
                    selectedSubtitleId = subId,
                    isResolvingStream = isResolving,
                    resolveError = err,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = VideoPlayerUiState(),
            )

        private var activeItemId: String? = null
        private var activeTitle: String = ""

        fun acquirePlayer(): Player = playerHolder.acquirePlayer()

        @OptIn(UnstableApi::class)
        fun attachSubtitleView(subtitleView: SubtitleView) {
            playerHolder.attachSubtitleView(subtitleView)
        }

        fun openItem(
            itemId: String,
            title: String,
        ) {
            if (activeItemId == itemId && playerHolder.currentPlayerOrNull() != null) return
            activeItemId = itemId
            activeTitle = title
            resolveAndPlay(itemId = itemId, title = title, startPositionMs = 0L)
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

        fun seekTo(positionMs: Long) {
            playerHolder.seekTo(positionMs)
        }

        fun releasePlayer() {
            activeItemId = null
            currentSession.value = null
            selectedAudioIndex.value = null
            selectedSubtitleId.value = null
            playerHolder.release()
        }

        override fun onCleared() {
            super.onCleared()
            playerHolder.release()
        }

        private fun resolveAndPlay(
            itemId: String,
            title: String,
            startPositionMs: Long,
            audioTrackIndex: Int? = selectedAudioIndex.value,
            subtitleTrackIndex: Int? = null,
            subtitleId: String? = selectedSubtitleId.value,
        ) {
            resolving.value = true
            resolveError.value = null
            viewModelScope.launch {
                when (
                    val result =
                        playbackRepository.negotiatePlayback(
                            itemId = itemId,
                            quality = currentQuality.value,
                            audioTrackIndex = audioTrackIndex,
                            subtitleTrackIndex = subtitleTrackIndex,
                            subtitleId = subtitleId,
                            startPositionMs = startPositionMs,
                        )
                ) {
                    is PlaybackNegotiationResult.Success -> {
                        resolving.value = false
                        val session = result.session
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

                        val resolvedSub =
                            if (!prefs.subtitlesEnabled) {
                                null
                            } else {
                                session.subtitleTracks.firstOrNull { it.id == selectedSubtitleId.value }
                                    ?: prefs.preferredSubtitleLanguage?.let { prefLang ->
                                        session.subtitleTracks.firstOrNull {
                                            it.language?.equals(prefLang, ignoreCase = true) == true
                                        }
                                    }
                            }
                        selectedSubtitleId.value = resolvedSub?.id

                        playerHolder.playSession(
                            session = session,
                            title = title,
                            startPositionMs = startPositionMs,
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

                    is PlaybackNegotiationResult.CapacityExceeded -> {
                        resolving.value = false
                        resolveError.value =
                            "Server transcoding is busy. Retry in ${result.retryAfterSeconds}s."
                    }

                    is PlaybackNegotiationResult.Error -> {
                        resolving.value = false
                        resolveError.value = result.message
                    }
                }
            }
        }
    }
