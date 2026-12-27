package com.hearth.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.ServerConfigStore
import com.hearth.android.core.api.ServerConnectionRepository
import com.hearth.android.core.api.ServerUrlValidator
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
    val localUrlInput: String = "",
    val allowCleartext: Boolean = false,
    val isConnecting: Boolean = false,
    val result: ServerConnectionResult? = null,
) {
    val isServerUrlError: Boolean
        get() =
            result is ServerConnectionResult.InvalidUrl ||
                (result is ServerConnectionResult.CleartextNotAllowed && isCleartextInput(serverUrlInput))

    val isLocalUrlError: Boolean
        get() =
            result is ServerConnectionResult.InvalidLocalUrl ||
                (result is ServerConnectionResult.CleartextNotAllowed && isCleartextInput(localUrlInput))
}

private fun isCleartextInput(input: String): Boolean {
    val valid = ServerUrlValidator.validate(input) as? ServerUrlValidator.ValidationResult.Valid
    return valid != null && valid.isCleartext
}

@HiltViewModel
class ServerConnectionViewModel
    @Inject
    constructor(
        private val serverConnectionRepository: ServerConnectionRepository,
        serverConfigStore: ServerConfigStore,
    ) : ViewModel() {
        private val existingConfig = serverConfigStore.get()
        private var allowCleartextManuallySet = existingConfig?.allowCleartext == true

        private val _uiState =
            MutableStateFlow(
                existingConfig?.let { existing ->
                    ServerConnectionUiState(
                        serverUrlInput = existing.baseUrl,
                        localUrlInput = existing.localBaseUrl.orEmpty(),
                        allowCleartext = existing.allowCleartext,
                    )
                } ?: ServerConnectionUiState(),
            )
        val uiState: StateFlow<ServerConnectionUiState> = _uiState.asStateFlow()

        fun onUrlChanged(url: String) {
            _uiState.update { state ->
                state.copy(
                    serverUrlInput = url,
                    allowCleartext = updatedAllowCleartext(state.allowCleartext, url, state.localUrlInput),
                    result = null,
                )
            }
        }

        fun onLocalUrlChanged(url: String) {
            _uiState.update { state ->
                state.copy(
                    localUrlInput = url,
                    allowCleartext = updatedAllowCleartext(state.allowCleartext, state.serverUrlInput, url),
                    result = null,
                )
            }
        }

        fun onAllowCleartextChanged(allowed: Boolean) {
            allowCleartextManuallySet = true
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
                        localRawUrl = current.localUrlInput.trim().takeIf { it.isNotEmpty() },
                    )
                _uiState.update { it.copy(isConnecting = false, result = outcome) }
            }
        }

        private fun updatedAllowCleartext(
            currentAllowCleartext: Boolean,
            serverUrl: String,
            localUrl: String,
        ): Boolean =
            shouldAutoAllowCleartext(
                currentAllowCleartext = currentAllowCleartext,
                manuallySet = allowCleartextManuallySet,
                serverUrl = serverUrl,
                localUrl = localUrl,
            )
    }

internal fun shouldAutoAllowCleartext(
    currentAllowCleartext: Boolean,
    manuallySet: Boolean,
    serverUrl: String,
    localUrl: String,
): Boolean {
    if (manuallySet) return currentAllowCleartext
    return listOf(serverUrl, localUrl).any { input ->
        val valid = ServerUrlValidator.validate(input) as? ServerUrlValidator.ValidationResult.Valid
        valid != null && valid.isLocalIp && (!valid.hasExplicitScheme || valid.isCleartext)
    }
}
