package com.senjya.android.feature.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.DetailRepository
import com.senjya.android.core.api.MusicRepository
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.LyricsParser
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.ParsedLyrics
import com.senjya.android.core.player.MusicPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.senjya.android.core.api.R as ApiR

data class NowPlayingUiState(
    val album: MusicAlbum? = null,
    val playback: MusicPlaybackState = MusicPlaybackState(),
    val isLoadingAlbum: Boolean = false,
    val errorMessage: String? = null,
    /** Parsed embedded lyrics of the current track; null when untagged. */
    val lyrics: ParsedLyrics? = null,
    /** Whether lyrics for the current track are still being fetched from the server. */
    val isLoadingLyrics: Boolean = false,
    /** Whether the lyrics panel replaces the artwork/queue. */
    val showLyrics: Boolean = false,
    /** Favorite state of the current track, including optimistic updates. */
    val isFavorite: Boolean = false,
    /** Transient message for an action that failed (e.g. favorite toggle). */
    val actionErrorMessage: String? = null,
)

/**
 * UI state for the Now Playing screen.
 *
 * Progress reporting to the server and the decoder-error transcode retry
 * live in `core-player`'s MusicProgressReporter, so they also run when
 * playback is controlled without this ViewModel (e.g. from Android Auto).
 * This ViewModel owns album loading, lyrics, and transport delegation.
 */
@HiltViewModel
class NowPlayingViewModel
    @Inject
    constructor(
        private val musicRepository: MusicRepository,
        private val playerController: MusicPlayerController,
        private val detailRepository: DetailRepository,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val album = MutableStateFlow<MusicAlbum?>(null)
        private val isLoadingAlbum = MutableStateFlow(false)
        private val errorMessage = MutableStateFlow<String?>(null)
        private val showLyrics = MutableStateFlow(false)
        private val fetchedLyrics = MutableStateFlow<Map<String, ParsedLyrics?>>(emptyMap())
        private val lyricsFetchFailed = MutableStateFlow<Set<String>>(emptySet())
        private val favoriteOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
        private val actionErrorMessage = MutableStateFlow<String?>(null)
        private val lyricsFetching = mutableSetOf<String>()
        private var albumJob: Job? = null
        private var cachedLyricsTrackId: String? = null
        private var cachedLyricsRaw: String? = null
        private var cachedLyrics: ParsedLyrics? = null
        private var lastLyricsTrackId: String? = null
        private var lastAlbumId: String? = null
        private var lastStartTrackId: String? = null

        init {
            viewModelScope.launch {
                playerController.state.collect { playback ->
                    val track = playback.currentTrack
                    if (track != null && track.id != lastLyricsTrackId) {
                        lastLyricsTrackId = track.id
                        lyricsFetchFailed.update { it - track.id }
                        maybeFetchLyrics(track)
                    }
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
                combine(fetchedLyrics, favoriteOverrides, lyricsFetchFailed) { fetched, favorites, failed ->
                    Triple(fetched, favorites, failed)
                },
                actionErrorMessage,
            ) { base, (fetched, favorites, failed), actionError ->
                val track = base.playback.currentTrack
                val isLoadingLyrics =
                    track != null &&
                        track.lyrics == null &&
                        !track.streamUrl.startsWith("file:") &&
                        track.id !in fetched &&
                        track.id !in failed
                base.copy(
                    lyrics = resolveLyrics(track, fetched),
                    isLoadingLyrics = isLoadingLyrics,
                    isFavorite = track?.let { favorites[it.id] ?: it.isFavorite } ?: false,
                    actionErrorMessage = actionError,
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
            lastAlbumId = albumId
            lastStartTrackId = startTrackId
            albumJob?.cancel()
            isLoadingAlbum.value = true
            errorMessage.value = null
            albumJob =
                viewModelScope.launch {
                    val result = musicRepository.getAlbum(albumId)
                    if (lastAlbumId != albumId) return@launch
                    result
                        .onSuccess { loaded ->
                            album.value = loaded
                            if (loaded.tracks.isEmpty()) {
                                errorMessage.value = uiStrings.get(ApiR.string.music_album_no_playable_tracks)
                            } else {
                                playerController.playQueue(
                                    queue = MusicQueue.ofAlbum(loaded),
                                    startIndex = MusicQueue.startIndexFor(loaded, startTrackId),
                                )
                            }
                        }.onFailure { error ->
                            errorMessage.value = error.toUiMessage(ApiR.string.music_could_not_load_album).resolve(uiStrings)
                        }
                    isLoadingAlbum.value = false
                }
        }

        fun playOfflineTracks(
            tracks: List<MusicTrack>,
            startTrackId: String? = null,
        ) {
            if (tracks.isEmpty()) return
            albumJob?.cancel()
            isLoadingAlbum.value = false
            errorMessage.value = null
            albumJob = null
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
            actionErrorMessage.value = null
            viewModelScope.launch {
                detailRepository
                    .setFavorite(track.id, target)
                    .onSuccess { confirmed ->
                        favoriteOverrides.update { it + (track.id to confirmed) }
                        actionErrorMessage.value = null
                    }.onFailure { error ->
                        favoriteOverrides.update { it - track.id }
                        actionErrorMessage.value =
                            error.toUiMessage(ApiR.string.music_could_not_update_favorite).resolve(uiStrings)
                    }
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
            if (track.id in fetchedLyrics.value || !lyricsFetching.add(track.id)) return
            viewModelScope.launch {
                val result =
                    try {
                        musicRepository.getLyrics(track.id)
                    } catch (ce: CancellationException) {
                        lyricsFetching.remove(track.id)
                        throw ce
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                lyricsFetching.remove(track.id)
                // Only cache successful lookups: a transient network failure must
                // not be remembered as "this track has no lyrics".
                if (result.isSuccess) {
                    val parsed = result.getOrNull()
                    fetchedLyrics.update { current ->
                        if (track.id in current) current else current + (track.id to parsed)
                    }
                    lyricsFetchFailed.update { it - track.id }
                } else {
                    lyricsFetchFailed.update { it + track.id }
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
            albumJob?.cancel()
            albumJob = null
            album.value = null
            isLoadingAlbum.value = false
            errorMessage.value = null
            showLyrics.value = false
            fetchedLyrics.value = emptyMap()
            lyricsFetchFailed.value = emptySet()
            lyricsFetching.clear()
            favoriteOverrides.value = emptyMap()
            actionErrorMessage.value = null
            lastLyricsTrackId = null
            playerController.release()
        }
    }
