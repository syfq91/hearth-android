package com.senjya.android.core.api

import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackSession
import com.senjya.android.core.model.SubtitleTrackOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DownloadSubtitleSelectionTest {
    @Test
    fun `embedded tracks with extracted urls are downloaded alongside sidecars`() {
        val session =
            PlaybackSession(
                itemId = "item-1",
                fileId = "file-1",
                mode = PlaybackMode.DIRECT_PLAY,
                streamUrl = "http://192.168.0.100:8009/stream/file-1.mkv",
                subtitleTracks =
                    listOf(
                        SubtitleTrackOption(
                            id = "emb:3",
                            streamIndex = 3,
                            label = "English",
                            language = "eng",
                            format = "ass",
                            isExternal = false,
                            url = "http://192.168.0.100:8009/subtitles/emb-3.ass",
                        ),
                        SubtitleTrackOption(
                            id = "emb:4",
                            streamIndex = 4,
                            label = "Japanese",
                            language = "jpn",
                            format = "ass",
                            isExternal = false,
                            url = null,
                        ),
                        SubtitleTrackOption(
                            id = "sidecar-1",
                            streamIndex = null,
                            label = "Spanish",
                            language = "spa",
                            format = "srt",
                            isExternal = true,
                            url = "http://192.168.0.100:8009/subtitles/sidecar-1.srt",
                        ),
                    ),
            )

        val result = downloadableSubtitles(session, File("/tmp/videos/item-1"))

        assertEquals(listOf("emb:3", "sidecar-1"), result.map { it.id })
        assertEquals("http://192.168.0.100:8009/subtitles/emb-3.ass", result[0].remoteUrl)
        assertTrue(result[0].localPath?.endsWith("subtitles/emb:3.ass") == true)
        assertEquals(
            "http://192.168.0.100:8009/subtitles/sidecar-1.srt",
            result[1].remoteUrl,
        )
    }
}
