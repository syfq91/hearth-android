package com.senjya.android.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.senjya.android.core.api.AppThemeMode
import com.senjya.android.core.api.AppUpdateRepository
import com.senjya.android.core.api.AppUpdateStatus
import com.senjya.android.core.api.AppUpdateVariant
import com.senjya.android.core.api.AuthRepository
import com.senjya.android.core.api.DownloadNetworkPolicy
import com.senjya.android.core.api.DownloadPreferences
import com.senjya.android.core.api.DownloadPreferencesStore
import com.senjya.android.core.api.PlaybackPreferences
import com.senjya.android.core.api.PlaybackPreferencesStore
import com.senjya.android.core.api.ServerConfigStore
import com.senjya.android.core.api.ServerConnectionRepository
import com.senjya.android.core.api.ServerVersionWarning
import com.senjya.android.core.api.SmartDownloadsPolicy
import com.senjya.android.core.api.SubtitleMode
import com.senjya.android.core.api.ThemePreferencesStore
import com.senjya.android.core.api.UiStrings
import com.senjya.android.core.api.UpdatePreferences
import com.senjya.android.core.api.UpdatePreferencesStore
import com.senjya.android.core.api.UserPreferencesRepository
import com.senjya.android.core.api.isNewerAppVersion
import com.senjya.android.core.api.resolve
import com.senjya.android.core.api.toUiMessage
import com.senjya.android.core.model.AuthState
import com.senjya.android.core.model.ServerConnectionResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import com.senjya.android.core.api.R as ApiR

data class ServerEditState(
    val isEditing: Boolean = false,
    val serverUrlInput: String = "",
    val localUrlInput: String = "",
    val allowCleartext: Boolean = false,
    val isSaving: Boolean = false,
    val error: ServerConnectionResult? = null,
)

