package com.hearth.android.core.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.ui.SubtitleView
import com.hearth.android.core.model.FontAttachment
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.SubtitleTrackOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
class AssSubtitleControllerTest {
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
    fun `playSession loads fonts when burnInSubtitles is false and bypasses when true`() =
        runTest {
            val loadedAttachments = mutableListOf<FontAttachment>()
            val bypassedStates = mutableListOf<Boolean>()
            val controller =
                object : AssSubtitleController {
                    override fun wrapRenderersFactory(base: RenderersFactory): RenderersFactory = base

                    override fun wrapExtractorsFactory(base: ExtractorsFactory): ExtractorsFactory = base

                    override fun subtitleParserFactory() = null

                    override fun attachToPlayer(player: Player) = Unit

                    override fun attachToSubtitleView(subtitleView: SubtitleView) = Unit

                    override fun setBypassed(bypassed: Boolean) {
                        bypassedStates += bypassed
                    }

                    override suspend fun loadFonts(attachments: List<FontAttachment>) {
                        loadedAttachments += attachments
                    }

                    override fun release() = Unit
                }

            val holder =
                HearthPlayerHolder(
                    playerFactory =
                        object : HearthPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    assSubtitleController = controller,
                )

            val font = FontAttachment(index = 0, filename = "Arial.ttf", url = "http://192.168.0.100:8009/font/0")

            holder.playSession(
                session =
                    PlaybackSession(
                        itemId = "item-1",
                        fileId = "file-1",
                        mode = PlaybackMode.DIRECT_PLAY,
                        streamUrl = "http://192.168.0.100:8009/stream/1",
                        attachments = listOf(font),
                        burnInSubtitles = false,
                    ),
                title = "Anime Ep 1",
            )
            advanceUntilIdle()
            assertFalse(bypassedStates.last())
            assertEquals(listOf(font), loadedAttachments)

            loadedAttachments.clear()
            holder.playSession(
                session =
                    PlaybackSession(
                        itemId = "item-1",
                        fileId = "file-1",
                        mode = PlaybackMode.TRANSCODE_HLS,
                        streamUrl = "http://192.168.0.100:8009/hls/1/master.m3u8",
                        sessionId = "s1",
                        attachments = listOf(font),
                        burnInSubtitles = true,
                    ),
                title = "Anime Ep 1",
            )
            advanceUntilIdle()
            assertTrue(bypassedStates.last())
            assertTrue(loadedAttachments.isEmpty())

            holder.release()
        }

    @Test
    fun `selectSubtitleTrack toggles overlay visibility and requests redraw`() =
        runTest {
            val enabledStates = mutableListOf<Boolean>()
            var redrawCount = 0
            val controller =
                object : AssSubtitleController {
                    override fun wrapRenderersFactory(base: RenderersFactory): RenderersFactory = base

                    override fun wrapExtractorsFactory(base: ExtractorsFactory): ExtractorsFactory = base

                    override fun subtitleParserFactory() = null

                    override fun attachToPlayer(player: Player) = Unit

                    override fun attachToSubtitleView(subtitleView: SubtitleView) = Unit

                    override fun setBypassed(bypassed: Boolean) = Unit

                    override fun setSubtitlesEnabled(enabled: Boolean) {
                        enabledStates += enabled
                    }

                    override fun requestRedraw() {
                        redrawCount++
                    }

                    override suspend fun loadFonts(attachments: List<FontAttachment>) = Unit

                    override fun release() = Unit
                }

            val holder =
                HearthPlayerHolder(
                    playerFactory =
                        object : HearthPlayerFactory {
                            override fun create(): Player = fakePlayer()
                        },
                    mainDispatcher = testDispatcher,
                    mediaItemFactory = { MediaItem.EMPTY },
                    assSubtitleController = controller,
                )

            val track =
                SubtitleTrackOption(
                    id = "emb:1",
                    streamIndex = 1,
                    label = "English",
                    language = "eng",
                    format = "ass",
                    isExternal = false,
                )
            holder.playSession(
                session =
                    PlaybackSession(
                        itemId = "item-1",
                        fileId = "file-1",
                        mode = PlaybackMode.DIRECT_PLAY,
                        streamUrl = "file:///downloads/ep1.mkv",
                        subtitleTracks = listOf(track),
                    ),
                title = "Anime Ep 1",
            )

            holder.selectSubtitleTrack(track)
            assertEquals(listOf(true), enabledStates)
            assertEquals(1, redrawCount)

            holder.selectSubtitleTrack(null)
            assertEquals(listOf(true, false), enabledStates)
            assertEquals(1, redrawCount)

            holder.release()
        }

    private fun fakePlayer(): Player =
        Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getTrackSelectionParameters" -> TrackSelectionParameters.DEFAULT
                "getCurrentTracks" -> Tracks.EMPTY
                "isPlaying" -> false
                "getDuration" -> 0L
                "getCurrentPosition" -> 0L
                "getPlaybackState" -> Player.STATE_IDLE
                "getPlayWhenReady" -> false
                "hashCode" -> 0
                "equals" -> false
                "toString" -> "FakePlayer"
                else -> Unit
            }
        } as Player
}
