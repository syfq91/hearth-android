package com.senjya.android.feature.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.MusicRepository
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicArtist
import com.senjya.android.core.model.MusicGenre
import com.senjya.android.core.model.MusicPaged
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.player.MusicPlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.senjya.android.core.api.R as ApiR

enum class MusicBrowseTab {
    ALBUMS,
    ARTISTS,
    SONGS,
    GENRES,
}

data class MusicLibraryUiState(
    val selectedTab: MusicBrowseTab = MusicBrowseTab.ALBUMS,
    val albums: List<MusicAlbum> = emptyList(),
    val artists: List<MusicArtist> = emptyList(),
    val tracks: List<MusicTrack> = emptyList(),
    val genres: List<MusicGenre> = emptyList(),
    val albumsTotal: Int? = null,
    val artistsTotal: Int? = null,
    val tracksTotal: Int? = null,
    val genresTotal: Int? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val selectedArtist: MusicArtist? = null,
    val artistAlbums: List<MusicAlbum> = emptyList(),
    val artistAlbumsTotal: Int? = null,
    val selectedGenre: MusicGenre? = null,
    val genreTracks: List<MusicTrack> = emptyList(),
    val genreTracksTotal: Int? = null,
    val isResolvingPlayback: Boolean = false,
    val playbackErrorMessage: String? = null,
    val isQueueingDownloads: Boolean = false,
    val downloadStatusMessage: String? = null,
    val downloadErrorMessage: String? = null,
) {
    val isShowingArtistDetail: Boolean
        get() = selectedTab == MusicBrowseTab.ARTISTS && selectedArtist != null

    val isShowingGenreDetail: Boolean
        get() = selectedTab == MusicBrowseTab.GENRES && selectedGenre != null

    val hasMore: Boolean
        get() =
            when (selectedTab) {
                MusicBrowseTab.ALBUMS -> albumsTotal?.let { albums.size < it } ?: false
                MusicBrowseTab.ARTISTS ->
                    if (selectedArtist != null) {
                        artistAlbumsTotal?.let { artistAlbums.size < it } ?: false
                    } else {
                        artistsTotal?.let { artists.size < it } ?: false
                    }
                MusicBrowseTab.SONGS -> tracksTotal?.let { tracks.size < it } ?: false
                MusicBrowseTab.GENRES ->
                    if (selectedGenre != null) {
                        genreTracksTotal?.let { genreTracks.size < it } ?: false
                    } else {
                        genresTotal?.let { genres.size < it } ?: false
                    }
            }

    val currentTabItemCount: Int
        get() =
            when (selectedTab) {
                MusicBrowseTab.ALBUMS -> albums.size
                MusicBrowseTab.ARTISTS -> if (selectedArtist != null) artistAlbums.size else artists.size
                MusicBrowseTab.SONGS -> tracks.size
                MusicBrowseTab.GENRES -> if (selectedGenre != null) genreTracks.size else genres.size
            }
}

/**
 * Owns the Albums/Artists/Songs/Genres tabs of the music library page.
 * Selecting an artist shows that artist's albums, and selecting a genre shows
 * tracks with that genre, in place within the current tab.
 */
