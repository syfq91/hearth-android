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

        fun refresh() {
            _uiState.value = HomeUiState.Loading
            viewModelScope.launch {
                homeRepository
                    .getHomeShelves()
                    .onSuccess { shelves ->
                        _uiState.value =
                            if (shelves.isEmpty) {
                                HomeUiState.Empty
                            } else {
                                HomeUiState.Loaded(shelves)
                            }
                    }.onFailure { error ->
                        _uiState.value = HomeUiState.Error(error.localizedMessage ?: "Unknown error")
                    }
            }
        }
    }
