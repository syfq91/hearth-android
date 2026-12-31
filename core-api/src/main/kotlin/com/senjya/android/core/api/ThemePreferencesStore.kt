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
    val dynamicColor: Flow<Boolean>

    fun get(): AppThemeMode

    fun setThemeMode(mode: AppThemeMode)

    fun isDynamicColorEnabled(): Boolean

    fun setDynamicColorEnabled(enabled: Boolean)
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
            MutableStateFlow(readThemeMode())
        }
        private val _dynamicColor by lazy {
            MutableStateFlow(readDynamicColor())
        }

        override val themeMode: Flow<AppThemeMode>
            get() = _themeMode.asStateFlow()

        override val dynamicColor: Flow<Boolean>
            get() = _dynamicColor.asStateFlow()

        override fun get(): AppThemeMode = _themeMode.value

        override fun setThemeMode(mode: AppThemeMode) {
            prefs.edit { putString(KEY_THEME_MODE, mode.name) }
            _themeMode.value = mode
        }

        override fun isDynamicColorEnabled(): Boolean = _dynamicColor.value

        override fun setDynamicColorEnabled(enabled: Boolean) {
            prefs.edit { putBoolean(KEY_DYNAMIC_COLOR, enabled) }
            _dynamicColor.value = enabled
        }

        private fun readThemeMode(): AppThemeMode {
            val stored = prefs.getString(KEY_THEME_MODE, null)
            return AppThemeMode.entries.firstOrNull { it.name == stored } ?: AppThemeMode.SYSTEM
        }

        private fun readDynamicColor(): Boolean = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)

        private companion object {
            const val PREFS_NAME = "senjya_theme_prefs"
            const val KEY_THEME_MODE = "theme_mode"
            const val KEY_DYNAMIC_COLOR = "dynamic_color"
        }
    }
