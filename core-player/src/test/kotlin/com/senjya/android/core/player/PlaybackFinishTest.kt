package com.senjya.android.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackFinishTest {
    @Test
    fun `reports finished playback and releases player`() {
        var finishedId: String? = null
        var released = false
        var refreshed = false

        finishVideoPlayback(
            hasEnded = true,
            playbackCompleted = false,
            playbackItemId = "item-1",
            fallbackItemId = "fallback",
            onFinished = { finishedId = it },
            releasePlayer = { released = true },
            onRefreshHome = { refreshed = true },
        )

        assertEquals("item-1", finishedId)
        assertTrue(released)
        assertTrue(refreshed)
    }

    @Test
    fun `uses fallback id when playback item id is blank`() {
        var finishedId: String? = null

        finishVideoPlayback(
            hasEnded = false,
            playbackCompleted = true,
            playbackItemId = " ",
            fallbackItemId = "fallback",
            onFinished = { finishedId = it },
            releasePlayer = {},
            onRefreshHome = {},
        )

        assertEquals("fallback", finishedId)
    }

    @Test
    fun `does not report completion for an unfinished video`() {
        var finishedId: String? = null
        var released = false

        finishVideoPlayback(
            hasEnded = false,
            playbackCompleted = false,
            playbackItemId = "item-1",
            fallbackItemId = null,
            onFinished = { finishedId = it },
            releasePlayer = { released = true },
            onRefreshHome = {},
        )

        assertEquals(null, finishedId)
        assertTrue(released)
    }
}
