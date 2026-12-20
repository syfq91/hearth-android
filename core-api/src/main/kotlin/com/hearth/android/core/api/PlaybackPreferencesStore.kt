package com.hearth.android.core.api

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class SubtitleMode(
    val wireValue: String,
) {
    SMART("smart"),
    ALWAYS("always"),
    NEVER("never"),
    ;

    companion object {
        fun fromWireValue(value: String?): SubtitleMode = entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: SMART
    }
}

data class PlaybackPreferences(
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
    val subtitlesEnabled: Boolean = true,
    val subtitleMode: SubtitleMode = SubtitleMode.SMART,
    val autoLandscapeVideo: Boolean = true,
    val hasLocalAudioOverride: Boolean = false,
    val hasLocalSubtitleOverride: Boolean = false,
)

/**
 * Remembers user audio, subtitle, and playback orientation preferences across sessions.
 * Server defaults apply whenever a local override has not been set.
 */
interface PlaybackPreferencesStore {
    val preferences: Flow<PlaybackPreferences>

    fun get(): PlaybackPreferences

    fun saveAudioLanguage(language: String?)

    fun saveSubtitlePreference(
        language: String?,
        enabled: Boolean,
    )

    fun saveSubtitleMode(mode: SubtitleMode)

    fun applyServerDefaults(
        audioLanguage: String?,
        subtitleLanguage: String?,
        subtitleMode: SubtitleMode,
    )

    fun resetAudioSubtitleOverrides()

    fun setAutoLandscapeVideo(enabled: Boolean)
}

