package com.hearth.android.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleUrlsTest {
    @Test
    fun `ass and ssa formats are recognised`() {
        fun track(format: String) =
            SubtitleTrackOption(id = "x", label = "x", format = format, isExternal = true)
        assertTrue(track("ass").isAssFormat())
        assertTrue(track("SSA").isAssFormat())
        assertFalse(track("vtt").isAssFormat())
        assertFalse(track("srt").isAssFormat())
    }

    @Test
    fun `dedicated ass endpoint url is unchanged`() {
        val url = "http://server/api/v1/subtitles/abc.ass?token=t1"
        assertEquals(url, resolveAssSubtitleUrl(url))
    }

    @Test
    fun `legacy vtt url for an ass sidecar gains raw=true`() {
        assertEquals(
            "http://server/api/v1/subtitles/abc.vtt?raw=true",
            resolveAssSubtitleUrl("http://server/api/v1/subtitles/abc.vtt"),
        )
        assertEquals(
            "http://server/api/v1/subtitles/abc.vtt?token=t1&raw=true",
            resolveAssSubtitleUrl("http://server/api/v1/subtitles/abc.vtt?token=t1"),
        )
    }

    @Test
    fun `existing raw param and local file urls are unchanged`() {
        val raw = "http://server/api/v1/subtitles/abc.vtt?raw=true"
        assertEquals(raw, resolveAssSubtitleUrl(raw))
        val file = "file:///data/subtitles/abc.ass"
        assertEquals(file, resolveAssSubtitleUrl(file))
    }
}
