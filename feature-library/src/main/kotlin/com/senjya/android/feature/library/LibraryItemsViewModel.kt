package com.senjya.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.LibraryItemsRepository
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryFolderItem
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaItemSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.senjya.android.core.api.R as ApiR

data class LibraryItemsUiState(
    val library: Library? = null,
    val currentFolderPath: String? = null,
    val parentFolderPath: String? = null,
    val folders: List<LibraryFolderItem> = emptyList(),
    val items: List<MediaItemSummary> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val nextCursor: String? = null,
    val errorMessage: String? = null,
) {
    val isInsideFolder: Boolean
        get() = !currentFolderPath.isNullOrEmpty()
}

@HiltViewModel
class LibraryItemsViewModel
    @Inject
    constructor(
        private val repository: LibraryItemsRepository,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(LibraryItemsUiState())
        val uiState: StateFlow<LibraryItemsUiState> = _uiState.asStateFlow()

        private var browseByFolder: Boolean = false
        private var loadJob: Job? = null

        fun openLibrary(
            library: Library,
            browseByFolder: Boolean = library.type == LibraryType.BOOK,
        ) {
            val current = _uiState.value
            val hasLoadedContent = current.items.isNotEmpty() || current.folders.isNotEmpty()
            if (current.library?.id == library.id && this.browseByFolder == browseByFolder && hasLoadedContent) {
                return
            }
            this.browseByFolder = browseByFolder
            _uiState.value = LibraryItemsUiState(library = library, isLoading = true)
            if (browseByFolder) {
                loadFolder(library = library, folderPath = null)
            } else {
                loadFirstPage(library)
            }
        }

        fun openFolder(folder: LibraryFolderItem) {
            val library = _uiState.value.library ?: return
            if (!browseByFolder) return
            _uiState.value =
                LibraryItemsUiState(
                    library = library,
                    currentFolderPath = folder.path,
                    isLoading = true,
                )
            loadFolder(library = library, folderPath = folder.path)
        }

        fun navigateUp(): Boolean {
            val current = _uiState.value
            val library = current.library ?: return false
            if (!browseByFolder || !current.isInsideFolder) return false
            val targetPath = current.parentFolderPath?.takeIf { it.isNotEmpty() }
            _uiState.value =
                LibraryItemsUiState(
                    library = library,
                    currentFolderPath = targetPath,
                    isLoading = true,
                )
            loadFolder(library = library, folderPath = targetPath)
            return true
        }

        fun refresh() {
            val current = _uiState.value
            val library = current.library ?: return
            val targetPath = if (browseByFolder) current.currentFolderPath else null
            _uiState.value =
                LibraryItemsUiState(
                    library = library,
                    currentFolderPath = targetPath,
                    isLoading = true,
                )
            if (browseByFolder) {
                loadFolder(library = library, folderPath = targetPath)
            } else {
                loadFirstPage(library)
            }
        }

        fun loadNextPage() {
            val current = _uiState.value
            val library = current.library ?: return
            if (current.isLoading || current.isLoadingMore || !current.hasMore) return

            _uiState.update { it.copy(isLoadingMore = true, errorMessage = null) }
            viewModelScope.launch {
                val result =
                    if (browseByFolder) {
                        repository.getFolderItemsPage(
                            library = library,
                            folder = current.currentFolderPath,
                            cursor = current.nextCursor,
                        )
                    } else {
                        repository.getItemsPage(
                            library = library,
                            cursor = current.nextCursor,
                            offset = current.items.size,
                        )
                    }
                result
                    .onSuccess { page ->
                        _uiState.update { state ->
                            if (state.library?.id != library.id ||
                                state.currentFolderPath != current.currentFolderPath
                            ) {
                                return@update state
                            }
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
                                errorMessage = null,
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoadingMore = false,
                                errorMessage = error.toUiMessage(ApiR.string.error_could_not_load_more_items).resolve(uiStrings),
                            )
                        }
                    }
            }
        }

        private fun loadFolder(
            library: Library,
            folderPath: String?,
        ) {
            loadJob?.cancel()
            loadJob =
                viewModelScope.launch {
                    val (foldersResult, itemsResult) =
                        coroutineScope {
                            val foldersDeferred = async { repository.getFolders(library = library, path = folderPath) }
                            val itemsDeferred =
                                async {
                                    repository.getFolderItemsPage(
                                        library = library,
                                        folder = folderPath,
                                        cursor = null,
                                    )
                                }
                            foldersDeferred.await() to itemsDeferred.await()
                        }

                    val folders = foldersResult.getOrNull()?.folders.orEmpty()
                    val parentPath = foldersResult.getOrNull()?.parent
                    val page = itemsResult.getOrNull()
                    val error =
                        foldersResult.exceptionOrNull()
                            ?: itemsResult.exceptionOrNull()

                    _uiState.update { state ->
                        if (state.library?.id != library.id || state.currentFolderPath != folderPath) {
                            return@update state
                        }
                        state.copy(
                            parentFolderPath = parentPath,
                            folders = folders,
                            items = page?.items.orEmpty(),
                            isLoading = false,
                            hasMore = page?.hasMore == true,
                            nextCursor = page?.nextCursor,
                            errorMessage = error?.toUiMessage()?.resolve(uiStrings),
                        )
                    }
                }
        }

        private fun loadFirstPage(library: Library) {
            loadJob?.cancel()
            loadJob =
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
                                    errorMessage = error.toUiMessage().resolve(uiStrings),
                                )
                            }
                        }
                }
        }
    }
