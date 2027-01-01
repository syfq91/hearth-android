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
        const val MIN_SMART_LIMIT = 1
        const val MAX_SMART_LIMIT = 10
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

    fun setSmartDownloadLimits(
        episodesPerShow: Int,
        maxShows: Int,
        maxMovies: Int,
    ) = Unit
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

        override fun setSmartDownloadLimits(
            episodesPerShow: Int,
            maxShows: Int,
            maxMovies: Int,
        ) {
            val episodes = episodesPerShow.coerceIn(DownloadPreferences.MIN_SMART_LIMIT, DownloadPreferences.MAX_SMART_LIMIT)
            val shows = maxShows.coerceIn(DownloadPreferences.MIN_SMART_LIMIT, DownloadPreferences.MAX_SMART_LIMIT)
            val movies = maxMovies.coerceIn(DownloadPreferences.MIN_SMART_LIMIT, DownloadPreferences.MAX_SMART_LIMIT)
            prefs.edit {
                putInt(KEY_SMART_DOWNLOAD_EPISODES_PER_SHOW, episodes)
                putInt(KEY_SMART_DOWNLOAD_MAX_SHOWS, shows)
                putInt(KEY_SMART_DOWNLOAD_MAX_MOVIES, movies)
            }
            _preferences.value =
                _preferences.value.copy(
                    smartDownloadEpisodesPerShow = episodes,
                    smartDownloadMaxShows = shows,
                    smartDownloadMaxMovies = movies,
                )
        }

        private fun readPrefs(): DownloadPreferences =
            DownloadPreferences(
                wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
                smartDownloadsEnabled = prefs.getBoolean(KEY_SMART_DOWNLOADS_ENABLED, false),
                smartDownloadEpisodesPerShow =
                    prefs
                        .getInt(
                            KEY_SMART_DOWNLOAD_EPISODES_PER_SHOW,
                            DownloadPreferences.DEFAULT_SMART_EPISODES_PER_SHOW,
                        ).coerceIn(DownloadPreferences.MIN_SMART_LIMIT, DownloadPreferences.MAX_SMART_LIMIT),
                smartDownloadMaxShows =
                    prefs
                        .getInt(
                            KEY_SMART_DOWNLOAD_MAX_SHOWS,
                            DownloadPreferences.DEFAULT_SMART_MAX_SHOWS,
                        ).coerceIn(DownloadPreferences.MIN_SMART_LIMIT, DownloadPreferences.MAX_SMART_LIMIT),
                smartDownloadMaxMovies =
                    prefs
                        .getInt(
                            KEY_SMART_DOWNLOAD_MAX_MOVIES,
                            DownloadPreferences.DEFAULT_SMART_MAX_MOVIES,
                        ).coerceIn(DownloadPreferences.MIN_SMART_LIMIT, DownloadPreferences.MAX_SMART_LIMIT),
            )

        private companion object {
            const val PREFS_NAME = "senjya_download_prefs"
            const val KEY_WIFI_ONLY = "wifi_only"
            const val KEY_SMART_DOWNLOADS_ENABLED = "smart_downloads_enabled"
            const val KEY_SMART_DOWNLOAD_EPISODES_PER_SHOW = "smart_download_episodes_per_show"
            const val KEY_SMART_DOWNLOAD_MAX_SHOWS = "smart_download_max_shows"
            const val KEY_SMART_DOWNLOAD_MAX_MOVIES = "smart_download_max_movies"
        }
    }
