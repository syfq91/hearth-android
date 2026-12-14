package com.hearth.android.core.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HearthMusicPlayerTest {
    private fun tracks(vararg formats: Pair<Format, Int>): Tracks =
        Tracks(
            formats.map { (format, support) ->
                Tracks.Group(
                    TrackGroup(format),
                    false,
                    intArrayOf(support),
                    booleanArrayOf(false),
                )
            },
        )

    @Test
    fun `unsupported audio format is detected so transcode fallback can run`() {
        val alac = Format.Builder().setSampleMimeType("audio/alac").build()
        val tracks = tracks(alac to C.FORMAT_UNSUPPORTED_TYPE)

        assertTrue(tracks.hasUnsupportedAudioTrack())
    }

    @Test
    fun `supported audio format is not treated as a decoder failure`() {
        val aac = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC).build()
        val tracks = tracks(aac to C.FORMAT_HANDLED)

        assertFalse(tracks.hasUnsupportedAudioTrack())
    }

    @Test
    fun `empty tracks and unsupported non-audio tracks are ignored`() {
        assertFalse(Tracks.EMPTY.hasUnsupportedAudioTrack())

        val video = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build()
        assertFalse(tracks(video to C.FORMAT_UNSUPPORTED_SUBTYPE).hasUnsupportedAudioTrack())
    }
}