@HiltViewModel
class MusicBrowseViewModel
    @Inject
    constructor(
        private val repository: MusicRepository,
        private val playerController: MusicPlayerController,
        private val downloadRepository: DownloadRepository,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(MusicLibraryUiState())
        val uiState: StateFlow<MusicLibraryUiState> = _uiState.asStateFlow()

        private var openedLibraryId: String? = null
        private var openedLibraryName: String? = null
        private var pageJob: Job? = null
        private var filterJob: Job? = null

        fun openLibrary(library: Library) {
            if (openedLibraryId == library.id) return
            openedLibraryId = library.id
            openedLibraryName = library.name
            pageJob?.cancel()
            filterJob?.cancel()
            _uiState.value = MusicLibraryUiState()
            loadFirstPage(MusicBrowseTab.ALBUMS)
        }

        fun openArtist(
            library: Library,
            artist: MusicArtist,
        ) {
            openedLibraryId = library.id
            pageJob?.cancel()
            filterJob?.cancel()
            _uiState.value = MusicLibraryUiState()
            selectArtist(artist)
        }

        fun selectTab(tab: MusicBrowseTab) {
            if (_uiState.value.selectedTab == tab) return
            pageJob?.cancel()
            pageJob = null
            filterJob?.cancel()
            filterJob = null
            _uiState.update {
                it.copy(
                    selectedTab = tab,
                    isLoading = false,
                    isLoadingMore = false,
                    errorMessage = null,
                    downloadStatusMessage = null,
                    downloadErrorMessage = null,
                )
            }
            if (_uiState.value.currentTabItemCount == 0) {
                loadFirstPage(tab)
            }
        }

        fun selectArtist(artist: MusicArtist) {
            pageJob?.cancel()
            pageJob = null
            _uiState.update {
                it.copy(
                    selectedTab = MusicBrowseTab.ARTISTS,
                    selectedArtist = artist,
                    artistAlbums = emptyList(),
                    artistAlbumsTotal = null,
                    isLoading = true,
                    errorMessage = null,
                    downloadStatusMessage = null,
                    downloadErrorMessage = null,
                )
            }
            loadArtistAlbums(artistId = artist.id, offset = 0, append = false)
        }

        fun selectGenre(genre: MusicGenre) {
            pageJob?.cancel()
            pageJob = null
            _uiState.update {
                it.copy(
                    selectedTab = MusicBrowseTab.GENRES,
                    selectedGenre = genre,
                    genreTracks = emptyList(),
                    genreTracksTotal = null,
                    isLoading = true,
                    errorMessage = null,
                    downloadStatusMessage = null,
                    downloadErrorMessage = null,
                )
            }
            loadGenreTracks(genreName = genre.name, offset = 0, append = false)
        }

        fun clearAlbumFilter() {
            val state = _uiState.value
            when (state.selectedTab) {
                MusicBrowseTab.ARTISTS -> {
                    filterJob?.cancel()
                    filterJob = null
                    _uiState.update {
                        it.copy(
                            selectedArtist = null,
                            artistAlbums = emptyList(),
                            artistAlbumsTotal = null,
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = null,
                            downloadStatusMessage = null,
                            downloadErrorMessage = null,
                        )
                    }
                    if (state.artists.isEmpty()) {
                        loadFirstPage(MusicBrowseTab.ARTISTS)
                    }
                }

                MusicBrowseTab.GENRES -> {
                    filterJob?.cancel()
                    filterJob = null
                    _uiState.update {
                        it.copy(
                            selectedGenre = null,
                            genreTracks = emptyList(),
                            genreTracksTotal = null,
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = null,
                            downloadStatusMessage = null,
                            downloadErrorMessage = null,
                        )
                    }
                    if (state.genres.isEmpty()) {
                        loadFirstPage(MusicBrowseTab.GENRES)
                    }
                }

                else -> Unit
            }
        }

        fun retry() {
            val state = _uiState.value
            when {
                state.isShowingArtistDetail ->
                    state.selectedArtist?.let { artist ->
                        _uiState.update {
                            it.copy(
                                artistAlbums = emptyList(),
                                artistAlbumsTotal = null,
                                isLoading = true,
                                errorMessage = null,
                            )
                        }
                        loadArtistAlbums(artistId = artist.id, offset = 0, append = false)
                    }
                state.isShowingGenreDetail ->
                    state.selectedGenre?.let { genre ->
                        _uiState.update {
                            it.copy(
                                genreTracks = emptyList(),
                                genreTracksTotal = null,
                                isLoading = true,
                                errorMessage = null,
                            )
                        }
                        loadGenreTracks(genreName = genre.name, offset = 0, append = false)
                    }
                else -> loadFirstPage(state.selectedTab)
            }
        }

        /**
         * Plays the current tab's content as one queue, capped at
         * [MAX_PLAY_ALL_TRACKS] tracks so resolving large libraries stays
         * bounded. Albums are resolved album by album (honouring any
         * selected artist/genre), Artists via each artist's tracks, Songs
         * directly, and Genres via the albums filed under each genre.
         */
        fun playAll(
            shuffle: Boolean,
            onPlaybackStarted: () -> Unit,
        ) {
            viewModelScope.launch {
                val state = _uiState.value
                if (state.isResolvingPlayback) return@launch
                _uiState.update { it.copy(isResolvingPlayback = true, playbackErrorMessage = null) }
                try {
                    val tracks = resolvePlayAllTracks(state)
                    if (tracks.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isResolvingPlayback = false,
                                playbackErrorMessage = uiStrings.get(ApiR.string.music_no_playable_tracks),
                            )
                        }
                    } else {
                        val queue = if (shuffle) tracks.shuffled() else tracks
                        playerController.playQueue(queue = MusicQueue(queue), startIndex = 0)
                        _uiState.update { it.copy(isResolvingPlayback = false) }
                        onPlaybackStarted()
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isResolvingPlayback = false,
                            playbackErrorMessage =
                                e.toUiMessage(ApiR.string.music_could_not_start_playback).resolve(uiStrings),
                        )
                    }
                }
            }
        }

        fun downloadAll() {
            val state = _uiState.value
            if ((!state.isShowingArtistDetail && !state.isShowingGenreDetail) || state.isQueueingDownloads) {
                return
            }
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isQueueingDownloads = true,
                        downloadStatusMessage = null,
                        downloadErrorMessage = null,
                    )
                }
                try {
                    val seen = mutableSetOf<String>()
                    var queuedCount = 0
                    var firstError: Throwable? = null
                    if (state.isShowingArtistDetail) {
                        for (album in state.artistAlbums.take(MAX_PLAY_ALL_ALBUMS)) {
                            if (seen.size >= MAX_PLAY_ALL_TRACKS) break
                            repository
                                .getAlbum(album.id)
                                .onSuccess { detail ->
                                    for (track in detail.tracks) {
                                        if (seen.size >= MAX_PLAY_ALL_TRACKS) break
                                        if (seen.add(track.id)) {
                                            downloadRepository
                                                .enqueueMusicTrackDownload(
                                                    track = track,
                                                    albumTitle = detail.title,
                                                    artworkUrl = detail.artworkUrl ?: track.artworkUrl,
                                                    libraryId = openedLibraryId,
                                                    libraryName = openedLibraryName,
                                                ).onSuccess {
                                                    queuedCount += 1
                                                }.onFailure { error ->
                                                    if (firstError == null) firstError = error
                                                }
                                        }
                                    }
                                }.onFailure { error ->
                                    if (firstError == null) firstError = error
                                }
                        }
                    } else {
                        val selectedGenre = state.selectedGenre
                        val tracks =
                            if (selectedGenre != null) {
                                repository
                                    .getTracks(limit = MAX_PLAY_ALL_TRACKS, offset = 0, genre = selectedGenre.name)
                                    .onFailure { error -> if (firstError == null) firstError = error }
                                    .getOrNull()
                                    ?.items
                                    .orEmpty()
                                    .ifEmpty { state.genreTracks }
                            } else {
                                state.genreTracks
                            }
                        val albumArtworkCache = mutableMapOf<String, String?>()
                        for (track in tracks.take(MAX_PLAY_ALL_TRACKS)) {
                            if (seen.add(track.id)) {
                                val resolvedArtwork =
                                    track.artworkUrl ?: track.albumId?.let { albumId ->
                                        albumArtworkCache.getOrPut(albumId) {
                                            repository.getAlbum(albumId).getOrNull()?.artworkUrl
                                        }
                                    }
                                downloadRepository
                                    .enqueueMusicTrackDownload(
                                        track = track,
                                        albumTitle = track.albumTitle,
                                        artworkUrl = resolvedArtwork,
                                        libraryId = openedLibraryId,
                                        libraryName = openedLibraryName,
                                    ).onSuccess {
                                        queuedCount += 1
                                    }.onFailure { error ->
                                        if (firstError == null) firstError = error
                                    }
                            }
                        }
                    }
                    val selectedArtist = state.selectedArtist
                    if (queuedCount == 0 && state.isShowingArtistDetail && selectedArtist != null) {
                        repository
                            .getTracks(limit = MAX_PLAY_ALL_TRACKS, offset = 0, artistId = selectedArtist.id)
                            .onSuccess { page ->
                                val albumArtworkCache = mutableMapOf<String, String?>()
                                for (track in page.items) {
                                    if (seen.add(track.id)) {
                                        val resolvedArtwork =
                                            track.artworkUrl ?: track.albumId?.let { albumId ->
                                                albumArtworkCache.getOrPut(albumId) {
                                                    repository.getAlbum(albumId).getOrNull()?.artworkUrl
                                                }
                                            }
                                        downloadRepository
                                            .enqueueMusicTrackDownload(
                                                track = track,
                                                albumTitle = track.albumTitle,
                                                artworkUrl = resolvedArtwork,
                                                libraryId = openedLibraryId,
                                                libraryName = openedLibraryName,
                                            ).onSuccess {
                                                queuedCount += 1
                                            }.onFailure { error ->
                                                if (firstError == null) firstError = error
                                            }
                                    }
                                }
                            }.onFailure { error -> if (firstError == null) firstError = error }
                    }
                    _uiState.update {
                        when {
                            queuedCount > 0 ->
                                it.copy(
                                    isQueueingDownloads = false,
                                    downloadStatusMessage =
                                        uiStrings.getQuantity(
                                            ApiR.plurals.music_queued_tracks,
                                            queuedCount,
                                            queuedCount,
                                        ),
                                    downloadErrorMessage =
                                        firstError?.let {
                                            it.toUiMessage(ApiR.string.music_could_not_queue_some_downloads).resolve(uiStrings)
                                        },
                                )
                            firstError != null ->
                                it.copy(
                                    isQueueingDownloads = false,
                                    downloadErrorMessage =
                                        firstError.toUiMessage(ApiR.string.music_could_not_queue_downloads).resolve(uiStrings),
                                )
                            else ->
                                it.copy(
                                    isQueueingDownloads = false,
                                    downloadErrorMessage = uiStrings.get(ApiR.string.music_no_downloadable_tracks),
                                )
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isQueueingDownloads = false,
                            downloadErrorMessage =
                                e.toUiMessage(ApiR.string.music_could_not_queue_downloads).resolve(uiStrings),
                        )
                    }
                }
            }
        }

        private suspend fun resolveAlbumsTracks(albums: List<MusicAlbum>): List<MusicTrack> {
            val collected = mutableListOf<MusicTrack>()
            val seen = mutableSetOf<String>()
            for (album in albums.take(MAX_PLAY_ALL_ALBUMS)) {
                if (collected.size >= MAX_PLAY_ALL_TRACKS) break
                repository.getAlbum(album.id).onSuccess { detail ->
                    for (track in detail.tracks) {
                        if (seen.add(track.id)) collected += track
                    }
                }
            }
            return collected.take(MAX_PLAY_ALL_TRACKS)
        }

        private suspend fun resolvePlayAllTracks(state: MusicLibraryUiState): List<MusicTrack> =
            when (state.selectedTab) {
                MusicBrowseTab.ALBUMS -> resolveAlbumsTracks(state.albums)

                MusicBrowseTab.ARTISTS -> {
                    val selectedArtist = state.selectedArtist
                    if (selectedArtist != null) {
                        resolveAlbumsTracks(state.artistAlbums).ifEmpty {
                            repository
                                .getTracks(limit = MAX_PLAY_ALL_TRACKS, offset = 0, artistId = selectedArtist.id)
                                .getOrNull()
                                ?.items
                                .orEmpty()
                        }
                    } else {
                        val collected = mutableListOf<MusicTrack>()
                        val seen = mutableSetOf<String>()
                        for (artist in state.artists.take(MAX_PLAY_ALL_ARTISTS)) {
                            if (collected.size >= MAX_PLAY_ALL_TRACKS) break
                            repository
                                .getTracks(limit = MAX_TRACKS_PER_ARTIST, offset = 0, artistId = artist.id)
                                .onSuccess { page ->
                                    for (track in page.items) {
                                        if (seen.add(track.id)) collected += track
                                    }
                                }
                        }
                        collected
                            .take(MAX_PLAY_ALL_TRACKS)
                            .ifEmpty {
                                repository
                                    .getTracks(limit = MAX_PLAY_ALL_TRACKS, offset = 0)
                                    .getOrNull()
                                    ?.items
                                    .orEmpty()
                            }
                    }
                }

                MusicBrowseTab.SONGS -> {
                    repository
                        .getTracks(limit = MAX_PLAY_ALL_TRACKS, offset = 0)
                        .getOrNull()
                        ?.items
                        ?.take(MAX_PLAY_ALL_TRACKS)
                        .orEmpty()
                        .ifEmpty { state.tracks }
                }

                MusicBrowseTab.GENRES -> {
                    val selectedGenre = state.selectedGenre
                    if (selectedGenre != null) {
                        repository
                            .getTracks(limit = MAX_PLAY_ALL_TRACKS, offset = 0, genre = selectedGenre.name)
                            .getOrNull()
                            ?.items
                            ?.take(MAX_PLAY_ALL_TRACKS)
                            .orEmpty()
                            .ifEmpty { state.genreTracks.take(MAX_PLAY_ALL_TRACKS) }
                    } else {
                        val collected = mutableListOf<MusicTrack>()
                        val seen = mutableSetOf<String>()
                        for (genre in state.genres.take(MAX_PLAY_ALL_GENRES)) {
                            if (collected.size >= MAX_PLAY_ALL_TRACKS) break
                            repository
                                .getTracks(limit = MAX_TRACKS_PER_GENRE, offset = 0, genre = genre.name)
                                .onSuccess { page ->
                                    for (track in page.items) {
                                        if (seen.add(track.id)) collected += track
                                    }
                                }
                        }
                        collected.take(MAX_PLAY_ALL_TRACKS)
                    }
                }
            }

        fun loadNextPage() {
            val current = _uiState.value
            if (current.isLoading || current.isLoadingMore || !current.hasMore) return
            _uiState.update { it.copy(isLoadingMore = true) }
            when {
                current.isShowingArtistDetail ->
                    current.selectedArtist?.let { artist ->
                        loadArtistAlbums(artistId = artist.id, offset = current.artistAlbums.size, append = true)
                    }
                current.isShowingGenreDetail ->
                    current.selectedGenre?.let { genre ->
                        loadGenreTracks(genreName = genre.name, offset = current.genreTracks.size, append = true)
                    }
                else -> loadPage(tab = current.selectedTab, offset = current.currentTabItemCount, append = true)
            }
        }

        private fun loadFirstPage(tab: MusicBrowseTab) {
            pageJob?.cancel()
            _uiState.update { state ->
                when (tab) {
                    MusicBrowseTab.ALBUMS -> state.copy(albums = emptyList(), albumsTotal = null, isLoading = true, errorMessage = null)
                    MusicBrowseTab.ARTISTS -> state.copy(artists = emptyList(), artistsTotal = null, isLoading = true, errorMessage = null)
                    MusicBrowseTab.SONGS -> state.copy(tracks = emptyList(), tracksTotal = null, isLoading = true, errorMessage = null)
                    MusicBrowseTab.GENRES -> state.copy(genres = emptyList(), genresTotal = null, isLoading = true, errorMessage = null)
                }
            }
            loadPage(tab = tab, offset = 0, append = false)
        }

        private fun loadArtistAlbums(
            artistId: String,
            offset: Int,
            append: Boolean,
        ) {
            filterJob?.cancel()
            filterJob =
                viewModelScope.launch {
                    try {
                        repository
                            .getAlbums(limit = PAGE_SIZE, offset = offset, artistId = artistId)
                            .onSuccess { page ->
                                _uiState.update { state ->
                                    if (state.selectedArtist?.id != artistId) return@update state
                                    state.copy(
                                        artistAlbums = if (append) (state.artistAlbums + page.items).distinctBy { it.id } else page.items,
                                        artistAlbumsTotal = page.totalCount,
                                        isLoading = false,
                                        isLoadingMore = false,
                                        errorMessage = null,
                                    )
                                }
                            }.onFailure { error -> failWith(error) { it.selectedArtist?.id == artistId } }
                    } catch (ce: CancellationException) {
                        throw ce
                    }
                }
        }

        private fun loadGenreTracks(
            genreName: String,
            offset: Int,
            append: Boolean,
        ) {
            filterJob?.cancel()
            filterJob =
                viewModelScope.launch {
                    try {
                        repository
                            .getTracks(limit = PAGE_SIZE, offset = offset, genre = genreName)
                            .onSuccess { page ->
                                _uiState.update { state ->
                                    if (state.selectedGenre?.name != genreName) return@update state
                                    state.copy(
                                        genreTracks = if (append) (state.genreTracks + page.items).distinctBy { it.id } else page.items,
                                        genreTracksTotal = page.totalCount,
                                        isLoading = false,
                                        isLoadingMore = false,
                                        errorMessage = null,
                                    )
                                }
                            }.onFailure { error -> failWith(error) { it.selectedGenre?.name == genreName } }
                    } catch (ce: CancellationException) {
                        throw ce
                    }
                }
        }

        private fun loadPage(
            tab: MusicBrowseTab,
            offset: Int,
            append: Boolean,
        ) {
            pageJob?.cancel()
            pageJob =
                viewModelScope.launch {
                    try {
                        when (tab) {
                            MusicBrowseTab.ALBUMS -> {
                                repository
                                    .getAlbums(limit = PAGE_SIZE, offset = offset)
                                    .applyAlbums(tab, append)
                            }

                            MusicBrowseTab.ARTISTS -> {
                                repository.getArtists(limit = PAGE_SIZE, offset = offset).applyArtists(tab, append)
                            }

                            MusicBrowseTab.SONGS -> {
                                repository.getTracks(limit = PAGE_SIZE, offset = offset).applyTracks(tab, append)
                            }

                            MusicBrowseTab.GENRES -> {
                                repository.getGenres(limit = PAGE_SIZE, offset = offset).applyGenres(tab, append)
                            }
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    }
                }
        }

        private fun Result<MusicPaged<MusicAlbum>>.applyAlbums(
            tab: MusicBrowseTab,
            append: Boolean,
        ) {
            onSuccess { page ->
                _uiState.update { state ->
                    if (state.selectedTab != tab) return@update state
                    state.copy(
                        albums = if (append) (state.albums + page.items).distinctBy { it.id } else page.items,
                        albumsTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) { it.selectedTab == tab } }
        }

        private fun Result<MusicPaged<MusicArtist>>.applyArtists(
            tab: MusicBrowseTab,
            append: Boolean,
        ) {
            onSuccess { page ->
                _uiState.update { state ->
                    if (state.selectedTab != tab) return@update state
                    state.copy(
                        artists = if (append) (state.artists + page.items).distinctBy { it.id } else page.items,
                        artistsTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) { it.selectedTab == tab } }
        }

        private fun Result<MusicPaged<MusicTrack>>.applyTracks(
            tab: MusicBrowseTab,
            append: Boolean,
        ) {
            onSuccess { page ->
                _uiState.update { state ->
                    if (state.selectedTab != tab) return@update state
                    state.copy(
                        tracks = if (append) (state.tracks + page.items).distinctBy { it.id } else page.items,
                        tracksTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) { it.selectedTab == tab } }
        }

        private fun Result<MusicPaged<MusicGenre>>.applyGenres(
            tab: MusicBrowseTab,
            append: Boolean,
        ) {
            onSuccess { page ->
                _uiState.update { state ->
                    if (state.selectedTab != tab) return@update state
                    state.copy(
                        genres = if (append) (state.genres + page.items).distinctBy { it.name } else page.items,
                        genresTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) { it.selectedTab == tab } }
        }

        private fun failWith(
            error: Throwable,
            isRelevant: (MusicLibraryUiState) -> Boolean = { true },
        ) {
            _uiState.update { state ->
                if (!isRelevant(state)) {
                    state
                } else {
                    state.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = error.toUiMessage().resolve(uiStrings),
                    )
                }
            }
        }

        private companion object {
            const val PAGE_SIZE = 50
            const val MAX_PLAY_ALL_TRACKS = 200
            const val MAX_PLAY_ALL_ALBUMS = 50
            const val MAX_PLAY_ALL_ARTISTS = 20
            const val MAX_TRACKS_PER_ARTIST = 20
            const val MAX_PLAY_ALL_GENRES = 5
            const val MAX_TRACKS_PER_GENRE = 40
        }
    }
