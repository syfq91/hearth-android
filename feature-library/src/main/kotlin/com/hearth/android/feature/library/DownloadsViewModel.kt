package com.hearth.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.DownloadRepository
import com.hearth.android.core.api.LibraryRepository
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Downloaded items belonging to a single Hearth library (or a media-type fallback group
 * for downloads created before library metadata was stored).
 */
data class DownloadedLibraryGroup(
    val key: String,
    val libraryId: String?,
    val libraryName: String?,
    val fallbackMediaType: DownloadMediaType?,
    val libraryType: LibraryType,
    val items: List<DownloadedItem>,
) {
    val totalBytes: Long
        get() = items.sumOf { it.totalBytes.coerceAtLeast(0L) }
}

private fun DownloadedItem.fallbackLibraryType(): LibraryType =
    when (mediaType) {
        DownloadMediaType.VIDEO -> LibraryType.MOVIE
        DownloadMediaType.MUSIC_TRACK -> LibraryType.MUSIC
        DownloadMediaType.BOOK -> LibraryType.BOOK
    }

/**
 * Groups downloaded items by Hearth server library, omitting libraries with no downloads.
 * Legacy items without a stored [DownloadedItem.libraryId] are grouped by [DownloadMediaType].
 * Groups matching [libraries] appear in server library order, followed by unmatched/fallback groups.
 */
fun groupDownloadsByLibrary(
    items: List<DownloadedItem>,
    libraries: List<Library> = emptyList(),
): List<DownloadedLibraryGroup> {
    if (items.isEmpty()) return emptyList()
    val librariesById = libraries.associateBy { it.id }
    val libraryOrder = libraries.mapIndexed { index, lib -> lib.id to index }.toMap()

    return items
        .groupBy { item ->
            val libId = item.libraryId?.takeIf { it.isNotBlank() }
            if (libId != null) {
                "lib:$libId"
            } else {
                "type:${item.mediaType.name}"
            }
        }.map { (key, groupItems) ->
            val first = groupItems.first()
            val libId = first.libraryId?.takeIf { it.isNotBlank() }
            val matchedLibrary = libId?.let { librariesById[it] }
            DownloadedLibraryGroup(
                key = key,
                libraryId = libId,
                libraryName = matchedLibrary?.name ?: groupItems.firstNotNullOfOrNull { it.libraryName?.takeIf(String::isNotBlank) },
                fallbackMediaType = if (libId == null) first.mediaType else null,
                libraryType = matchedLibrary?.type ?: first.fallbackLibraryType(),
                items = groupItems,
            )
        }.sortedWith(
            compareBy(
                { group -> group.libraryId?.let { libraryOrder[it] } ?: Int.MAX_VALUE },
                { group -> group.libraryName.orEmpty() },
                { group -> group.key },
            ),
        )
}

data class DownloadsUiState(
    val items: List<DownloadedItem> = emptyList(),
    val libraries: List<Library> = emptyList(),
    val totalBytesUsed: Long = 0L,
    val selectedLibraryKey: String? = null,
) {
    val libraryGroups: List<DownloadedLibraryGroup>
        get() = groupDownloadsByLibrary(items = items, libraries = libraries)

    val selectedLibrary: DownloadedLibraryGroup?
        get() = selectedLibraryKey?.let { key -> libraryGroups.firstOrNull { it.key == key } }

    val videos: List<DownloadedItem>
        get() = items.filter { it.mediaType == DownloadMediaType.VIDEO }

    val musicTracks: List<DownloadedItem>
        get() = items.filter { it.mediaType == DownloadMediaType.MUSIC_TRACK }

    val books: List<DownloadedItem>
        get() = items.filter { it.mediaType == DownloadMediaType.BOOK }
}

@HiltViewModel
class DownloadsViewModel
    @Inject
    constructor(
        private val downloadRepository: DownloadRepository,
        private val libraryRepository: LibraryRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(DownloadsUiState())
        val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

        init {
            viewModelScope.launch {
                val cached = libraryRepository.getCachedLibraries().orEmpty()
                if (cached.isNotEmpty()) {
                    _uiState.update { it.copy(libraries = cached) }
                }
                libraryRepository.getLibraries().onSuccess { remote ->
                    _uiState.update { it.copy(libraries = remote) }
                }
            }
            viewModelScope.launch {
                var lastSignature: List<Pair<String, DownloadStatus>>? = null
                downloadRepository.observeAllDownloads().collect { items ->
                    // Progress writes fire the flow twice a second; walking the
                    // downloads directory for every tick is unnecessary. Only
                    // recompute disk usage when the item set or a status changes.
                    val signature = items.map { it.itemId to it.status }
                    val bytesUsed =
                        if (signature != lastSignature) {
                            lastSignature = signature
                            downloadRepository.totalBytesUsed()
                        } else {
                            _uiState.value.totalBytesUsed
                        }
                    _uiState.update { current ->
                        val updatedGroups = groupDownloadsByLibrary(items = items, libraries = current.libraries)
                        val validSelection =
                            current.selectedLibraryKey?.takeIf { key ->
                                updatedGroups.any { it.key == key }
                            }
                        current.copy(
                            items = items,
                            totalBytesUsed = bytesUsed,
                            selectedLibraryKey = validSelection,
                        )
                    }
                }
            }
        }

        fun selectLibrary(libraryKey: String) {
            _uiState.update { current ->
                if (current.libraryGroups.any { it.key == libraryKey }) {
                    current.copy(selectedLibraryKey = libraryKey)
                } else {
                    current
                }
            }
        }

        fun clearSelectedLibrary() {
            _uiState.update { it.copy(selectedLibraryKey = null) }
        }

        fun retry(itemId: String) {
            viewModelScope.launch {
                downloadRepository.retryDownload(itemId)
            }
        }

        fun delete(itemId: String) {
            viewModelScope.launch {
                downloadRepository.cancelOrDeleteDownload(itemId)
            }
        }

        fun clearAll() {
            viewModelScope.launch {
                downloadRepository.clearAllDownloads()
            }
        }
    }
