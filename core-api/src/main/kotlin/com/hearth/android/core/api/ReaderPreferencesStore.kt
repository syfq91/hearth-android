package com.hearth.android.core.api

import android.content.Context
import com.hearth.android.core.model.ReaderImageFilterQuality
import com.hearth.android.core.model.ReaderPageTurnMode
import com.hearth.android.core.model.ReaderPreferences
import com.hearth.android.core.model.ReaderTheme
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remembers user reader theme, font size, and page turn mode across reading sessions.
 */
interface ReaderPreferencesStore {
    fun get(): ReaderPreferences

    fun saveTheme(theme: ReaderTheme)

    fun saveFontSizePercent(percent: Int)

    fun savePageTurnMode(mode: ReaderPageTurnMode)

    fun saveImageFilterQuality(quality: ReaderImageFilterQuality)
}

class InMemoryReaderPreferencesStore(
    initial: ReaderPreferences = ReaderPreferences(),
) : ReaderPreferencesStore {
    private var prefs = initial

    override fun get(): ReaderPreferences = prefs

    override fun saveTheme(theme: ReaderTheme) {
        prefs = prefs.copy(theme = theme)
    }

    override fun saveFontSizePercent(percent: Int) {
        prefs = prefs.copy(fontSizePercent = percent.coerceIn(75, 200))
    }

    override fun savePageTurnMode(mode: ReaderPageTurnMode) {
        prefs = prefs.copy(pageTurnMode = mode)
    }

    override fun saveImageFilterQuality(quality: ReaderImageFilterQuality) {
        prefs = prefs.copy(imageFilterQuality = quality)
    }
}

@Singleton
class SharedPrefsReaderPreferencesStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : ReaderPreferencesStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

        override fun get(): ReaderPreferences {
            val themeName = prefs.getString(KEY_THEME, ReaderTheme.LIGHT.name)
            val theme =
                ReaderTheme.entries.firstOrNull { it.name == themeName } ?: ReaderTheme.LIGHT
            val fontSize = prefs.getInt(KEY_FONT_SIZE, 100).coerceIn(75, 200)
            val modeName = prefs.getString(KEY_PAGE_TURN_MODE, ReaderPageTurnMode.PAGINATED.name)
            val mode =
                ReaderPageTurnMode.entries.firstOrNull { it.name == modeName }
                    ?: ReaderPageTurnMode.PAGINATED
            val qualityName = prefs.getString(KEY_IMAGE_FILTER_QUALITY, ReaderImageFilterQuality.LOW.name)
            val filterQuality =
                ReaderImageFilterQuality.entries.firstOrNull { it.name == qualityName }
                    ?: ReaderImageFilterQuality.LOW
            return ReaderPreferences(
                theme = theme,
                fontSizePercent = fontSize,
                pageTurnMode = mode,
                imageFilterQuality = filterQuality,
            )
        }

        override fun saveTheme(theme: ReaderTheme) {
            prefs.edit().putString(KEY_THEME, theme.name).apply()
        }

        override fun saveFontSizePercent(percent: Int) {
            prefs.edit().putInt(KEY_FONT_SIZE, percent.coerceIn(75, 200)).apply()
        }

        override fun savePageTurnMode(mode: ReaderPageTurnMode) {
            prefs.edit().putString(KEY_PAGE_TURN_MODE, mode.name).apply()
        }

        override fun saveImageFilterQuality(quality: ReaderImageFilterQuality) {
            prefs.edit().putString(KEY_IMAGE_FILTER_QUALITY, quality.name).apply()
        }

        private companion object {
            const val PREFS_NAME = "hearth_reader_prefs"
            const val KEY_THEME = "theme"
            const val KEY_FONT_SIZE = "font_size_percent"
            const val KEY_PAGE_TURN_MODE = "page_turn_mode"
            const val KEY_IMAGE_FILTER_QUALITY = "image_filter_quality"
        }
    }
