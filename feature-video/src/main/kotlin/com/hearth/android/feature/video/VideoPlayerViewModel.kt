package com.hearth.android.feature.video

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.model.PlaybackNegotiationResult
import com.hearth.android.core.model.PlaybackQuality
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.PlaybackState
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
    val isResolvingStream: Boolean = false,
    val resolveError: String? = null,
)

@HiltViewModel
class VideoPlayerViewModel
    @Inject
    constructor(
        private val playerHolder: HearthPlayerHolder,
        private val playbackRepository: PlaybackRepository,
    ) : ViewModel() {
        private val resolving = MutableStateFlow(false)
        private val resolveError = MutableStateFlow<String?>(null)
        private val currentSession = MutableStateFlow<PlaybackSession?>(null)
        private val currentQuality = MutableStateFlow(PlaybackQuality.AUTO)

        val uiState: StateFlow<VideoPlayerUiState> =
            combine(
                playerHolder.state,
                currentSession,
                currentQuality,
                resolving,
                resolveError,
            ) { playback, session, quality, isResolving, err ->
                VideoPlayerUiState(
                    playback = playback,
                    session = session,
                    quality = quality,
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
        ) {
            resolving.value = true
            resolveError.value = null
            viewModelScope.launch {
                when (
                    val result =
                        playbackRepository.negotiatePlayback(
                            itemId = itemId,
                            quality = currentQuality.value,
                            startPositionMs = startPositionMs,
                        )
                ) {
                    is PlaybackNegotiationResult.Success -> {
                        resolving.value = false
                        currentSession.value = result.session
                        playerHolder.playSession(
                            session = result.session,
                            title = title,
                            startPositionMs = startPositionMs,
                            onHlsSeek = playbackRepository::seekHlsSession,
                            onHlsStop = playbackRepository::stopHlsSession,
                        )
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
