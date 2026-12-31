package com.senjya.android.core.api

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

interface ThemePreferencesStore {
    val themeMode: Flow<AppThemeMode>

    fun get(): AppThemeMode

    fun setThemeMode(mode: AppThemeMode)
}

class InMemoryThemePreferencesStore(
    initial: AppThemeMode = AppThemeMode.SYSTEM,
) : ThemePreferencesStore {
    private val _themeMode = MutableStateFlow(initial)
    override val themeMode: Flow<AppThemeMode> = _themeMode.asStateFlow()

    override fun get(): AppThemeMode = _themeMode.value

    override fun setThemeMode(mode: AppThemeMode) {
        _themeMode.value = mode
    }
}

@Singleton
class SharedPrefsThemePreferencesStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : ThemePreferencesStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
        private val _themeMode by lazy {
            MutableStateFlow(readPrefs())
        }

        override val themeMode: Flow<AppThemeMode>
            get() = _themeMode.asStateFlow()

        override fun get(): AppThemeMode = _themeMode.value

        override fun setThemeMode(mode: AppThemeMode) {
            prefs.edit { putString(KEY_THEME_MODE, mode.name) }
            _themeMode.value = mode
        }

        private fun readPrefs(): AppThemeMode {
            val stored = prefs.getString(KEY_THEME_MODE, null)
            return AppThemeMode.entries.firstOrNull { it.name == stored } ?: AppThemeMode.SYSTEM
        }

        private companion object {
            const val PREFS_NAME = "senjya_theme_prefs"
            const val KEY_THEME_MODE = "theme_mode"
        }
    }
