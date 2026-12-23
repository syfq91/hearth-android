package com.hearth.android.core.api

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
)

/**
 * Stores user preferences for offline media downloads.
 */
interface DownloadPreferencesStore {
    val preferences: Flow<DownloadPreferences>

    fun get(): DownloadPreferences

    fun setWifiOnly(wifiOnly: Boolean)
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
            _preferences.value = DownloadPreferences(wifiOnly = wifiOnly)
        }

        private fun readPrefs(): DownloadPreferences =
            DownloadPreferences(
                wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, true),
            )

        private companion object {
            const val PREFS_NAME = "hearth_download_prefs"
            const val KEY_WIFI_ONLY = "wifi_only"
        }
    }
