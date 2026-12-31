package com.senjya.android.core.api

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class DownloadPreferences(
    val wifiOnly: Boolean = true,
    val smartDownloadsEnabled: Boolean = false,
    val smartDownloadEpisodesPerShow: Int = DEFAULT_SMART_EPISODES_PER_SHOW,
    val smartDownloadMaxShows: Int = DEFAULT_SMART_MAX_SHOWS,
    val smartDownloadMaxMovies: Int = DEFAULT_SMART_MAX_MOVIES,
) {
    companion object {
        const val DEFAULT_SMART_EPISODES_PER_SHOW = 3
        const val DEFAULT_SMART_MAX_SHOWS = 5
        const val DEFAULT_SMART_MAX_MOVIES = 2
    }
}

/**
 * Stores user preferences for offline media downloads.
 */
interface DownloadPreferencesStore {
    val preferences: Flow<DownloadPreferences>

    fun get(): DownloadPreferences

    fun setWifiOnly(wifiOnly: Boolean)

    fun setSmartDownloadsEnabled(enabled: Boolean) = Unit
}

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
}

@Singleton
class SharedPrefsDownloadPreferencesStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : DownloadPreferencesStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
        private val _preferences by lazy {
            MutableStateFlow(readPrefs())
        }

        override val preferences: Flow<DownloadPreferences>
            get() = _preferences.asStateFlow()

        override fun get(): DownloadPreferences = _preferences.value

        override fun setWifiOnly(wifiOnly: Boolean) {
            prefs.edit { putBoolean(KEY_WIFI_ONLY, wifiOnly) }
            _preferences.value = _preferences.value.copy(wifiOnly = wifiOnly)
        }

        override fun setSmartDownloadsEnabled(enabled: Boolean) {
            prefs.edit { putBoolean(KEY_SMART_DOWNLOADS_ENABLED, enabled) }
            _preferences.value = _preferences.value.copy(smartDownloadsEnabled = enabled)
        }

        private fun readPrefs(): DownloadPreferences =
            DownloadPreferences(
                wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
                smartDownloadsEnabled = prefs.getBoolean(KEY_SMART_DOWNLOADS_ENABLED, false),
            )

        private companion object {
            const val PREFS_NAME = "senjya_download_prefs"
            const val KEY_WIFI_ONLY = "wifi_only"
            const val KEY_SMART_DOWNLOADS_ENABLED = "smart_downloads_enabled"
        }
    }
