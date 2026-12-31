package com.senjya.android.core.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleUrlsTest {
    @Test
    fun `ass and ssa formats are recognised`() {
        fun track(format: String) = SubtitleTrackOption(id = "x", label = "x", format = format, isExternal = true)
        assertTrue(track("ass").isAssFormat())
        assertTrue(track("SSA").isAssFormat())
        assertFalse(track("vtt").isAssFormat())
        assertFalse(track("srt").isAssFormat())
    }
}
