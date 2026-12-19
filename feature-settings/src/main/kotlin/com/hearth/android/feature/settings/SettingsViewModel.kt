package com.hearth.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.AuthRepository
import com.hearth.android.core.api.DownloadNetworkPolicy
import com.hearth.android.core.api.DownloadPreferences
import com.hearth.android.core.api.DownloadPreferencesStore
import com.hearth.android.core.api.InMemoryDownloadPreferencesStore
import com.hearth.android.core.api.InMemoryPlaybackPreferencesStore
import com.hearth.android.core.api.PlaybackPreferences
import com.hearth.android.core.api.PlaybackPreferencesStore
import com.hearth.android.core.api.ServerConfigStore
import com.hearth.android.core.api.ServerVersionWarning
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
    val serverVersionWarning: String? = null,
    val allowCleartext: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val autoLandscapeVideo: Boolean = true,
    val isSigningOut: Boolean = false,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
        private val serverConfigStore: ServerConfigStore,
        private val downloadPreferencesStore: DownloadPreferencesStore = InMemoryDownloadPreferencesStore(),
        private val playbackPreferencesStore: PlaybackPreferencesStore = InMemoryPlaybackPreferencesStore(),
        private val downloadNetworkPolicy: DownloadNetworkPolicy,
    ) : ViewModel() {
        private val signingOut = MutableStateFlow(false)

        val uiState: StateFlow<SettingsUiState> =
            combine(
                authRepository.authState,
                serverConfigStore.serverConfig,
                downloadPreferencesStore.preferences,
                playbackPreferencesStore.preferences,
                signingOut,
            ) { authState, serverConfig, downloadPrefs: DownloadPreferences, playbackPrefs: PlaybackPreferences, isSigningOut ->
                val user = (authState as? AuthState.Authenticated)?.user
                SettingsUiState(
                    username = user?.username.orEmpty(),
                    role = user?.role.orEmpty(),
                    serverUrl = serverConfig?.baseUrl.orEmpty(),
                    serverVersion = serverConfig?.serverVersion,
                    serverVersionWarning =
                        ServerVersionWarning.evaluate(serverConfig?.serverVersion, serverConfig?.apiVersion),
                    allowCleartext = serverConfig?.allowCleartext == true,
                    wifiOnlyDownloads = downloadPrefs.wifiOnly,
                    autoLandscapeVideo = playbackPrefs.autoLandscapeVideo,
                    isSigningOut = isSigningOut,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = SettingsUiState(),
            )

        fun onWifiOnlyDownloadsChanged(wifiOnly: Boolean) {
            downloadPreferencesStore.setWifiOnly(wifiOnly)
            viewModelScope.launch {
                downloadNetworkPolicy.reapplyWifiOnlyPolicy()
            }
        }

        fun onAutoLandscapeVideoChanged(enabled: Boolean) {
            playbackPreferencesStore.setAutoLandscapeVideo(enabled)
        }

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
