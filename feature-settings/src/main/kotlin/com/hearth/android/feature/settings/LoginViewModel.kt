package com.hearth.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.AuthRepository
import com.hearth.android.core.api.ServerConfigStore
import com.hearth.android.core.model.LoginResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val rememberMe: Boolean = true,
    val isSigningIn: Boolean = false,
    val result: LoginResult? = null,
)

@HiltViewModel
class LoginViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
        serverConfigStore: ServerConfigStore,
    ) : ViewModel() {
        private val _uiState =
            MutableStateFlow(
                LoginUiState(
                    serverUrl = serverConfigStore.get()?.baseUrl.orEmpty(),
                ),
            )
        val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

        fun onUsernameChanged(username: String) {
            _uiState.update { it.copy(username = username, result = null) }
        }

        fun onPasswordChanged(password: String) {
            _uiState.update { it.copy(password = password, result = null) }
        }

        fun onRememberMeChanged(rememberMe: Boolean) {
            _uiState.update { it.copy(rememberMe = rememberMe) }
        }

        fun onSignInClicked() {
            val current = _uiState.value
            if (current.isSigningIn) return

            _uiState.update { it.copy(isSigningIn = true, result = null) }
            viewModelScope.launch {
                val outcome =
                    authRepository.login(
                        username = current.username,
                        password = current.password,
                        rememberMe = current.rememberMe,
                    )
                _uiState.update { state ->
                    state.copy(
                        isSigningIn = false,
                        password = if (outcome is LoginResult.Success) "" else state.password,
                        result = outcome,
                    )
                }
            }
        }
    }
