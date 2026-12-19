package com.hearth.android.core.api

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class UpdatePreferences(
    val autoCheckDaily: Boolean = false,
    val lastCheckedAtMs: Long = 0L,
    val latestAvailableVersion: String? = null,
)

interface UpdatePreferencesStore {
    val preferences: Flow<UpdatePreferences>

    fun get(): UpdatePreferences

    fun setAutoCheckDaily(enabled: Boolean)

    fun setLastCheckResult(
        checkedAtMs: Long,
        latestAvailableVersion: String?,
    )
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

@Singleton
class SharedPrefsUpdatePreferencesStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : UpdatePreferencesStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
        private val _preferences by lazy {
            MutableStateFlow(readPrefs())
        }

        override val preferences: Flow<UpdatePreferences>
            get() = _preferences.asStateFlow()

        override fun get(): UpdatePreferences = _preferences.value

        override fun setAutoCheckDaily(enabled: Boolean) {
            prefs.edit().putBoolean(KEY_AUTO_CHECK_DAILY, enabled).apply()
            _preferences.value = _preferences.value.copy(autoCheckDaily = enabled)
        }

        override fun setLastCheckResult(
            checkedAtMs: Long,
            latestAvailableVersion: String?,
        ) {
            prefs
                .edit()
                .putLong(KEY_LAST_CHECKED_AT_MS, checkedAtMs)
                .putString(KEY_LATEST_VERSION, latestAvailableVersion)
                .apply()
            _preferences.value =
                _preferences.value.copy(
                    lastCheckedAtMs = checkedAtMs,
                    latestAvailableVersion = latestAvailableVersion,
                )
        }

        private fun readPrefs(): UpdatePreferences =
            UpdatePreferences(
                autoCheckDaily = prefs.getBoolean(KEY_AUTO_CHECK_DAILY, false),
                lastCheckedAtMs = prefs.getLong(KEY_LAST_CHECKED_AT_MS, 0L),
                latestAvailableVersion = prefs.getString(KEY_LATEST_VERSION, null),
            )

        private companion object {
            const val PREFS_NAME = "hearth_update_prefs"
            const val KEY_AUTO_CHECK_DAILY = "auto_check_daily"
            const val KEY_LAST_CHECKED_AT_MS = "last_checked_at_ms"
            const val KEY_LATEST_VERSION = "latest_available_version"
        }
    }
