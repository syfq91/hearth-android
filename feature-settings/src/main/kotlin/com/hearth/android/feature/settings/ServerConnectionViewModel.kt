package com.hearth.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.ServerConfigStore
import com.hearth.android.core.api.ServerConnectionRepository
import com.hearth.android.core.model.ServerConnectionResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ServerConnectionUiState(
    val serverUrlInput: String = "",
    val allowCleartext: Boolean = false,
    val isConnecting: Boolean = false,
    val result: ServerConnectionResult? = null,
)

@HiltViewModel
class ServerConnectionViewModel
    @Inject
    constructor(
        private val serverConnectionRepository: ServerConnectionRepository,
        serverConfigStore: ServerConfigStore,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                serverConfigStore.get()?.let { existing ->
                    ServerConnectionUiState(
                        serverUrlInput = existing.baseUrl,
                        allowCleartext = existing.allowCleartext,
                    )
                } ?: ServerConnectionUiState(),
            )
        val uiState: StateFlow<ServerConnectionUiState> = _uiState.asStateFlow()

        fun onUrlChanged(url: String) {
            _uiState.update { it.copy(serverUrlInput = url, result = null) }
        }

        fun onAllowCleartextChanged(allowed: Boolean) {
            _uiState.update { it.copy(allowCleartext = allowed, result = null) }
        }

        fun onConnectClicked() {
            val current = _uiState.value
            if (current.isConnecting) return

            _uiState.update { it.copy(isConnecting = true, result = null) }
            viewModelScope.launch {
                val outcome =
                    serverConnectionRepository.connect(
                        rawUrl = current.serverUrlInput,
                        allowCleartext = current.allowCleartext,
                    )
                _uiState.update { it.copy(isConnecting = false, result = outcome) }
            }
        }
    }
