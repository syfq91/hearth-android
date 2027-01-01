package com.senjya.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.DownloadRepository
import com.senjya.android.core.api.HomeRepository
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.DownloadMediaType
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.HomeShelves
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.toFileUriString
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data object Empty : HomeUiState

    data class Loaded(
        val shelves: HomeShelves,
        val isRefreshing: Boolean = false,
        val refreshErrorMessage: String? = null,
    ) : HomeUiState

    data class Error(
        val message: String,
    ) : HomeUiState
}

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val homeRepository: HomeRepository,
        private val downloadRepository: DownloadRepository? = null,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
        val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

        init {
            refresh()
        }

        fun removeFromContinueWatching(itemId: String) {
            val currentLoaded = _uiState.value as? HomeUiState.Loaded ?: return
            val updated =
                currentLoaded.shelves.copy(
                    continueWatching = currentLoaded.shelves.continueWatching.filterNot { it.id == itemId },
                )
            _uiState.value = if (updated.isEmpty) HomeUiState.Empty else currentLoaded.copy(shelves = updated)
        }

        fun removeFromContinueReading(bookId: String) {
            val currentLoaded = _uiState.value as? HomeUiState.Loaded ?: return
            val updated =
                currentLoaded.shelves.copy(
                    continueReading = currentLoaded.shelves.continueReading.filterNot { it.id == bookId },
                )
            _uiState.value = if (updated.isEmpty) HomeUiState.Empty else currentLoaded.copy(shelves = updated)
        }

        fun refresh() {
            val currentLoaded = _uiState.value as? HomeUiState.Loaded
            if (currentLoaded != null) {
                _uiState.value =
                    currentLoaded.copy(
                        isRefreshing = true,
                        refreshErrorMessage = null,
                    )
            } else {
                _uiState.value = HomeUiState.Loading
            }
            viewModelScope.launch {
                if (currentLoaded == null) {
                    val cached = homeRepository.getCachedHomeShelves()
                    if (cached != null && !cached.isEmpty) {
                        _uiState.value = HomeUiState.Loaded(shelves = cached, isRefreshing = true)
                    }
                }
                homeRepository
                    .getHomeShelves()
                    .onSuccess { shelves ->
                        _uiState.value =
                            if (shelves.isEmpty) {
                                HomeUiState.Empty
                            } else {
                                HomeUiState.Loaded(
                                    shelves = shelves,
                                    isRefreshing = false,
                                    refreshErrorMessage = null,
                                )
                            }
                    }.onFailure { error ->
                        val message = error.toUiMessage().resolve(uiStrings)
                        val loaded = _uiState.value as? HomeUiState.Loaded
                        if (loaded != null) {
                            _uiState.value =
                                loaded.copy(
                                    isRefreshing = false,
                                    refreshErrorMessage = message,
                                )
                        } else {
                            val offlineShelves = buildOfflineShelves()
                            _uiState.value =
                                if (offlineShelves != null && !offlineShelves.isEmpty) {
                                    HomeUiState.Loaded(
                                        shelves = offlineShelves,
                                        isRefreshing = false,
                                        refreshErrorMessage = message,
                                    )
                                } else {
                                    HomeUiState.Error(message)
                                }
                        }
                    }
            }
        }

        private suspend fun buildOfflineShelves(): HomeShelves? {
            val completed =
                downloadRepository
                    ?.observeAllDownloads()
                    ?.first()
                    ?.filter { it.isCompleted }
                    .orEmpty()
            if (completed.isEmpty()) return null
            val movies =
                completed
                    .filter { it.mediaType == DownloadMediaType.VIDEO && it.parentId == null }
                    .map { it.toSummary(MediaItemType.MOVIE) }
            val episodes =
                completed
                    .filter { it.mediaType == DownloadMediaType.VIDEO && it.parentId != null }
                    .map { it.toSummary(MediaItemType.EPISODE) }
            val books =
                completed
                    .filter { it.mediaType == DownloadMediaType.BOOK }
                    .map { it.toSummary(MediaItemType.BOOK) }
            return HomeShelves(
                continueWatching = movies,
                nextUp = episodes,
                continueReading = books,
            ).takeUnless { it.isEmpty }
        }

        private fun DownloadedItem.toSummary(type: MediaItemType): MediaItemSummary =
            MediaItemSummary(
                id = itemId,
                title = title,
                subtitle = subtitle ?: seriesTitle,
                type = type,
                imageUrl =
                    localArtworkPath
                        ?.takeIf { File(it).exists() }
                        ?.let { File(it).toFileUriString() }
                        ?: remoteArtworkUrl,
                runtimeSeconds = (durationMs / 1_000L).toInt().takeIf { it > 0 },
                libraryId = libraryId,
                libraryName = libraryName,
            )
    }
