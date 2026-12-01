package com.hearth.android.core.api

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackPreferences(
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
    val subtitlesEnabled: Boolean = true,
)

/**
 * Remembers user audio and subtitle language preferences across playback sessions.
 */
interface PlaybackPreferencesStore {
    fun get(): PlaybackPreferences

    fun saveAudioLanguage(language: String?)

    fun saveSubtitlePreference(
        language: String?,
        enabled: Boolean,
    )
}

class InMemoryPlaybackPreferencesStore(
    initial: PlaybackPreferences = PlaybackPreferences(),
) : PlaybackPreferencesStore {
    private var prefs = initial

    override fun get(): PlaybackPreferences = prefs

    override fun saveAudioLanguage(language: String?) {
        prefs = prefs.copy(preferredAudioLanguage = language)
    }

    override fun saveSubtitlePreference(
        language: String?,
        enabled: Boolean,
    ) {
        prefs =
            prefs.copy(
                preferredSubtitleLanguage = language,
                subtitlesEnabled = enabled,
            )
    }
}

@Singleton
class SharedPrefsPlaybackPreferencesStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : PlaybackPreferencesStore {
        private val prefs by lazy {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }

        override fun get(): PlaybackPreferences =
            PlaybackPreferences(
                preferredAudioLanguage = prefs.getString(KEY_AUDIO_LANG, null),
                preferredSubtitleLanguage = prefs.getString(KEY_SUBTITLE_LANG, null),
                subtitlesEnabled = prefs.getBoolean(KEY_SUBTITLES_ENABLED, true),
            )

        override fun saveAudioLanguage(language: String?) {
            prefs.edit().putString(KEY_AUDIO_LANG, language).apply()
        }

        override fun saveSubtitlePreference(
            language: String?,
            enabled: Boolean,
        ) {
            prefs.edit()
                .putString(KEY_SUBTITLE_LANG, language)
                .putBoolean(KEY_SUBTITLES_ENABLED, enabled)
                .apply()
        }

        private companion object {
            const val PREFS_NAME = "hearth_playback_prefs"
            const val KEY_AUDIO_LANG = "preferred_audio_language"
            const val KEY_SUBTITLE_LANG = "preferred_subtitle_language"
            const val KEY_SUBTITLES_ENABLED = "subtitles_enabled"
        }
    }
