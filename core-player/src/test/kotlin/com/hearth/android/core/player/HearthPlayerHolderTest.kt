package com.hearth.android.core.player

import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.SubtitleTrackOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class HearthPlayerHolderTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `isVideoDecoderError detects decoder failures only`() {
        assertTrue(
            isVideoDecoderError(
                RuntimeException(
                    "MediaCodecVideoRenderer error, format_supported=NO_EXCEEDS_CAPABILITIES",
                    RuntimeException("Decoder failed: c2.mtk.hevc.decoder"),
                ),
            ),
        )
        assertTrue(
            isVideoDecoderError(
                RuntimeException("wrap", RuntimeException("Decoder failed: c2.mtk.hevc.decoder")),
            ),
        )
        assertFalse(isVideoDecoderError(RuntimeException("network timeout")))
        assertFalse(isVideoDecoderError(null))
    }

    @Test
    fun `repeated open and release creates and releases players cleanly`() {
        var createCount = 0
        var releaseCount = 0
        val holder =
            HearthPlayerHolder(
                playerFactory =
                    object : HearthPlayerFactory {
                        override fun create(): Player {
                            createCount++
                            return fakePlayer(onRelease = { releaseCount++ })
                        }
                    },
                mainDispatcher = testDispatcher,
                mediaItemFactory = { MediaItem.EMPTY },
            )

        val first = holder.acquirePlayer()
        assertSame(first, holder.acquirePlayer())

        holder.playSession(
            session =
                PlaybackSession(
                    itemId = "item-1",
                    fileId = "item-1",
                    mode = PlaybackMode.DIRECT_PLAY,
                    streamUrl = "http://example.com/stream.mp4",
                ),
            title = "Movie 1",
        )
        assertEquals("item-1", holder.state.value.itemId)
        holder.seekTo(12_000L)
        assertEquals(12_000L, holder.state.value.positionMs)

        holder.release()
        assertNull(holder.currentPlayerOrNull())
        assertEquals(1, releaseCount)
        assertNull(holder.state.value.itemId)

        val second = holder.acquirePlayer()
        assertNotSame(first, second)
        assertEquals(2, createCount)

        holder.release()
        assertEquals(2, releaseCount)
    }

    @Test
    fun `hls seek posts to the server before seeking the player`() {
        val events = mutableListOf<String>()
        val holder =
            HearthPlayerHolder(
                playerFactory =
                    object : HearthPlayerFactory {
                        override fun create(): Player = fakePlayer(onSeek = { events += "player-seek:$it" })
                    },
                mainDispatcher = testDispatcher,
                mediaItemFactory = { MediaItem.EMPTY },
            )

        holder.playSession(
            session =
                PlaybackSession(
                    itemId = "item-1",
                    fileId = "file-1",
                    mode = PlaybackMode.TRANSCODE_HLS,
                    streamUrl = "http://example.com/hls/s1/master.m3u8",
                    sessionId = "s1",
                ),
            title = "Movie 1",
            startPositionMs = 0L,
            onHlsSeek = { sessionId, seconds -> events += "server-seek:$sessionId:$seconds" },
        )

        holder.seekTo(12_000L)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf("server-seek:s1:12.0", "player-seek:12000"), events)
        assertEquals(12_000L, holder.state.value.positionMs)
        holder.release()
    }

    @Test
    fun `container text tracks map to subtitle options in order`() {
        val options = subtitleTracksFixture().toSubtitleTrackOptions()

        assertEquals(2, options.size)
        assertEquals("container:2", options[0].id)
        assertEquals("srt", options[0].format)
        assertEquals("es", options[0].language)
        assertEquals("container:3", options[1].id)
        assertEquals("ass", options[1].format)
        assertEquals("en", options[1].language)
        assertEquals("English", options[1].label)
        assertFalse(options[1].isExternal)
    }

    @Test
    fun `subtitle candidate matching tolerates missing container language`() {
        val desired =
            SubtitleTrackOption(
                id = "container:3",
                label = "English subs",
                language = null,
                format = "ass",
                isExternal = false,
            )
        val candidates =
            listOf(
                SubtitleTrackCandidate(0, 0, "es", "Spanish", MimeTypes.APPLICATION_SUBRIP, null, 0),
                SubtitleTrackCandidate(1, 0, "und", "English subs", MimeTypes.TEXT_SSA, null, 1),
            )

        val match = findSubtitleTrackCandidate(candidates, desired, desiredOrdinal = 1)

        assertEquals(1, match?.groupIndex)
    }

    @Test
    fun `subtitle candidate matching normalizes iso language codes`() {
        val desired =
            SubtitleTrackOption(
                id = "emb:2",
                label = "English",
                language = "eng",
                format = "vtt",
                isExternal = false,
            )
        val candidates =
            listOf(
                SubtitleTrackCandidate(0, 0, "ja", "Japanese", MimeTypes.TEXT_VTT, null, 0),
                SubtitleTrackCandidate(1, 0, "en", "English", MimeTypes.TEXT_VTT, null, 1),
            )

        val match = findSubtitleTrackCandidate(candidates, desired, desiredOrdinal = null)

        assertEquals(1, match?.groupIndex)
    }

    @Test
    fun `subtitle candidate matching rejects unrelated tracks`() {
        val desired =
            SubtitleTrackOption(
                id = "emb:5",
                label = "Japanese",
                language = "jpn",
                format = "ass",
                isExternal = false,
            )
        val candidates =
            listOf(
                SubtitleTrackCandidate(0, 0, "es", "Spanish", MimeTypes.APPLICATION_SUBRIP, null, 0),
            )

        assertNull(findSubtitleTrackCandidate(candidates, desired, desiredOrdinal = null))
    }

    @Test
    fun `selected embedded ASS track gets explicit override when tracks arrive`() {
        var capturedListener: Player.Listener? = null
        var capturedParams: TrackSelectionParameters? = null
        val holder =
            HearthPlayerHolder(
                playerFactory =
                    object : HearthPlayerFactory {
                        override fun create(): Player =
                            fakePlayer(
                                onListener = { capturedListener = it },
                                onTrackSelectionParameters = { capturedParams = it },
                            )
                    },
                mainDispatcher = testDispatcher,
                mediaItemFactory = { MediaItem.EMPTY },
            )
        val assTrack =
            SubtitleTrackOption(
                id = "container:3",
                label = "English subs",
                language = null,
                format = "ass",
                isExternal = false,
            )
        holder.playSession(
            session =
                PlaybackSession(
                    itemId = "item-1",
                    fileId = "file-1",
                    mode = PlaybackMode.DIRECT_PLAY,
                    streamUrl = "file:///tmp/item-1.bin",
                ),
            title = "Anime Ep 1",
        )
        holder.selectSubtitleTrack(assTrack)

        capturedListener?.onTracksChanged(subtitleTracksFixture())

        val override = capturedParams?.overrides?.values?.singleOrNull()
        assertEquals("container:3", "container:${override?.mediaTrackGroup?.getFormat(0)?.id}")
        holder.release()
    }

    private fun subtitleTracksFixture(): Tracks {
        fun format(
            id: String,
            mime: String,
            language: String?,
            label: String?,
        ): Format =
            Format
                .Builder()
                .setId(id)
                .setSampleMimeType(mime)
                .setLanguage(language)
                .setLabel(label)
                .build()

        fun group(format: Format): Tracks.Group =
            Tracks.Group(
                TrackGroup(format),
                false,
                intArrayOf(0),
                booleanArrayOf(false),
            )

        return Tracks(
            listOf(
                group(format("0", MimeTypes.VIDEO_H264, "und", "Video")),
                group(format("2", MimeTypes.APPLICATION_SUBRIP, "es", "Spanish")),
                group(format("3", MimeTypes.TEXT_SSA, "en", "English")),
            ),
        )
    }

    private fun fakePlayer(
        onRelease: () -> Unit = {},
        onSeek: (Long) -> Unit = {},
        onListener: (Player.Listener) -> Unit = {},
        onTrackSelectionParameters: (TrackSelectionParameters) -> Unit = {},
    ): Player =
        Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, args ->
            when (method.name) {
                "release" -> {
                    onRelease()
                    Unit
                }
                "addListener" -> {
                    onListener(args?.firstOrNull() as Player.Listener)
                    Unit
                }
                "setTrackSelectionParameters" -> {
                    onTrackSelectionParameters(args?.firstOrNull() as TrackSelectionParameters)
                    Unit
                }
                "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                "getCurrentTracks" -> Tracks.EMPTY
                "seekTo" -> {
                    onSeek((args?.firstOrNull() as? Long) ?: 0L)
                    Unit
                }
                "isPlaying" -> false
                "getDuration" -> 60_000L
                "getCurrentPosition" -> 0L
                "getPlaybackState" -> Player.STATE_READY
                "getPlayWhenReady" -> false
                "hashCode" -> 0
                "equals" -> false
                "toString" -> "FakePlayer"
                else -> Unit
            }
        } as Player
}
