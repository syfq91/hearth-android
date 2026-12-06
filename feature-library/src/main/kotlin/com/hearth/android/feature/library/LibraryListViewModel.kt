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
            _uiState.value = LibraryListUiState.Loading
            viewModelScope.launch {
                libraryRepository
                    .getLibraries()
                    .onSuccess { libraries ->
                        _uiState.value =
                            if (libraries.isEmpty()) {
                                LibraryListUiState.Empty
                            } else {
                                LibraryListUiState.Loaded(libraries)
                            }
                    }.onFailure { error ->
                        _uiState.value =
                            LibraryListUiState.Error(
                                error.localizedMessage ?: "Unknown error",
                            )
                    }
            }
        }
    }
