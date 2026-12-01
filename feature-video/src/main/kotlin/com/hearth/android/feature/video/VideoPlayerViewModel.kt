package com.hearth.android.feature.video

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.hearth.android.core.api.PlaybackRepository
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

        val uiState: StateFlow<VideoPlayerUiState> =
            combine(
                playerHolder.state,
                resolving,
                resolveError,
            ) { playback, isResolving, err ->
                VideoPlayerUiState(
                    playback = playback,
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
            resolveAndPlay(itemId, title)
        }

        fun retry() {
            val id = activeItemId ?: return
            resolveAndPlay(id, activeTitle)
        }

        fun togglePlayPause() {
            playerHolder.togglePlayPause()
        }

        fun seekTo(positionMs: Long) {
            playerHolder.seekTo(positionMs)
        }

        fun releasePlayer() {
            activeItemId = null
            playerHolder.release()
        }

        override fun onCleared() {
            super.onCleared()
            playerHolder.release()
        }

        private fun resolveAndPlay(
            itemId: String,
            title: String,
        ) {
            resolving.value = true
            resolveError.value = null
            viewModelScope.launch {
                playbackRepository.getDirectPlayStream(itemId)
                    .onSuccess { stream ->
                        resolving.value = false
                        playerHolder.playUrl(
                            itemId = itemId,
                            title = title,
                            streamUrl = stream.url,
                        )
                    }
                    .onFailure { error ->
                        resolving.value = false
                        resolveError.value = error.localizedMessage ?: "Unable to start playback"
                    }
            }
        }
    }
