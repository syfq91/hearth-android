package com.senjya.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.AuthRepository
import com.senjya.android.core.api.NoOpServerReconnectCoordinator
import com.senjya.android.core.api.ServerConfigStore
import com.senjya.android.core.api.ServerReconnectCoordinator
import com.senjya.android.core.model.AuthState
import com.senjya.android.core.model.UserSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AppEntryState {
    data object Loading : AppEntryState

    data object NeedsServer : AppEntryState

    data object NeedsAuth : AppEntryState

    data class Ready(
        val user: UserSession,
    ) : AppEntryState
}

@HiltViewModel
class AppSessionViewModel
    @Inject
    constructor(
        serverConfigStore: ServerConfigStore,
        private val authRepository: AuthRepository,
        private val reconnectCoordinator: ServerReconnectCoordinator,
    ) : ViewModel() {
        constructor(
            serverConfigStore: ServerConfigStore,
            authRepository: AuthRepository,
        ) : this(
            serverConfigStore = serverConfigStore,
            authRepository = authRepository,
            reconnectCoordinator = NoOpServerReconnectCoordinator,
        )

        private val editingServer = MutableStateFlow(false)

        val isReconnecting: StateFlow<Boolean> = reconnectCoordinator.isReconnecting

        val entryState: StateFlow<AppEntryState> =
            combine(
                serverConfigStore.serverConfig,
                authRepository.authState,
                editingServer,
            ) { serverConfig, authState, isEditingServer ->
                when {
                    serverConfig == null || isEditingServer -> AppEntryState.NeedsServer
                    else ->
                        when (authState) {
                            AuthState.Loading -> AppEntryState.Loading
                            AuthState.Unauthenticated -> AppEntryState.NeedsAuth
                            is AuthState.Authenticated -> AppEntryState.Ready(authState.user)
                        }
                }
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = AppEntryState.Loading,
            )

        init {
            reconnectCoordinator.startMonitoring()
            viewModelScope.launch {
                authRepository.restoreSession()
            }
        }

        fun onAppStarted(): Boolean = reconnectCoordinator.onForegroundResume()

        fun onAppStopped() {
            reconnectCoordinator.onBackgrounded()
        }

        fun onServerConnected() {
            editingServer.value = false
            viewModelScope.launch {
                authRepository.restoreSession()
            }
        }

        fun onChangeServerRequested() {
            editingServer.value = true
        }
    }
