package com.hearth.android.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPreferencesStoreTest {
    @Test
    fun `in memory store saves and retrieves audio and subtitle preferences`() {
        val store = InMemoryPlaybackPreferencesStore()
        assertEquals(PlaybackPreferences(), store.get())

        store.saveAudioLanguage("jpn")
        assertEquals("jpn", store.get().preferredAudioLanguage)
        assertTrue(store.get().subtitlesEnabled)

        store.saveSubtitlePreference(language = "eng", enabled = true)
        assertEquals("eng", store.get().preferredSubtitleLanguage)
        assertTrue(store.get().subtitlesEnabled)

        store.saveSubtitlePreference(language = null, enabled = false)
        assertNull(store.get().preferredSubtitleLanguage)
        assertFalse(store.get().subtitlesEnabled)
    }

    @Test
    fun `server defaults apply unless overridden locally and reset restores server defaults`() {
        val store = InMemoryPlaybackPreferencesStore()
        store.applyServerDefaults(
            audioLanguage = "jpn",
            subtitleLanguage = "eng",
            subtitleMode = SubtitleMode.ALWAYS,
        )
        assertEquals("jpn", store.get().preferredAudioLanguage)
        assertEquals("eng", store.get().preferredSubtitleLanguage)
        assertEquals(SubtitleMode.ALWAYS, store.get().subtitleMode)
        assertFalse(store.get().hasLocalAudioOverride)
        assertFalse(store.get().hasLocalSubtitleOverride)

        store.saveAudioLanguage("fra")
        store.saveSubtitleMode(SubtitleMode.NEVER)
        store.applyServerDefaults(
            audioLanguage = "deu",
            subtitleLanguage = "spa",
            subtitleMode = SubtitleMode.SMART,
        )
        assertEquals("fra", store.get().preferredAudioLanguage)
        assertEquals(SubtitleMode.NEVER, store.get().subtitleMode)
        assertFalse(store.get().subtitlesEnabled)
        assertTrue(store.get().hasLocalAudioOverride)
        assertTrue(store.get().hasLocalSubtitleOverride)

        store.resetAudioSubtitleOverrides()
        assertEquals("deu", store.get().preferredAudioLanguage)
        assertEquals("spa", store.get().preferredSubtitleLanguage)
        assertEquals(SubtitleMode.SMART, store.get().subtitleMode)
        assertTrue(store.get().subtitlesEnabled)
        assertFalse(store.get().hasLocalAudioOverride)
        assertFalse(store.get().hasLocalSubtitleOverride)
    }
}
