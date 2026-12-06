package com.hearth.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.DownloadRepository
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadedItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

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
                downloadRepository.observeAllDownloads().collect { items ->
                    val bytesUsed = downloadRepository.totalBytesUsed()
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
