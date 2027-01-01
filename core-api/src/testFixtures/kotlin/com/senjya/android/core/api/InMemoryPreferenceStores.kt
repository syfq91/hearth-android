package com.senjya.android.core.api

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class InMemoryDownloadPreferencesStore(
    initial: DownloadPreferences = DownloadPreferences(),
) : DownloadPreferencesStore {
    private val _preferences = MutableStateFlow(initial)
    override val preferences: Flow<DownloadPreferences> = _preferences.asStateFlow()

    override fun get(): DownloadPreferences = _preferences.value

    override fun setWifiOnly(wifiOnly: Boolean) {
        _preferences.value = _preferences.value.copy(wifiOnly = wifiOnly)
    }

    override fun setSmartDownloadsEnabled(enabled: Boolean) {
        _preferences.value = _preferences.value.copy(smartDownloadsEnabled = enabled)
    }

    override fun setSmartDownloadLimits(
        episodesPerShow: Int,
        maxShows: Int,
        maxMovies: Int,
    ) {
        _preferences.value =
            _preferences.value.copy(
                smartDownloadEpisodesPerShow = episodesPerShow,
                smartDownloadMaxShows = maxShows,
                smartDownloadMaxMovies = maxMovies,
            )
    }
}

class InMemoryPlaybackPreferencesStore(
    initial: PlaybackPreferences = PlaybackPreferences(),
) : PlaybackPreferencesStore {
    private val _preferences = MutableStateFlow(initial)
    private var serverAudioLanguage: String? = initial.preferredAudioLanguage
    private var serverSubtitleLanguage: String? = initial.preferredSubtitleLanguage
    private var serverSubtitleMode: SubtitleMode = initial.subtitleMode
    override val preferences: Flow<PlaybackPreferences> = _preferences.asStateFlow()

    override fun get(): PlaybackPreferences = _preferences.value

    override fun saveAudioLanguage(language: String?) {
        _preferences.value =
            _preferences.value.copy(
                preferredAudioLanguage = language?.trim()?.ifEmpty { null },
                hasLocalAudioOverride = true,
            )
    }

    override fun saveSubtitlePreference(
        language: String?,
        enabled: Boolean,
    ) {
        val current = _preferences.value
        val nextMode =
            if (!enabled) {
                SubtitleMode.NEVER
            } else if (current.subtitleMode == SubtitleMode.NEVER) {
                SubtitleMode.SMART
            } else {
                current.subtitleMode
            }
        _preferences.value =
            current.copy(
                preferredSubtitleLanguage = language?.trim()?.ifEmpty { null },
                subtitlesEnabled = enabled,
                subtitleMode = nextMode,
                hasLocalSubtitleOverride = true,
            )
    }

    override fun saveSubtitleMode(mode: SubtitleMode) {
        _preferences.value =
            _preferences.value.copy(
                subtitleMode = mode,
                subtitlesEnabled = mode != SubtitleMode.NEVER,
                hasLocalSubtitleOverride = true,
            )
    }

    override fun applyServerDefaults(
        audioLanguage: String?,
        subtitleLanguage: String?,
        subtitleMode: SubtitleMode,
    ) {
        serverAudioLanguage = audioLanguage?.trim()?.ifEmpty { null }
        serverSubtitleLanguage = subtitleLanguage?.trim()?.ifEmpty { null }
        serverSubtitleMode = subtitleMode
        val current = _preferences.value
        _preferences.value =
            current.copy(
                preferredAudioLanguage =
                    if (current.hasLocalAudioOverride) current.preferredAudioLanguage else serverAudioLanguage,
                preferredSubtitleLanguage =
                    if (current.hasLocalSubtitleOverride) current.preferredSubtitleLanguage else serverSubtitleLanguage,
                subtitleMode =
                    if (current.hasLocalSubtitleOverride) current.subtitleMode else serverSubtitleMode,
                subtitlesEnabled =
                    if (current.hasLocalSubtitleOverride) current.subtitlesEnabled else serverSubtitleMode != SubtitleMode.NEVER,
            )
    }

    override fun resetAudioSubtitleOverrides() {
        _preferences.value =
            _preferences.value.copy(
                preferredAudioLanguage = serverAudioLanguage,
                preferredSubtitleLanguage = serverSubtitleLanguage,
                subtitleMode = serverSubtitleMode,
                subtitlesEnabled = serverSubtitleMode != SubtitleMode.NEVER,
                hasLocalAudioOverride = false,
                hasLocalSubtitleOverride = false,
            )
    }

    override fun setAutoLandscapeVideo(enabled: Boolean) {
        _preferences.value = _preferences.value.copy(autoLandscapeVideo = enabled)
    }
}

class InMemoryThemePreferencesStore(
    initial: AppThemeMode = AppThemeMode.SYSTEM,
    initialDynamicColor: Boolean = false,
) : ThemePreferencesStore {
    private val _themeMode = MutableStateFlow(initial)
    private val _dynamicColor = MutableStateFlow(initialDynamicColor)
    override val themeMode: Flow<AppThemeMode> = _themeMode.asStateFlow()
    override val dynamicColor: Flow<Boolean> = _dynamicColor.asStateFlow()

    override fun get(): AppThemeMode = _themeMode.value

    override fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
    }

    override fun isDynamicColorEnabled(): Boolean = _dynamicColor.value

    override fun setDynamicColorEnabled(enabled: Boolean) {
        _dynamicColor.value = enabled
    }
}

class InMemoryUpdatePreferencesStore(
    initial: UpdatePreferences = UpdatePreferences(),
) : UpdatePreferencesStore {
    private val _preferences = MutableStateFlow(initial)
    override val preferences: Flow<UpdatePreferences> = _preferences.asStateFlow()

    override fun get(): UpdatePreferences = _preferences.value

    override fun setAutoCheckDaily(enabled: Boolean) {
        _preferences.value = _preferences.value.copy(autoCheckDaily = enabled)
    }

    override fun setLastCheckResult(
        checkedAtMs: Long,
        latestAvailableVersion: String?,
    ) {
        _preferences.value =
            _preferences.value.copy(
                lastCheckedAtMs = checkedAtMs,
                latestAvailableVersion = latestAvailableVersion,
            )
    }
}
