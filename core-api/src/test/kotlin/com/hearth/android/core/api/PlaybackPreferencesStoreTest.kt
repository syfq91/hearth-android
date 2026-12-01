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
}
