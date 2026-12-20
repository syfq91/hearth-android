package com.hearth.android.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hearth.android.core.api.AppUpdateRepository
import com.hearth.android.core.api.AppUpdateStatus
import com.hearth.android.core.api.AppUpdateVariant
import com.hearth.android.core.api.AuthRepository
import com.hearth.android.core.api.DownloadNetworkPolicy
import com.hearth.android.core.api.DownloadPreferences
import com.hearth.android.core.api.DownloadPreferencesStore
import com.hearth.android.core.api.InMemoryDownloadPreferencesStore
import com.hearth.android.core.api.InMemoryPlaybackPreferencesStore
import com.hearth.android.core.api.InMemoryUpdatePreferencesStore
import com.hearth.android.core.api.NoOpAppUpdateRepository
import com.hearth.android.core.api.PlaybackPreferences
import com.hearth.android.core.api.PlaybackPreferencesStore
import com.hearth.android.core.api.ServerConfigStore
import com.hearth.android.core.api.ServerVersionWarning
import com.hearth.android.core.api.UpdatePreferences
import com.hearth.android.core.api.UpdatePreferencesStore
import com.hearth.android.core.model.AuthState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SettingsUiState(
    val username: String = "",
    val role: String = "",
    val serverUrl: String = "",
    val localServerUrl: String = "",
    val serverVersion: String? = null,
    val serverVersionWarning: String? = null,
    val allowCleartext: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val autoLandscapeVideo: Boolean = true,
    val autoCheckUpdatesDaily: Boolean = false,
    val latestAvailableUpdateVersion: String? = null,
    val updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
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
        private val updatePreferencesStore: UpdatePreferencesStore = InMemoryUpdatePreferencesStore(),
        private val appUpdateRepository: AppUpdateRepository = NoOpAppUpdateRepository(),
    ) : ViewModel() {
        private val signingOut = MutableStateFlow(false)
        private val updateStatus = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)

        val uiState: StateFlow<SettingsUiState> =
            combine(
                combine(
                    authRepository.authState,
                    serverConfigStore.serverConfig,
                    downloadPreferencesStore.preferences,
                    playbackPreferencesStore.preferences,
                ) { authState, serverConfig, downloadPrefs: DownloadPreferences, playbackPrefs: PlaybackPreferences ->
                    Triple(authState to serverConfig, downloadPrefs, playbackPrefs)
                },
                updatePreferencesStore.preferences,
                signingOut,
                updateStatus,
            ) { base, updatePrefs: UpdatePreferences, isSigningOut, currentUpdateStatus ->
                val (authAndServer, downloadPrefs, playbackPrefs) = base
                val (authState, serverConfig) = authAndServer
                val user = (authState as? AuthState.Authenticated)?.user
                SettingsUiState(
                    username = user?.username.orEmpty(),
                    role = user?.role.orEmpty(),
                    serverUrl = serverConfig?.baseUrl.orEmpty(),
                    localServerUrl = serverConfig?.localBaseUrl.orEmpty(),
                    serverVersion = serverConfig?.serverVersion,
                    serverVersionWarning =
                        ServerVersionWarning.evaluate(serverConfig?.serverVersion, serverConfig?.apiVersion),
                    allowCleartext = serverConfig?.allowCleartext == true,
                    wifiOnlyDownloads = downloadPrefs.wifiOnly,
                    autoLandscapeVideo = playbackPrefs.autoLandscapeVideo,
                    autoCheckUpdatesDaily = updatePrefs.autoCheckDaily,
                    latestAvailableUpdateVersion = updatePrefs.latestAvailableVersion,
                    updateStatus = currentUpdateStatus,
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

        fun onAutoCheckUpdatesDailyChanged(enabled: Boolean) {
            updatePreferencesStore.setAutoCheckDaily(enabled)
        }

        fun onCheckForUpdateClicked(
            currentVersion: String,
            variant: AppUpdateVariant,
            supportedAbis: List<String>,
        ) {
            if (updateStatus.value is AppUpdateStatus.Checking || updateStatus.value is AppUpdateStatus.Downloading) {
                return
            }
            updateStatus.value = AppUpdateStatus.Checking
            viewModelScope.launch {
                appUpdateRepository
                    .checkForUpdate(currentVersion, variant, supportedAbis)
                    .onSuccess { info ->
                        updatePreferencesStore.setLastCheckResult(
                            checkedAtMs = System.currentTimeMillis(),
                            latestAvailableVersion = info?.versionName,
                        )
                        updateStatus.value = if (info != null) AppUpdateStatus.Available(info) else AppUpdateStatus.UpToDate
                    }.onFailure { error ->
                        updateStatus.value = AppUpdateStatus.Error(error.localizedMessage ?: "Failed to check updates")
                    }
            }
        }

        fun onDownloadUpdateClicked(targetDir: File) {
            val info =
                when (val current = updateStatus.value) {
                    is AppUpdateStatus.Available -> current.info
                    else -> return
                }
            updateStatus.value = AppUpdateStatus.Downloading(info, progress = null)
            viewModelScope.launch {
                appUpdateRepository
                    .downloadUpdate(
                        info = info,
                        targetDir = targetDir,
                        onProgress = { progress ->
                            updateStatus.value = AppUpdateStatus.Downloading(info, progress)
                        },
                    ).onSuccess { file ->
                        updateStatus.value = AppUpdateStatus.ReadyToInstall(info, file.absolutePath)
                    }.onFailure { error ->
                        updateStatus.value = AppUpdateStatus.Error(error.localizedMessage ?: "Failed to download update")
                    }
            }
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