class InMemoryPlaybackPreferencesStore(
    initial: PlaybackPreferences = PlaybackPreferences(),
) : PlaybackPreferencesStore {
    private val _preferences = MutableStateFlow(initial)
    private var serverAudioLanguage: String? = initial.preferredAudioLanguage
    private var serverSubtitleLanguage: String? = initial.preferredSubtitleLanguage
    private var serverSubtitleMode: SubtitleMode = initial.subtitleMode
    override val preferences: Flow<PlaybackPreferences> = _preferences.asStateFlow()

    override fun get(): PlaybackPreferences = _preferences.value

    override fun saveAudioLanguage(language: String?) {
        _preferences.value =
            _preferences.value.copy(
                preferredAudioLanguage = language?.trim()?.ifEmpty { null },
                hasLocalAudioOverride = true,
            )
    }

    override fun saveSubtitlePreference(
        language: String?,
        enabled: Boolean,
    ) {
        val current = _preferences.value
        val nextMode =
            if (!enabled) {
                SubtitleMode.NEVER
            } else if (current.subtitleMode == SubtitleMode.NEVER) {
                SubtitleMode.SMART
            } else {
                current.subtitleMode
            }
        _preferences.value =
            current.copy(
                preferredSubtitleLanguage = language?.trim()?.ifEmpty { null },
                subtitlesEnabled = enabled,
                subtitleMode = nextMode,
                hasLocalSubtitleOverride = true,
            )
    }

    override fun saveSubtitleMode(mode: SubtitleMode) {
        _preferences.value =
            _preferences.value.copy(
                subtitleMode = mode,
                subtitlesEnabled = mode != SubtitleMode.NEVER,
                hasLocalSubtitleOverride = true,
            )
    }

    override fun applyServerDefaults(
        audioLanguage: String?,
        subtitleLanguage: String?,
        subtitleMode: SubtitleMode,
    ) {
        serverAudioLanguage = audioLanguage?.trim()?.ifEmpty { null }
        serverSubtitleLanguage = subtitleLanguage?.trim()?.ifEmpty { null }
        serverSubtitleMode = subtitleMode
        val current = _preferences.value
        _preferences.value =
            current.copy(
                preferredAudioLanguage =
                    if (current.hasLocalAudioOverride) current.preferredAudioLanguage else serverAudioLanguage,
                preferredSubtitleLanguage =
                    if (current.hasLocalSubtitleOverride) current.preferredSubtitleLanguage else serverSubtitleLanguage,
                subtitleMode =
                    if (current.hasLocalSubtitleOverride) current.subtitleMode else serverSubtitleMode,
                subtitlesEnabled =
                    if (current.hasLocalSubtitleOverride) current.subtitlesEnabled else serverSubtitleMode != SubtitleMode.NEVER,
            )
    }

    override fun resetAudioSubtitleOverrides() {
        _preferences.value =
            _preferences.value.copy(
                preferredAudioLanguage = serverAudioLanguage,
                preferredSubtitleLanguage = serverSubtitleLanguage,
                subtitleMode = serverSubtitleMode,
                subtitlesEnabled = serverSubtitleMode != SubtitleMode.NEVER,
                hasLocalAudioOverride = false,
                hasLocalSubtitleOverride = false,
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
            val normalized = language?.trim()?.ifEmpty { null }
            prefs
                .edit()
                .putString(KEY_AUDIO_LANG, normalized)
                .putBoolean(KEY_AUDIO_OVERRIDE, true)
                .apply()
            _preferences.value =
                _preferences.value.copy(
                    preferredAudioLanguage = normalized,
                    hasLocalAudioOverride = true,
                )
        }

        override fun saveSubtitlePreference(
            language: String?,
            enabled: Boolean,
        ) {
            val normalized = language?.trim()?.ifEmpty { null }
            val current = _preferences.value
            val nextMode =
                if (!enabled) {
                    SubtitleMode.NEVER
                } else if (current.subtitleMode == SubtitleMode.NEVER) {
                    SubtitleMode.SMART
                } else {
                    current.subtitleMode
                }
            prefs
                .edit()
                .putString(KEY_SUBTITLE_LANG, normalized)
                .putBoolean(KEY_SUBTITLES_ENABLED, enabled)
                .putString(KEY_SUBTITLE_MODE, nextMode.wireValue)
                .putBoolean(KEY_SUBTITLE_OVERRIDE, true)
                .apply()
            _preferences.value =
                current.copy(
                    preferredSubtitleLanguage = normalized,
                    subtitlesEnabled = enabled,
                    subtitleMode = nextMode,
                    hasLocalSubtitleOverride = true,
                )
        }

        override fun saveSubtitleMode(mode: SubtitleMode) {
            val enabled = mode != SubtitleMode.NEVER
            prefs
                .edit()
                .putString(KEY_SUBTITLE_MODE, mode.wireValue)
                .putBoolean(KEY_SUBTITLES_ENABLED, enabled)
                .putBoolean(KEY_SUBTITLE_OVERRIDE, true)
                .apply()
            _preferences.value =
                _preferences.value.copy(
                    subtitleMode = mode,
                    subtitlesEnabled = enabled,
                    hasLocalSubtitleOverride = true,
                )
        }

        override fun applyServerDefaults(
            audioLanguage: String?,
            subtitleLanguage: String?,
            subtitleMode: SubtitleMode,
        ) {
            val normalizedAudio = audioLanguage?.trim()?.ifEmpty { null }
            val normalizedSub = subtitleLanguage?.trim()?.ifEmpty { null }
            prefs
                .edit()
                .putString(KEY_SERVER_AUDIO_LANG, normalizedAudio)
                .putString(KEY_SERVER_SUBTITLE_LANG, normalizedSub)
                .putString(KEY_SERVER_SUBTITLE_MODE, subtitleMode.wireValue)
                .apply()
            val current = _preferences.value
            _preferences.value =
                current.copy(
                    preferredAudioLanguage =
                        if (current.hasLocalAudioOverride) current.preferredAudioLanguage else normalizedAudio,
                    preferredSubtitleLanguage =
                        if (current.hasLocalSubtitleOverride) current.preferredSubtitleLanguage else normalizedSub,
                    subtitleMode =
                        if (current.hasLocalSubtitleOverride) current.subtitleMode else subtitleMode,
                    subtitlesEnabled =
                        if (current.hasLocalSubtitleOverride) current.subtitlesEnabled else subtitleMode != SubtitleMode.NEVER,
                )
        }

        override fun resetAudioSubtitleOverrides() {
            val serverAudio = prefs.getString(KEY_SERVER_AUDIO_LANG, null)
            val serverSub = prefs.getString(KEY_SERVER_SUBTITLE_LANG, null)
            val serverMode = SubtitleMode.fromWireValue(prefs.getString(KEY_SERVER_SUBTITLE_MODE, null))
            prefs
                .edit()
                .remove(KEY_AUDIO_LANG)
                .remove(KEY_SUBTITLE_LANG)
                .remove(KEY_SUBTITLE_MODE)
                .remove(KEY_SUBTITLES_ENABLED)
                .putBoolean(KEY_AUDIO_OVERRIDE, false)
                .putBoolean(KEY_SUBTITLE_OVERRIDE, false)
                .apply()
            _preferences.value =
                _preferences.value.copy(
                    preferredAudioLanguage = serverAudio,
                    preferredSubtitleLanguage = serverSub,
                    subtitleMode = serverMode,
                    subtitlesEnabled = serverMode != SubtitleMode.NEVER,
                    hasLocalAudioOverride = false,
                    hasLocalSubtitleOverride = false,
                )
        }

        override fun setAutoLandscapeVideo(enabled: Boolean) {
            prefs.edit().putBoolean(KEY_AUTO_LANDSCAPE_VIDEO, enabled).apply()
            _preferences.value = _preferences.value.copy(autoLandscapeVideo = enabled)
        }

        private fun readPrefs(): PlaybackPreferences {
            val hasAudioOverride = prefs.getBoolean(KEY_AUDIO_OVERRIDE, false)
            val hasSubtitleOverride = prefs.getBoolean(KEY_SUBTITLE_OVERRIDE, false)
            val serverAudio = prefs.getString(KEY_SERVER_AUDIO_LANG, null)
            val serverSub = prefs.getString(KEY_SERVER_SUBTITLE_LANG, null)
            val serverMode = SubtitleMode.fromWireValue(prefs.getString(KEY_SERVER_SUBTITLE_MODE, null))
            val subtitleMode =
                if (hasSubtitleOverride) {
                    SubtitleMode.fromWireValue(prefs.getString(KEY_SUBTITLE_MODE, null))
                } else {
                    serverMode
                }
            val subtitlesEnabled =
                if (hasSubtitleOverride) {
                    prefs.getBoolean(KEY_SUBTITLES_ENABLED, subtitleMode != SubtitleMode.NEVER)
                } else {
                    serverMode != SubtitleMode.NEVER
                }
            return PlaybackPreferences(
                preferredAudioLanguage =
                    if (hasAudioOverride) prefs.getString(KEY_AUDIO_LANG, null) else serverAudio,
                preferredSubtitleLanguage =
                    if (hasSubtitleOverride) prefs.getString(KEY_SUBTITLE_LANG, null) else serverSub,
                subtitlesEnabled = subtitlesEnabled,
                subtitleMode = subtitleMode,
                autoLandscapeVideo = prefs.getBoolean(KEY_AUTO_LANDSCAPE_VIDEO, true),
                hasLocalAudioOverride = hasAudioOverride,
                hasLocalSubtitleOverride = hasSubtitleOverride,
            )
        }

        private companion object {
            const val PREFS_NAME = "hearth_playback_prefs"
            const val KEY_AUDIO_LANG = "preferred_audio_language"
            const val KEY_SUBTITLE_LANG = "preferred_subtitle_language"
            const val KEY_SUBTITLES_ENABLED = "subtitles_enabled"
            const val KEY_SUBTITLE_MODE = "subtitle_mode"
            const val KEY_AUDIO_OVERRIDE = "audio_lang_overridden"
            const val KEY_SUBTITLE_OVERRIDE = "subtitle_overridden"
            const val KEY_SERVER_AUDIO_LANG = "server_preferred_audio_language"
            const val KEY_SERVER_SUBTITLE_LANG = "server_preferred_subtitle_language"
            const val KEY_SERVER_SUBTITLE_MODE = "server_subtitle_mode"
            const val KEY_AUTO_LANDSCAPE_VIDEO = "auto_landscape_video"
        }
    }
