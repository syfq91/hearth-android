package com.hearth.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.DownloadRepository
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DownloadLibraryGroup(
    val mediaType: DownloadMediaType,
    val itemCount: Int,
    val totalBytes: Long,
)

data class DownloadsUiState(
    val items: List<DownloadedItem> = emptyList(),
    val totalBytesUsed: Long = 0L,
) {
    val videos: List<DownloadedItem>
        get() = items.filter { it.mediaType == DownloadMediaType.VIDEO }

    val musicTracks: List<DownloadedItem>
        get() = items.filter { it.mediaType == DownloadMediaType.MUSIC_TRACK }

    val books: List<DownloadedItem>
        get() = items.filter { it.mediaType == DownloadMediaType.BOOK }

    val libraryGroups: List<DownloadLibraryGroup>
        get() =
            listOf(
                DownloadMediaType.VIDEO to videos,
                DownloadMediaType.MUSIC_TRACK to musicTracks,
                DownloadMediaType.BOOK to books,
            ).mapNotNull { (type, groupItems) ->
                if (groupItems.isEmpty()) {
                    null
                } else {
                    DownloadLibraryGroup(
                        mediaType = type,
                        itemCount = groupItems.size,
                        totalBytes = groupItems.sumOf { it.totalBytes.coerceAtLeast(0L) },
                    )
                }
            }

    fun itemsFor(mediaType: DownloadMediaType): List<DownloadedItem> =
        when (mediaType) {
            DownloadMediaType.VIDEO -> videos
            DownloadMediaType.MUSIC_TRACK -> musicTracks
            DownloadMediaType.BOOK -> books
        }
}

@HiltViewModel
class DownloadsViewModel
    @Inject
    constructor(
        private val downloadRepository: DownloadRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(DownloadsUiState())
        val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

        init {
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
                    _uiState.update {
                        it.copy(
                            items = items,
                            totalBytesUsed = bytesUsed,
                        )
                    }
                }
            }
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
