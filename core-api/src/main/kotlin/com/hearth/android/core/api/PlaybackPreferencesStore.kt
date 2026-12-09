package com.hearth.android.core.api

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackPreferences(
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
    val subtitlesEnabled: Boolean = true,
    val autoLandscapeVideo: Boolean = true,
)

/**
 * Remembers user audio, subtitle, and playback orientation preferences across sessions.
 */
interface PlaybackPreferencesStore {
    val preferences: Flow<PlaybackPreferences>

    fun get(): PlaybackPreferences

    fun saveAudioLanguage(language: String?)

    fun saveSubtitlePreference(
        language: String?,
        enabled: Boolean,
    )

    fun setAutoLandscapeVideo(enabled: Boolean)
}

class InMemoryPlaybackPreferencesStore(
    initial: PlaybackPreferences = PlaybackPreferences(),
) : PlaybackPreferencesStore {
    private val _preferences = MutableStateFlow(initial)
    override val preferences: Flow<PlaybackPreferences> = _preferences.asStateFlow()

    override fun get(): PlaybackPreferences = _preferences.value

    override fun saveAudioLanguage(language: String?) {
        _preferences.value = _preferences.value.copy(preferredAudioLanguage = language)
    }

    override fun saveSubtitlePreference(
        language: String?,
        enabled: Boolean,
    ) {
        _preferences.value =
            _preferences.value.copy(
                preferredSubtitleLanguage = language,
                subtitlesEnabled = enabled,
            )
    }

    override fun setAutoLandscapeVideo(enabled: Boolean) {
        _preferences.value = _preferences.value.copy(autoLandscapeVideo = enabled)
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
        private val _preferences by lazy {
            MutableStateFlow(readPrefs())
        }

        override val preferences: Flow<PlaybackPreferences>
            get() = _preferences.asStateFlow()

        override fun get(): PlaybackPreferences = _preferences.value

        override fun saveAudioLanguage(language: String?) {
            prefs.edit().putString(KEY_AUDIO_LANG, language).apply()
            _preferences.value = _preferences.value.copy(preferredAudioLanguage = language)
        }

        override fun saveSubtitlePreference(
            language: String?,
            enabled: Boolean,
        ) {
            prefs
                .edit()
                .putString(KEY_SUBTITLE_LANG, language)
                .putBoolean(KEY_SUBTITLES_ENABLED, enabled)
                .apply()
            _preferences.value =
                _preferences.value.copy(
                    preferredSubtitleLanguage = language,
                    subtitlesEnabled = enabled,
                )
        }

        override fun setAutoLandscapeVideo(enabled: Boolean) {
            prefs.edit().putBoolean(KEY_AUTO_LANDSCAPE_VIDEO, enabled).apply()
            _preferences.value = _preferences.value.copy(autoLandscapeVideo = enabled)
        }

        private fun readPrefs(): PlaybackPreferences =
            PlaybackPreferences(
                preferredAudioLanguage = prefs.getString(KEY_AUDIO_LANG, null),
                preferredSubtitleLanguage = prefs.getString(KEY_SUBTITLE_LANG, null),
                subtitlesEnabled = prefs.getBoolean(KEY_SUBTITLES_ENABLED, true),
                autoLandscapeVideo = prefs.getBoolean(KEY_AUTO_LANDSCAPE_VIDEO, true),
            )

        private companion object {
            const val PREFS_NAME = "hearth_playback_prefs"
            const val KEY_AUDIO_LANG = "preferred_audio_language"
            const val KEY_SUBTITLE_LANG = "preferred_subtitle_language"
            const val KEY_SUBTITLES_ENABLED = "subtitles_enabled"
            const val KEY_AUTO_LANDSCAPE_VIDEO = "auto_landscape_video"
        }
    }