data class SettingsUiState(
    val username: String = "",
    val role: String = "",
    val serverUrl: String = "",
    val localServerUrl: String = "",
    val serverVersion: String? = null,
    val serverBuild: String? = null,
    val serverCommit: String? = null,
    val serverVersionWarning: String? = null,
    val allowCleartext: Boolean = false,
    val serverEdit: ServerEditState = ServerEditState(),
    val wifiOnlyDownloads: Boolean = true,
    val smartDownloadsEnabled: Boolean = false,
    val smartDownloadEpisodesPerShow: Int = DownloadPreferences.DEFAULT_SMART_EPISODES_PER_SHOW,
    val smartDownloadMaxShows: Int = DownloadPreferences.DEFAULT_SMART_MAX_SHOWS,
    val smartDownloadMaxMovies: Int = DownloadPreferences.DEFAULT_SMART_MAX_MOVIES,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val autoLandscapeVideo: Boolean = true,
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
    val subtitleMode: SubtitleMode = SubtitleMode.SMART,
    val hasLocalPlaybackLanguageOverride: Boolean = false,
    val autoCheckUpdatesDaily: Boolean = false,
    val latestAvailableUpdateVersion: String? = null,
    val updateStatus: AppUpdateStatus = AppUpdateStatus.Idle,
    val showUpdateDialog: Boolean = false,
    val isSigningOut: Boolean = false,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val authRepository: AuthRepository,
        private val serverConfigStore: ServerConfigStore,
        private val downloadPreferencesStore: DownloadPreferencesStore,
        private val playbackPreferencesStore: PlaybackPreferencesStore,
        private val downloadNetworkPolicy: DownloadNetworkPolicy,
        private val smartDownloadsPolicy: SmartDownloadsPolicy,
        private val updatePreferencesStore: UpdatePreferencesStore,
        private val appUpdateRepository: AppUpdateRepository,
        private val serverConnectionRepository: ServerConnectionRepository,
        private val userPreferencesRepository: UserPreferencesRepository,
        private val themePreferencesStore: ThemePreferencesStore,
        private val uiStrings: UiStrings,
    ) : ViewModel() {
        private val signingOut = MutableStateFlow(false)
        private val updateStatus = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
        private val dismissedUpdateVersion = MutableStateFlow<String?>(null)
        private val serverEdit = MutableStateFlow(ServerEditState())
        private var editAllowCleartextManuallySet = false
        private var isCheckingAutoUpdate = false
        private var appUpdateContext: AppUpdateContext? = null

        init {
            viewModelScope.launch {
                authRepository.authState.collect { state ->
                    if (state is AuthState.Authenticated) {
                        userPreferencesRepository.syncServerDefaults()
                    }
                }
            }
            viewModelScope.launch {
                updatePreferencesStore.preferences.collect { prefs ->
                    val ctx = appUpdateContext ?: return@collect
                    if (!prefs.autoCheckDaily) return@collect
                    val latest = prefs.latestAvailableVersion ?: return@collect
                    if (!isNewerAppVersion(latest, ctx.currentVersion)) return@collect
                    if (dismissedUpdateVersion.value == latest) return@collect
                    val existingVersion =
                        when (val current = updateStatus.value) {
                            is AppUpdateStatus.Available -> current.info.versionName
                            is AppUpdateStatus.Downloading -> current.info.versionName
                            is AppUpdateStatus.ReadyToInstall -> current.info.versionName
                            is AppUpdateStatus.Checking -> return@collect
                            else -> null
                        }
                    if (existingVersion == latest) return@collect
                    fetchAutoUpdate(ctx.currentVersion, ctx.variant, ctx.supportedAbis, System.currentTimeMillis())
                }
            }
        }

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
                combine(
                    signingOut,
                    dismissedUpdateVersion,
                    themePreferencesStore.themeMode,
                    themePreferencesStore.dynamicColor,
                ) { isSigningOut, dismissedVersion, themeMode, dynamicColorEnabled ->
                    listOf(isSigningOut, dismissedVersion, themeMode, dynamicColorEnabled)
                },
                updateStatus,
                serverEdit,
            ) { base, updatePrefs: UpdatePreferences, signOutDismissedAndTheme, currentUpdateStatus, currentServerEdit ->
                val isSigningOut = signOutDismissedAndTheme[0] as Boolean
                val dismissedVersion = signOutDismissedAndTheme[1] as String?
                val themeMode = signOutDismissedAndTheme[2] as AppThemeMode
                val dynamicColorEnabled = signOutDismissedAndTheme[3] as Boolean
                val (authAndServer, downloadPrefs, playbackPrefs) = base
                val (authState, serverConfig) = authAndServer
                val user = (authState as? AuthState.Authenticated)?.user
                val dialogVersion =
                    when (currentUpdateStatus) {
                        is AppUpdateStatus.Available -> currentUpdateStatus.info.versionName
                        is AppUpdateStatus.Downloading -> currentUpdateStatus.info.versionName
                        is AppUpdateStatus.ReadyToInstall -> currentUpdateStatus.info.versionName
                        else -> null
                    }
                SettingsUiState(
                    username = user?.username.orEmpty(),
                    role = user?.role.orEmpty(),
                    serverUrl = serverConfig?.baseUrl.orEmpty(),
                    localServerUrl = serverConfig?.localBaseUrl.orEmpty(),
                    serverVersion = serverConfig?.serverVersion,
                    serverBuild = serverConfig?.serverBuild,
                    serverCommit = serverConfig?.serverCommit,
                    serverVersionWarning =
                        ServerVersionWarning.evaluate(serverConfig?.serverVersion, serverConfig?.apiVersion),
                    allowCleartext = serverConfig?.allowCleartext == true,
                    serverEdit = currentServerEdit,
                    wifiOnlyDownloads = downloadPrefs.wifiOnly,
                    smartDownloadsEnabled = downloadPrefs.smartDownloadsEnabled,
                    smartDownloadEpisodesPerShow = downloadPrefs.smartDownloadEpisodesPerShow,
                    smartDownloadMaxShows = downloadPrefs.smartDownloadMaxShows,
                    smartDownloadMaxMovies = downloadPrefs.smartDownloadMaxMovies,
                    themeMode = themeMode,
                    dynamicColorEnabled = dynamicColorEnabled,
                    autoLandscapeVideo = playbackPrefs.autoLandscapeVideo,
                    preferredAudioLanguage = playbackPrefs.preferredAudioLanguage,
                    preferredSubtitleLanguage = playbackPrefs.preferredSubtitleLanguage,
                    subtitleMode = playbackPrefs.subtitleMode,
                    hasLocalPlaybackLanguageOverride =
                        playbackPrefs.hasLocalAudioOverride || playbackPrefs.hasLocalSubtitleOverride,
                    autoCheckUpdatesDaily = updatePrefs.autoCheckDaily,
                    latestAvailableUpdateVersion = updatePrefs.latestAvailableVersion,
                    updateStatus = currentUpdateStatus,
                    showUpdateDialog = dialogVersion != null && dialogVersion != dismissedVersion,
                    isSigningOut = isSigningOut,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = SettingsUiState(),
            )

        fun onThemeModeChanged(mode: AppThemeMode) {
            themePreferencesStore.setThemeMode(mode)
        }

        fun onDynamicColorEnabledChanged(enabled: Boolean) {
            themePreferencesStore.setDynamicColorEnabled(enabled)
        }

        fun onWifiOnlyDownloadsChanged(wifiOnly: Boolean) {
            downloadPreferencesStore.setWifiOnly(wifiOnly)
            viewModelScope.launch {
                downloadNetworkPolicy.reapplyWifiOnlyPolicy()
            }
        }

        fun onSmartDownloadsEnabledChanged(enabled: Boolean) {
            downloadPreferencesStore.setSmartDownloadsEnabled(enabled)
            smartDownloadsPolicy.reapplySmartDownloadsPolicy()
        }

        fun onSmartDownloadEpisodesPerShowChanged(episodesPerShow: Int) {
            val current = downloadPreferencesStore.get()
            updateSmartDownloadLimits(
                episodesPerShow = episodesPerShow,
                maxShows = current.smartDownloadMaxShows,
                maxMovies = current.smartDownloadMaxMovies,
            )
        }

        fun onSmartDownloadMaxShowsChanged(maxShows: Int) {
            val current = downloadPreferencesStore.get()
            updateSmartDownloadLimits(
                episodesPerShow = current.smartDownloadEpisodesPerShow,
                maxShows = maxShows,
                maxMovies = current.smartDownloadMaxMovies,
            )
        }

        fun onSmartDownloadMaxMoviesChanged(maxMovies: Int) {
            val current = downloadPreferencesStore.get()
            updateSmartDownloadLimits(
                episodesPerShow = current.smartDownloadEpisodesPerShow,
                maxShows = current.smartDownloadMaxShows,
                maxMovies = maxMovies,
            )
        }

        private fun updateSmartDownloadLimits(
            episodesPerShow: Int,
            maxShows: Int,
            maxMovies: Int,
        ) {
            downloadPreferencesStore.setSmartDownloadLimits(
                episodesPerShow =
                    episodesPerShow.coerceIn(
                        DownloadPreferences.MIN_SMART_LIMIT,
                        DownloadPreferences.MAX_SMART_LIMIT,
                    ),
                maxShows =
                    maxShows.coerceIn(
                        DownloadPreferences.MIN_SMART_LIMIT,
                        DownloadPreferences.MAX_SMART_LIMIT,
                    ),
                maxMovies =
                    maxMovies.coerceIn(
                        DownloadPreferences.MIN_SMART_LIMIT,
                        DownloadPreferences.MAX_SMART_LIMIT,
                    ),
            )
            smartDownloadsPolicy.reapplySmartDownloadsPolicy()
        }

        fun onAutoLandscapeVideoChanged(enabled: Boolean) {
            playbackPreferencesStore.setAutoLandscapeVideo(enabled)
        }

        fun onPreferredAudioLanguageChanged(language: String?) {
            playbackPreferencesStore.saveAudioLanguage(language)
        }

        fun onPreferredSubtitleLanguageChanged(language: String?) {
            val current = playbackPreferencesStore.get()
            playbackPreferencesStore.saveSubtitlePreference(
                language = language,
                enabled = current.subtitleMode != SubtitleMode.NEVER,
            )
        }

        fun onSubtitleModeChanged(mode: SubtitleMode) {
            playbackPreferencesStore.saveSubtitleMode(mode)
        }

        fun onResetPlaybackLanguageOverridesClicked() {
            playbackPreferencesStore.resetAudioSubtitleOverrides()
        }

        fun onAutoCheckUpdatesDailyChanged(enabled: Boolean) {
            updatePreferencesStore.setAutoCheckDaily(enabled)
        }

        fun onAppStartedCheckForUpdate(
            currentVersion: String,
            variant: AppUpdateVariant,
            supportedAbis: List<String>,
            nowMs: Long = System.currentTimeMillis(),
        ) {
            if (currentVersion.isBlank()) return
            appUpdateContext = AppUpdateContext(currentVersion, variant, supportedAbis)
            val prefs = updatePreferencesStore.get()
            if (!prefs.autoCheckDaily) return
            val knownNewer =
                prefs.latestAvailableVersion?.let { isNewerAppVersion(it, currentVersion) } == true
            val isStale = prefs.lastCheckedAtMs <= 0L || (nowMs - prefs.lastCheckedAtMs) >= UPDATE_CHECK_INTERVAL_MS
            if (!knownNewer && !isStale) return
            val existingVersion =
                when (val current = updateStatus.value) {
                    is AppUpdateStatus.Available -> current.info.versionName
                    is AppUpdateStatus.Downloading -> current.info.versionName
                    is AppUpdateStatus.ReadyToInstall -> current.info.versionName
                    else -> null
                }
            if (existingVersion != null && prefs.latestAvailableVersion == existingVersion) return
            if (knownNewer && prefs.latestAvailableVersion == dismissedUpdateVersion.value) return
            fetchAutoUpdate(currentVersion, variant, supportedAbis, nowMs)
        }

        private fun fetchAutoUpdate(
            currentVersion: String,
            variant: AppUpdateVariant,
            supportedAbis: List<String>,
            checkedAtMs: Long,
        ) {
            if (isCheckingAutoUpdate) return
            isCheckingAutoUpdate = true
            viewModelScope.launch {
                try {
                    appUpdateRepository
                        .checkForUpdate(currentVersion, variant, supportedAbis)
                        .onSuccess { info ->
                            updatePreferencesStore.setLastCheckResult(
                                checkedAtMs = checkedAtMs,
                                latestAvailableVersion = info?.versionName,
                            )
                            if (info != null) {
                                updateStatus.value = AppUpdateStatus.Available(info)
                            }
                        }
                } finally {
                    isCheckingAutoUpdate = false
                }
            }
        }

        fun onDismissUpdateDialog() {
            val version =
                when (val current = updateStatus.value) {
                    is AppUpdateStatus.Available -> current.info.versionName
                    is AppUpdateStatus.Downloading -> current.info.versionName
                    is AppUpdateStatus.ReadyToInstall -> current.info.versionName
                    else -> return
                }
            dismissedUpdateVersion.value = version
        }

        fun onCheckForUpdateClicked(
            currentVersion: String,
            variant: AppUpdateVariant,
            supportedAbis: List<String>,
        ) {
            if (updateStatus.value is AppUpdateStatus.Checking || updateStatus.value is AppUpdateStatus.Downloading) {
                return
            }
            dismissedUpdateVersion.value = null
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
                        updateStatus.value =
                            AppUpdateStatus.Error(
                                error.toUiMessage(ApiR.string.settings_update_check_failed).resolve(uiStrings),
                            )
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
                        updateStatus.value =
                            AppUpdateStatus.Error(
                                error.toUiMessage(ApiR.string.settings_update_download_failed).resolve(uiStrings),
                            )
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

        fun onEditServerClicked() {
            val existing = serverConfigStore.get()
            editAllowCleartextManuallySet = existing != null
            serverEdit.value =
                ServerEditState(
                    isEditing = true,
                    serverUrlInput = existing?.baseUrl.orEmpty(),
                    localUrlInput = existing?.localBaseUrl.orEmpty(),
                    allowCleartext = existing?.allowCleartext == true,
                )
        }

        fun onCancelEditServerClicked() {
            if (serverEdit.value.isSaving) return
            serverEdit.value = ServerEditState()
        }

        fun onEditServerUrlChanged(url: String) {
            serverEdit.update { state ->
                state.copy(
                    serverUrlInput = url,
                    allowCleartext = updatedEditAllowCleartext(state.allowCleartext, url, state.localUrlInput),
                    error = null,
                )
            }
        }

        fun onEditLocalUrlChanged(url: String) {
            serverEdit.update { state ->
                state.copy(
                    localUrlInput = url,
                    allowCleartext = updatedEditAllowCleartext(state.allowCleartext, state.serverUrlInput, url),
                    error = null,
                )
            }
        }

        fun onEditAllowCleartextChanged(allowed: Boolean) {
            editAllowCleartextManuallySet = true
            serverEdit.update { it.copy(allowCleartext = allowed, error = null) }
        }

        fun onSaveServerClicked() {
            val current = serverEdit.value
            if (!current.isEditing || current.isSaving) return
            serverEdit.update { it.copy(isSaving = true, error = null) }
            viewModelScope.launch {
                val outcome =
                    serverConnectionRepository.connect(
                        rawUrl = current.serverUrlInput,
                        allowCleartext = current.allowCleartext,
                        localRawUrl = current.localUrlInput.trim().takeIf { it.isNotEmpty() },
                    )
                if (outcome is ServerConnectionResult.Success) {
                    serverEdit.value = ServerEditState()
                } else {
                    serverEdit.update { it.copy(isSaving = false, error = outcome) }
                }
            }
        }

        private fun updatedEditAllowCleartext(
            currentAllowCleartext: Boolean,
            serverUrl: String,
            localUrl: String,
        ): Boolean =
            shouldAutoAllowCleartext(
                currentAllowCleartext = currentAllowCleartext,
                manuallySet = editAllowCleartextManuallySet,
                serverUrl = serverUrl,
                localUrl = localUrl,
            )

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

        private data class AppUpdateContext(
            val currentVersion: String,
            val variant: AppUpdateVariant,
            val supportedAbis: List<String>,
        )

        private companion object {
            const val UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
        }
    }

@Composable
fun formatServerVersionLabel(
    version: String,
    build: String? = null,
    commit: String? = null,
): String {
    val buildLabel =
        build?.takeIf { it.isNotBlank() }?.let {
            stringResource(R.string.settings_server_version_build_format, it)
        }
    val commitLabel = commit?.takeIf { it.isNotBlank() }?.let { it.take(8) }
    val details = listOfNotNull(buildLabel, commitLabel)
    return if (details.isEmpty()) {
        version
    } else {
        stringResource(R.string.settings_server_version_with_details_format, version, details.joinToString(", "))
    }
}
