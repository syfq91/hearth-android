package com.hearth.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.LibraryItemsRepository
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.MediaItemSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryItemsUiState(
    val library: Library? = null,
    val items: List<MediaItemSummary> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val nextCursor: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class LibraryItemsViewModel
    @Inject
    constructor(
        private val repository: LibraryItemsRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(LibraryItemsUiState())
        val uiState: StateFlow<LibraryItemsUiState> = _uiState.asStateFlow()

        fun openLibrary(library: Library) {
            if (_uiState.value.library?.id == library.id && _uiState.value.items.isNotEmpty()) {
                return
            }
            _uiState.value = LibraryItemsUiState(library = library, isLoading = true)
            loadFirstPage(library)
        }

        fun refresh() {
            val library = _uiState.value.library ?: return
            _uiState.value = LibraryItemsUiState(library = library, isLoading = true)
            loadFirstPage(library)
        }

        fun loadNextPage() {
            val current = _uiState.value
            val library = current.library ?: return
            if (current.isLoading || current.isLoadingMore || !current.hasMore) return

            _uiState.update { it.copy(isLoadingMore = true) }
            viewModelScope.launch {
                repository
                    .getItemsPage(
                        library = library,
                        cursor = current.nextCursor,
                        offset = current.items.size,
                    ).onSuccess { page ->
                        _uiState.update { state ->
                            val existingIds =
                                state.items
                                    .asSequence()
                                    .map { it.id }
                                    .toHashSet()
                            val merged = state.items + page.items.filterNot { it.id in existingIds }
                            state.copy(
                                items = merged,
                                isLoadingMore = false,
                                hasMore = page.hasMore,
                                nextCursor = page.nextCursor,
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoadingMore = false,
                                errorMessage = error.localizedMessage ?: "Failed to load more items",
                            )
                        }
                    }
            }
        }

        private fun loadFirstPage(library: Library) {
            viewModelScope.launch {
                if (_uiState.value.items.isEmpty()) {
                    val cached = repository.getCachedFirstPage(library)
                    if (cached != null && cached.items.isNotEmpty()) {
                        _uiState.update { state ->
                            if (state.library?.id == library.id && state.items.isEmpty()) {
                                state.copy(
                                    items = cached.items,
                                    hasMore = cached.hasMore,
                                    nextCursor = cached.nextCursor,
                                )
                            } else {
                                state
                            }
                        }
                    }
                }
                repository
                    .getItemsPage(library = library)
                    .onSuccess { page ->
                        _uiState.update {
                            it.copy(
                                items = page.items,
                                isLoading = false,
                                hasMore = page.hasMore,
                                nextCursor = page.nextCursor,
                                errorMessage = null,
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.localizedMessage ?: "Unknown error",
                            )
                        }
                    }
            }
        }
    }
