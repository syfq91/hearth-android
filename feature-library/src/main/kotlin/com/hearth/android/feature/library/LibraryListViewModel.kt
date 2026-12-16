package com.hearth.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.LibraryRepository
import com.hearth.android.core.model.Library
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface LibraryListUiState {
    data object Loading : LibraryListUiState

    data object Empty : LibraryListUiState

    data class Loaded(
        val libraries: List<Library>,
        val isRefreshing: Boolean = false,
        val refreshErrorMessage: String? = null,
    ) : LibraryListUiState

    data class Error(
        val message: String,
    ) : LibraryListUiState
}

@HiltViewModel
class LibraryListViewModel
    @Inject
    constructor(
        private val libraryRepository: LibraryRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow<LibraryListUiState>(LibraryListUiState.Loading)
        val uiState: StateFlow<LibraryListUiState> = _uiState.asStateFlow()

        init {
            refresh()
        }

        fun refresh() {
            val currentLoaded = _uiState.value as? LibraryListUiState.Loaded
            if (currentLoaded != null) {
                _uiState.value =
                    currentLoaded.copy(
                        isRefreshing = true,
                        refreshErrorMessage = null,
                    )
            } else {
                _uiState.value = LibraryListUiState.Loading
            }
            viewModelScope.launch {
                if (currentLoaded == null) {
                    val cached = libraryRepository.getCachedLibraries()
                    if (!cached.isNullOrEmpty()) {
                        _uiState.value = LibraryListUiState.Loaded(libraries = cached, isRefreshing = true)
                    }
                }
                libraryRepository
                    .getLibraries()
                    .onSuccess { libraries ->
                        _uiState.value =
                            if (libraries.isEmpty()) {
                                LibraryListUiState.Empty
                            } else {
                                LibraryListUiState.Loaded(
                                    libraries = libraries,
                                    isRefreshing = false,
                                    refreshErrorMessage = null,
                                )
                            }
                    }.onFailure { error ->
                        val message = error.localizedMessage ?: "Unknown error"
                        val loaded = _uiState.value as? LibraryListUiState.Loaded
                        _uiState.value =
                            if (loaded != null) {
                                loaded.copy(
                                    isRefreshing = false,
                                    refreshErrorMessage = message,
                                )
                            } else {
                                LibraryListUiState.Error(message)
                            }
                    }
            }
        }
    }
