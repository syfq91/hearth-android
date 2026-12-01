package com.hearth.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.AuthRepository
import com.hearth.android.core.api.ServerConfigStore
import com.hearth.android.core.model.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val username: String = "",
    val role: String = "",
    val serverUrl: String = "",
    val serverVersion: String? = null,
    val allowCleartext: Boolean = false,
    val isSigningOut: Boolean = false,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
        private val serverConfigStore: ServerConfigStore,
    ) : ViewModel() {
        private val signingOut = MutableStateFlow(false)

        val uiState: StateFlow<SettingsUiState> =
            combine(
                authRepository.authState,
                serverConfigStore.serverConfig,
                signingOut,
            ) { authState, serverConfig, isSigningOut ->
                val user = (authState as? AuthState.Authenticated)?.user
                SettingsUiState(
                    username = user?.username.orEmpty(),
                    role = user?.role.orEmpty(),
                    serverUrl = serverConfig?.baseUrl.orEmpty(),
                    serverVersion = serverConfig?.serverVersion,
                    allowCleartext = serverConfig?.allowCleartext == true,
                    isSigningOut = isSigningOut,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = SettingsUiState(),
            )

        fun onSignOutClicked() {
            if (signingOut.value) return
            signingOut.value = true
            viewModelScope.launch {
                try {
                    authRepository.logout()
                } finally {
                    signingOut.value = false
                }
            }
        }

        fun onChangeServerClicked() {
            if (signingOut.value) return
            signingOut.value = true
            viewModelScope.launch {
                try {
                    authRepository.logout()
                    serverConfigStore.clear()
                } finally {
                    signingOut.value = false
                }
            }
        }
    }
