package com.hearth.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.DetailRepository
import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ItemDetailUiState(
    val isLoading: Boolean = false,
    val detail: MediaDetail? = null,
    val selectedSeasonId: String? = null,
    val episodes: List<EpisodeInfo> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class ItemDetailViewModel
    @Inject
    constructor(
        private val detailRepository: DetailRepository,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(ItemDetailUiState())
        val uiState: StateFlow<ItemDetailUiState> = _uiState.asStateFlow()

        private var lastItemId: String? = null
        private var lastItemType: MediaItemType = MediaItemType.UNKNOWN

        fun load(
            itemId: String,
            type: MediaItemType,
        ) {
            lastItemId = itemId
            lastItemType = type
            _uiState.value = ItemDetailUiState(isLoading = true)
            viewModelScope.launch {
                detailRepository.getDetail(itemId, type)
                    .onSuccess { detail ->
                        val firstSeasonId = (detail as? MediaDetail.Series)?.seasons?.firstOrNull()?.id
                        _uiState.value =
                            ItemDetailUiState(
                                isLoading = false,
                                detail = detail,
                                selectedSeasonId = firstSeasonId,
                            )
                        if (firstSeasonId != null) {
                            loadEpisodes(firstSeasonId)
                        }
                    }
                    .onFailure { error ->
                        _uiState.value =
                            ItemDetailUiState(
                                isLoading = false,
                                errorMessage = error.localizedMessage ?: "Unknown error",
                            )
                    }
            }
        }

        fun retry() {
            val id = lastItemId ?: return
            load(id, lastItemType)
        }

        fun selectSeason(seasonId: String) {
            if (_uiState.value.selectedSeasonId == seasonId) return
            _uiState.update { it.copy(selectedSeasonId = seasonId, episodes = emptyList()) }
            loadEpisodes(seasonId)
        }

        fun toggleFavorite(onUpdated: () -> Unit = {}) {
            val detail = _uiState.value.detail ?: return
            if (detail is MediaDetail.Book) return
            val targetFavorite = !detail.isFavorite
            _uiState.update { it.copy(detail = detail.withFavorite(targetFavorite)) }
            viewModelScope.launch {
                detailRepository.setFavorite(detail.id, targetFavorite)
                    .onSuccess { confirmed ->
                        _uiState.update { state ->
                            state.copy(detail = state.detail?.withFavorite(confirmed))
                        }
                        onUpdated()
                    }
                    .onFailure {
                        _uiState.update { state ->
                            state.copy(detail = state.detail?.withFavorite(!targetFavorite))
                        }
                    }
            }
        }

        private fun MediaDetail.withFavorite(favorite: Boolean): MediaDetail =
            when (this) {
                is MediaDetail.Movie -> copy(isFavorite = favorite)
                is MediaDetail.Series -> copy(isFavorite = favorite)
                is MediaDetail.Album -> copy(isFavorite = favorite)
                is MediaDetail.Book -> this
            }

        private fun loadEpisodes(seasonId: String) {
            _uiState.update { it.copy(isLoadingEpisodes = true) }
            viewModelScope.launch {
                detailRepository.getSeasonEpisodes(seasonId)
                    .onSuccess { episodes ->
                        _uiState.update {
                            it.copy(
                                isLoadingEpisodes = false,
                                episodes = episodes,
                            )
                        }
                    }
                    .onFailure {
                        _uiState.update { it.copy(isLoadingEpisodes = false) }
                    }
            }
        }
    }
