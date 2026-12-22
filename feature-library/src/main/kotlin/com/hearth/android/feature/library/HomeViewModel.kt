package com.hearth.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.HomeRepository
import com.hearth.android.core.model.HomeShelves
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
                        val message = error.localizedMessage ?: "Unknown error"
                        val loaded = _uiState.value as? HomeUiState.Loaded
                        _uiState.value =
                            if (loaded != null) {
                                loaded.copy(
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
