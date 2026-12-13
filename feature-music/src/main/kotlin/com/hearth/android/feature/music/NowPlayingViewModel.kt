package com.hearth.android.feature.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.DetailRepository
import com.hearth.android.core.api.MusicRepository
import com.hearth.android.core.api.PlaybackRepository
import com.hearth.android.core.model.LyricsParser
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.ParsedLyrics
import com.hearth.android.core.model.PlaybackProgressState
import com.hearth.android.core.player.MusicPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NowPlayingUiState(
    val album: MusicAlbum? = null,
    val playback: MusicPlaybackState = MusicPlaybackState(),
    val isLoadingAlbum: Boolean = false,
    val errorMessage: String? = null,
    /** Parsed embedded lyrics of the current track; null when untagged. */
    val lyrics: ParsedLyrics? = null,
    /** Whether the lyrics panel replaces the artwork/queue. */
    val showLyrics: Boolean = false,
    /** Favorite state of the current track, including optimistic updates. */
    val isFavorite: Boolean = false,
)

@HiltViewModel
class NowPlayingViewModel
    @Inject
    constructor(
        private val musicRepository: MusicRepository,
        private val playerController: MusicPlayerController,
        private val playbackRepository: PlaybackRepository,
        private val detailRepository: DetailRepository,
    ) : ViewModel() {
        private val album = MutableStateFlow<MusicAlbum?>(null)
        private val isLoadingAlbum = MutableStateFlow(false)
        private val errorMessage = MutableStateFlow<String?>(null)
        private val showLyrics = MutableStateFlow(false)
        private val fetchedLyrics = MutableStateFlow<Map<String, ParsedLyrics?>>(emptyMap())
        private val favoriteOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
        private var cachedLyricsTrackId: String? = null
        private var cachedLyricsRaw: String? = null
        private var cachedLyrics: ParsedLyrics? = null
        private var lastLyricsTrackId: String? = null

        private var progressSyncJob: Job? = null
        private var reportedTrackId: String? = null
        private var wasPlaying: Boolean = false
        private var lastAlbumId: String? = null
        private var lastStartTrackId: String? = null
        private val transcodeRetryTrackIds = mutableSetOf<String>()

        init {
            viewModelScope.launch {
                playerController.state.collect { playback ->
                    if (playback.isDecoderError) {
                        maybeRetryCurrentTrackWithTranscode(playback)
                    }
                    val track = playback.currentTrack
                    if (track != null && track.id != lastLyricsTrackId) {
                        lastLyricsTrackId = track.id
                        maybeFetchLyrics(track)
                    }
                    if (track != null && track.id != reportedTrackId) {
                        reportedTrackId = track.id
                        reportProgress(track, 0L, PlaybackProgressState.PLAYING)
                    }
                    if (playback.isPlaying && !wasPlaying) {
                        startProgressSync()
                    } else if (!playback.isPlaying && wasPlaying && track != null) {
                        stopProgressSync()
                        reportProgress(track, playback.positionMs, PlaybackProgressState.PAUSED)
                    }
                    wasPlaying = playback.isPlaying
                }
            }
        }

        val uiState: StateFlow<NowPlayingUiState> =
            combine(
                combine(
                    album,
                    playerController.state,
                    isLoadingAlbum,
                    errorMessage,
                    showLyrics,
                ) { album, playback, isLoading, error, showLyrics ->
                    NowPlayingUiState(
                        album = album,
                        playback = playback,
                        isLoadingAlbum = isLoading,
                        errorMessage = error,
                        showLyrics = showLyrics,
                    )
                },
                fetchedLyrics,
                favoriteOverrides,
            ) { base, fetched, favorites ->
                val track = base.playback.currentTrack
                base.copy(
                    lyrics = resolveLyrics(track, fetched),
                    isFavorite = track?.let { favorites[it.id] ?: it.isFavorite } ?: false,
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
            transcodeRetryTrackIds.clear()
            lastAlbumId = albumId
            lastStartTrackId = startTrackId
            isLoadingAlbum.value = true
            errorMessage.value = null
            viewModelScope.launch {
                musicRepository
                    .getAlbum(albumId)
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
                    }.onFailure { error ->
                        errorMessage.value = error.localizedMessage ?: "Could not load album."
                    }
                isLoadingAlbum.value = false
            }
        }

        fun playOfflineTracks(
            tracks: List<MusicTrack>,
            startTrackId: String? = null,
        ) {
            if (tracks.isEmpty()) return
            transcodeRetryTrackIds.clear()
            isLoadingAlbum.value = false
            errorMessage.value = null
            val startIndex =
                startTrackId?.let { id -> tracks.indexOfFirst { it.id == id }.takeIf { it >= 0 } } ?: 0
            playerController.playQueue(
                queue = MusicQueue(items = tracks),
                startIndex = startIndex,
            )
        }

        fun playTrackAt(index: Int) {
            val currentQueue = playerController.state.value.queue
            if (index !in currentQueue.items.indices) return
            playerController.playQueue(queue = currentQueue, startIndex = index)
        }

        fun retryLastAlbum() {
            val id = lastAlbumId ?: return
            playAlbum(id, lastStartTrackId)
        }

        fun togglePlayPause() = playerController.togglePlayPause()

        fun next() = playerController.next()

        fun previous() = playerController.previous()

        fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)

        fun toggleLyrics() {
            showLyrics.value = !showLyrics.value
        }

        fun setLyricsVisible(visible: Boolean) {
            showLyrics.value = visible
        }

        fun toggleFavorite() {
            val track = playerController.state.value.currentTrack ?: return
            val target = !(favoriteOverrides.value[track.id] ?: track.isFavorite)
            favoriteOverrides.update { it + (track.id to target) }
            viewModelScope.launch {
                detailRepository
                    .setFavorite(track.id, target)
                    .onSuccess { confirmed -> favoriteOverrides.update { it + (track.id to confirmed) } }
                    .onFailure { favoriteOverrides.update { it - track.id } }
            }
        }

        /**
         * Lyrics for [track]: the offline snapshot parsed locally when the
         * track carries one, otherwise the lyrics fetched from the server
         * lyrics endpoint (see [maybeFetchLyrics]).
         */
        private fun resolveLyrics(
            track: MusicTrack?,
            fetched: Map<String, ParsedLyrics?>,
        ): ParsedLyrics? {
            if (track == null) return null
            if (track.lyrics != null) return parsedLocalLyrics(track)
            return fetched[track.id]
        }

        /** Re-parses only when the current track or its raw lyrics change. */
        private fun parsedLocalLyrics(track: MusicTrack): ParsedLyrics? {
            if (track.id == cachedLyricsTrackId && track.lyrics == cachedLyricsRaw) return cachedLyrics
            cachedLyricsTrackId = track.id
            cachedLyricsRaw = track.lyrics
            cachedLyrics = LyricsParser.parse(track.lyrics)
            return cachedLyrics
        }

        private fun maybeFetchLyrics(track: MusicTrack) {
            if (track.lyrics != null) return
            if (track.streamUrl.startsWith("file:")) return
            if (track.id in fetchedLyrics.value) return
            viewModelScope.launch {
                val parsed =
                    try {
                        musicRepository.getLyrics(track.id).getOrNull()
                    } catch (ce: kotlinx.coroutines.CancellationException) {
                        throw ce
                    } catch (e: Exception) {
                        null
                    }
                fetchedLyrics.update { current ->
                    if (track.id in current) current else current + (track.id to parsed)
                }
            }
        }

        fun toggleShuffle() = playerController.toggleShuffle()

        fun cycleRepeatMode() = playerController.cycleRepeatMode()

        fun addNext(track: MusicTrack) = playerController.addNext(track)

        fun addToEnd(tracks: List<MusicTrack>) = playerController.addToEnd(tracks)

        fun removeFromQueue(index: Int) = playerController.removeAt(index)

        fun moveInQueue(
            from: Int,
            to: Int,
        ) = playerController.move(from, to)

        fun releasePlayer() {
            stopProgressSync()
            reportedTrackId = null
            transcodeRetryTrackIds.clear()
            album.value = null
            errorMessage.value = null
            showLyrics.value = false
            fetchedLyrics.value = emptyMap()
            favoriteOverrides.value = emptyMap()
            lastLyricsTrackId = null
            playerController.release()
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

        override fun onCleared() {
            stopProgressSync()
            val track = playerController.state.value.currentTrack
            val position = playerController.state.value.positionMs
            if (track != null) {
                val repo = playbackRepository
                viewModelScope.launch { reportProgressWith(repo, track, position, PlaybackProgressState.STOPPED) }
            }
            super.onCleared()
        }

        private fun startProgressSync() {
            if (progressSyncJob?.isActive == true) return
            progressSyncJob =
                viewModelScope.launch {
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
            viewModelScope.launch {
                reportProgressWith(playbackRepository, track, positionMs, state)
            }
        }

        private suspend fun reportProgressWith(
            repository: PlaybackRepository,
            track: MusicTrack,
            positionMs: Long,
            state: PlaybackProgressState,
        ) {
            repository.reportProgress(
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
