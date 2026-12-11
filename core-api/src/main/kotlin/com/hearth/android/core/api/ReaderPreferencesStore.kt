package com.hearth.android.core.api

import android.content.Context
import com.hearth.android.core.model.ComicReadingDirection
import com.hearth.android.core.model.ReaderFontFamily
import com.hearth.android.core.model.ReaderImageFilterQuality
import com.hearth.android.core.model.ReaderOrientation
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

    fun saveFontFamily(fontFamily: ReaderFontFamily)

    fun saveFontSizePercent(percent: Int)

    fun savePageTurnMode(mode: ReaderPageTurnMode)

    fun saveReaderOrientation(orientation: ReaderOrientation)

    fun saveImageFilterQuality(quality: ReaderImageFilterQuality)

    fun saveComicReadingDirection(direction: ComicReadingDirection)
}

class InMemoryReaderPreferencesStore(
    initial: ReaderPreferences = ReaderPreferences(),
) : ReaderPreferencesStore {
    private var prefs = initial

    override fun get(): ReaderPreferences = prefs

    override fun saveTheme(theme: ReaderTheme) {
        prefs = prefs.copy(theme = theme)
    }

    override fun saveFontFamily(fontFamily: ReaderFontFamily) {
        prefs = prefs.copy(fontFamily = fontFamily)
    }

    override fun saveFontSizePercent(percent: Int) {
        prefs = prefs.copy(fontSizePercent = percent.coerceIn(60, 250))
    }

    override fun savePageTurnMode(mode: ReaderPageTurnMode) {
        prefs = prefs.copy(pageTurnMode = mode)
    }

    override fun saveReaderOrientation(orientation: ReaderOrientation) {
        prefs = prefs.copy(readerOrientation = orientation)
    }

    override fun saveImageFilterQuality(quality: ReaderImageFilterQuality) {
        prefs = prefs.copy(imageFilterQuality = quality)
    }

    override fun saveComicReadingDirection(direction: ComicReadingDirection) {
        prefs = prefs.copy(comicReadingDirection = direction)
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
            val fontFamilyName = prefs.getString(KEY_FONT_FAMILY, ReaderFontFamily.DEFAULT.name)
            val fontFamily =
                ReaderFontFamily.entries.firstOrNull { it.name == fontFamilyName } ?: ReaderFontFamily.DEFAULT
            val fontSize = prefs.getInt(KEY_FONT_SIZE, 100).coerceIn(60, 250)
            val modeName = prefs.getString(KEY_PAGE_TURN_MODE, ReaderPageTurnMode.PAGINATED.name)
            val mode =
                ReaderPageTurnMode.entries.firstOrNull { it.name == modeName }
                    ?: ReaderPageTurnMode.PAGINATED
            val orientationName = prefs.getString(KEY_READER_ORIENTATION, ReaderOrientation.SENSOR.name)
            val readerOrientation =
                ReaderOrientation.entries.firstOrNull { it.name == orientationName }
                    ?: ReaderOrientation.SENSOR
            val qualityName = prefs.getString(KEY_IMAGE_FILTER_QUALITY, ReaderImageFilterQuality.LOW.name)
            val filterQuality =
                ReaderImageFilterQuality.entries.firstOrNull { it.name == qualityName }
                    ?: ReaderImageFilterQuality.LOW
            val directionName =
                prefs.getString(KEY_COMIC_READING_DIRECTION, ComicReadingDirection.LEFT_TO_RIGHT.name)
            val comicReadingDirection =
                ComicReadingDirection.entries.firstOrNull { it.name == directionName }
                    ?: ComicReadingDirection.LEFT_TO_RIGHT
            return ReaderPreferences(
                theme = theme,
                fontFamily = fontFamily,
                fontSizePercent = fontSize,
                pageTurnMode = mode,
                readerOrientation = readerOrientation,
                imageFilterQuality = filterQuality,
                comicReadingDirection = comicReadingDirection,
            )
        }

        override fun saveTheme(theme: ReaderTheme) {
            prefs.edit().putString(KEY_THEME, theme.name).apply()
        }

        override fun saveFontFamily(fontFamily: ReaderFontFamily) {
            prefs.edit().putString(KEY_FONT_FAMILY, fontFamily.name).apply()
        }

        override fun saveFontSizePercent(percent: Int) {
            prefs.edit().putInt(KEY_FONT_SIZE, percent.coerceIn(60, 250)).apply()
        }

        override fun saveReaderOrientation(orientation: ReaderOrientation) {
            prefs.edit().putString(KEY_READER_ORIENTATION, orientation.name).apply()
        }

        override fun savePageTurnMode(mode: ReaderPageTurnMode) {
            prefs.edit().putString(KEY_PAGE_TURN_MODE, mode.name).apply()
        }

        override fun saveImageFilterQuality(quality: ReaderImageFilterQuality) {
            prefs.edit().putString(KEY_IMAGE_FILTER_QUALITY, quality.name).apply()
        }

        override fun saveComicReadingDirection(direction: ComicReadingDirection) {
            prefs.edit().putString(KEY_COMIC_READING_DIRECTION, direction.name).apply()
        }

        private companion object {
            const val PREFS_NAME = "hearth_reader_prefs"
            const val KEY_THEME = "theme"
            const val KEY_FONT_FAMILY = "font_family"
            const val KEY_FONT_SIZE = "font_size_percent"
            const val KEY_PAGE_TURN_MODE = "page_turn_mode"
            const val KEY_READER_ORIENTATION = "reader_orientation"
            const val KEY_IMAGE_FILTER_QUALITY = "image_filter_quality"
            const val KEY_COMIC_READING_DIRECTION = "comic_reading_direction"
        }
    }
