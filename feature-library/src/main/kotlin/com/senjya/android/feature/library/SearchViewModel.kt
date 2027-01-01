package com.senjya.android.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.SearchRepository
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.SearchResults
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SearchResultState {
    data object Idle : SearchResultState

    data object Loading : SearchResultState

    data class Empty(
        val query: String,
    ) : SearchResultState

    data class Loaded(
        val results: SearchResults,
    ) : SearchResultState

    data class Error(
        val message: String,
    ) : SearchResultState
}

data class SearchUiState(
    val query: String = "",
    val resultState: SearchResultState = SearchResultState.Idle,
)

@HiltViewModel
class SearchViewModel
    @Inject
    constructor(
        private val searchRepository: SearchRepository,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(SearchUiState())
        val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

        private var searchJob: Job? = null

        fun onQueryChanged(query: String) {
            _uiState.update { it.copy(query = query) }
            searchJob?.cancel()
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(resultState = SearchResultState.Idle) }
                return
            }
            searchJob =
                viewModelScope.launch {
                    delay(DEBOUNCE_MS)
                    executeSearch(trimmed)
                }
        }

        fun onSearchSubmitted() {
            searchJob?.cancel()
            val trimmed = _uiState.value.query.trim()
            if (trimmed.isEmpty()) {
                _uiState.update { it.copy(resultState = SearchResultState.Idle) }
                return
            }
            searchJob =
                viewModelScope.launch {
                    executeSearch(trimmed)
                }
        }

        private suspend fun executeSearch(query: String) {
            _uiState.update { it.copy(resultState = SearchResultState.Loading) }
            searchRepository
                .search(query)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(
                            resultState =
                                if (results.isEmpty) {
                                    SearchResultState.Empty(query)
                                } else {
                                    SearchResultState.Loaded(results)
                                },
                        )
                    }
                }.onFailure { error ->
                    _uiState.update {
                        it.copy(
                            resultState = SearchResultState.Error(error.toUiMessage().resolve(uiStrings)),
                        )
                    }
                }
        }

        private companion object {
            const val DEBOUNCE_MS = 350L
        }
    }
