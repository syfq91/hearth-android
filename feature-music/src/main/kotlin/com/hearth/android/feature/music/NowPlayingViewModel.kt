package com.hearth.android.feature.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.MusicRepository
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.player.MusicPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NowPlayingUiState(
    val album: MusicAlbum? = null,
    val playback: MusicPlaybackState = MusicPlaybackState(),
    val isLoadingAlbum: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class NowPlayingViewModel
    @Inject
    constructor(
        private val musicRepository: MusicRepository,
        private val playerController: MusicPlayerController,
    ) : ViewModel() {
        private val album = MutableStateFlow<MusicAlbum?>(null)
        private val isLoadingAlbum = MutableStateFlow(false)
        private val errorMessage = MutableStateFlow<String?>(null)

        val uiState: StateFlow<NowPlayingUiState> =
            combine(
                album,
                playerController.state,
                isLoadingAlbum,
                errorMessage,
            ) { album, playback, isLoading, error ->
                NowPlayingUiState(
                    album = album,
                    playback = playback,
                    isLoadingAlbum = isLoading,
                    errorMessage = error,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = NowPlayingUiState(),
            )

        fun playAlbum(
            albumId: String,
            startTrackId: String? = null,
        ) {
            isLoadingAlbum.value = true
            errorMessage.value = null
            viewModelScope.launch {
                musicRepository.getAlbum(albumId)
                    .onSuccess { loaded ->
                        album.value = loaded
                        if (loaded.tracks.isEmpty()) {
                            errorMessage.value = "This album has no playable tracks."
                        } else {
                            playerController.playQueue(
                                queue = MusicQueue.ofAlbum(loaded),
                                startIndex = MusicQueue.startIndexFor(loaded, startTrackId),
                            )
                        }
                    }
                    .onFailure { error ->
                        errorMessage.value = error.localizedMessage ?: "Could not load album."
                    }
                isLoadingAlbum.value = false
            }
        }

        fun playTrackAt(index: Int) {
            val currentQueue = playerController.state.value.queue
            if (index !in currentQueue.items.indices) return
            playerController.playQueue(queue = currentQueue, startIndex = index)
        }

        fun togglePlayPause() = playerController.togglePlayPause()

        fun next() = playerController.next()

        fun previous() = playerController.previous()

        fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

        fun toggleShuffle() = playerController.toggleShuffle()

        fun cycleRepeatMode() = playerController.cycleRepeatMode()

        fun addNext(track: MusicTrack) = playerController.addNext(track)

        fun addToEnd(tracks: List<MusicTrack>) = playerController.addToEnd(tracks)

        fun removeFromQueue(index: Int) = playerController.removeAt(index)

        fun moveInQueue(
            from: Int,
            to: Int,
        ) = playerController.move(from, to)
    }
