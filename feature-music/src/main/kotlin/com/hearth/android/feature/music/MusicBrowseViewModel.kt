package com.hearth.android.feature.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.MusicRepository
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicArtist
import com.hearth.android.core.model.MusicGenre
import com.hearth.android.core.model.MusicPaged
import com.hearth.android.core.model.MusicTrack
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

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
    val artistFilterId: String? = null,
    val artistFilterName: String? = null,
    val genreFilter: String? = null,
) {
    val hasMore: Boolean
        get() =
            when (selectedTab) {
                MusicBrowseTab.ALBUMS -> albumsTotal?.let { albums.size < it } ?: false
                MusicBrowseTab.ARTISTS -> artistsTotal?.let { artists.size < it } ?: false
                MusicBrowseTab.SONGS -> tracksTotal?.let { tracks.size < it } ?: false
                MusicBrowseTab.GENRES -> genresTotal?.let { genres.size < it } ?: false
            }

    val currentTabItemCount: Int
        get() =
            when (selectedTab) {
                MusicBrowseTab.ALBUMS -> albums.size
                MusicBrowseTab.ARTISTS -> artists.size
                MusicBrowseTab.SONGS -> tracks.size
                MusicBrowseTab.GENRES -> genres.size
            }
}

/**
 * Owns the Albums/Artists/Songs/Genres tabs of the music library page.
 * Selecting an artist or a genre switches to Albums filtered by that
 * artist or genre; there is no separate artist or genre detail screen.
 */
@HiltViewModel
class MusicBrowseViewModel
    @Inject
    constructor(
        private val repository: MusicRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(MusicLibraryUiState())
        val uiState: StateFlow<MusicLibraryUiState> = _uiState.asStateFlow()

        private var openedLibraryId: String? = null

        fun openLibrary(library: Library) {
            if (openedLibraryId == library.id) return
            openedLibraryId = library.id
            _uiState.value = MusicLibraryUiState()
            loadFirstPage(MusicBrowseTab.ALBUMS)
        }

        fun selectTab(tab: MusicBrowseTab) {
            if (_uiState.value.selectedTab == tab) return
            _uiState.update { it.copy(selectedTab = tab, errorMessage = null) }
            if (_uiState.value.currentTabItemCount == 0) {
                loadFirstPage(tab)
            }
        }

        fun selectArtist(artist: MusicArtist) {
            _uiState.update {
                it.copy(
                    selectedTab = MusicBrowseTab.ALBUMS,
                    artistFilterId = artist.id,
                    artistFilterName = artist.name,
                    genreFilter = null,
                    albums = emptyList(),
                    albumsTotal = null,
                    errorMessage = null,
                )
            }
            loadFirstPage(MusicBrowseTab.ALBUMS)
        }

        fun selectGenre(genre: MusicGenre) {
            _uiState.update {
                it.copy(
                    selectedTab = MusicBrowseTab.ALBUMS,
                    artistFilterId = null,
                    artistFilterName = null,
                    genreFilter = genre.name,
                    albums = emptyList(),
                    albumsTotal = null,
                    errorMessage = null,
                )
            }
            loadFirstPage(MusicBrowseTab.ALBUMS)
        }

        fun clearAlbumFilter() {
            _uiState.update {
                it.copy(
                    artistFilterId = null,
                    artistFilterName = null,
                    genreFilter = null,
                    albums = emptyList(),
                    albumsTotal = null,
                    errorMessage = null,
                )
            }
            loadFirstPage(MusicBrowseTab.ALBUMS)
        }

        fun retry() {
            loadFirstPage(_uiState.value.selectedTab)
        }

        fun loadNextPage() {
            val current = _uiState.value
            if (current.isLoading || current.isLoadingMore || !current.hasMore) return
            _uiState.update { it.copy(isLoadingMore = true) }
            loadPage(tab = current.selectedTab, offset = current.currentTabItemCount, append = true)
        }

        private fun loadFirstPage(tab: MusicBrowseTab) {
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

        private fun loadPage(
            tab: MusicBrowseTab,
            offset: Int,
            append: Boolean,
        ) {
            val state = _uiState.value
            viewModelScope.launch {
                try {
                    when (tab) {
                        MusicBrowseTab.ALBUMS -> {
                            repository
                                .getAlbums(limit = PAGE_SIZE, offset = offset, artistId = state.artistFilterId, genre = state.genreFilter)
                                .applyAlbums(tab, append)
                        }

                        MusicBrowseTab.ARTISTS -> {
                            repository.getArtists(limit = PAGE_SIZE, offset = offset).applyArtists(append)
                        }

                        MusicBrowseTab.SONGS -> {
                            repository.getTracks(limit = PAGE_SIZE, offset = offset).applyTracks(append)
                        }

                        MusicBrowseTab.GENRES -> {
                            repository.getGenres(limit = PAGE_SIZE, offset = offset).applyGenres(append)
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
                    state.copy(
                        selectedTab = tab,
                        albums = if (append) (state.albums + page.items).distinctBy { it.id } else page.items,
                        albumsTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) }
        }

        private fun Result<MusicPaged<MusicArtist>>.applyArtists(append: Boolean) {
            onSuccess { page ->
                _uiState.update { state ->
                    state.copy(
                        artists = if (append) (state.artists + page.items).distinctBy { it.id } else page.items,
                        artistsTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) }
        }

        private fun Result<MusicPaged<MusicTrack>>.applyTracks(append: Boolean) {
            onSuccess { page ->
                _uiState.update { state ->
                    state.copy(
                        tracks = if (append) (state.tracks + page.items).distinctBy { it.id } else page.items,
                        tracksTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) }
        }

        private fun Result<MusicPaged<MusicGenre>>.applyGenres(append: Boolean) {
            onSuccess { page ->
                _uiState.update { state ->
                    state.copy(
                        genres = if (append) (state.genres + page.items).distinctBy { it.name } else page.items,
                        genresTotal = page.totalCount,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                    )
                }
            }.onFailure { error -> failWith(error) }
        }

        private fun failWith(error: Throwable) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    errorMessage = error.localizedMessage ?: "Unknown error",
                )
            }
        }

        private companion object {
            const val PAGE_SIZE = 50
        }
    }
