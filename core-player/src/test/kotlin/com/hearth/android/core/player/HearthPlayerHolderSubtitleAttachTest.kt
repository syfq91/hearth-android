package com.hearth.android.core.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HearthPlayerHolderSubtitleAttachTest {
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
    fun `embedded ASS on transcode session attaches extracted subtitle url`() {
        val mediaItems = mutableListOf<MediaItem>()
        val holder =
            HearthPlayerHolder(
                playerFactory =
                    object : HearthPlayerFactory {
                        override fun create(): Player = fakePlayer(onMediaItem = { mediaItems += it })
                    },
                mainDispatcher = testDispatcher,
                mediaItemFactory = { MediaItem.fromUri(it) },
            )
        val assTrack =
            SubtitleTrackOption(
                id = "emb:2",
                streamIndex = 2,
                label = "English subs",
                language = "eng",
                format = "ass",
                isExternal = false,
                url = "http://192.168.0.100:8009/media/file-1/subtitles/0.ass",
            )
        holder.playSession(
            session =
                PlaybackSession(
                    itemId = "item-1",
                    fileId = "file-1",
                    mode = PlaybackMode.TRANSCODE_HLS,
                    streamUrl = "http://192.168.0.100:8009/hls/s1/master.m3u8",
                    sessionId = "s1",
                    subtitleTracks = listOf(assTrack),
                ),
            title = "Anime Ep 1",
        )

        holder.selectSubtitleTrack(assTrack)

        val configs =
            mediaItems
                .last()
                .localConfiguration
                ?.subtitleConfigurations
                .orEmpty()
        assertEquals(1, configs.size)
        assertEquals("2", configs[0].id)
        assertEquals(MimeTypes.TEXT_SSA, configs[0].mimeType)
        holder.release()
    }

    @Test
    fun `disabling subtitles clears existing text track overrides`() {
        val textGroup =
            TrackGroup(
                Format
                    .Builder()
                    .setId("1")
                    .setSampleMimeType(MimeTypes.TEXT_SSA)
                    .setLanguage("en")
                    .build(),
            )
        var params =
            TrackSelectionParameters.DEFAULT
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(textGroup, listOf(0)))
                .build()
        val player =
            Proxy.newProxyInstance(
                Player::class.java.classLoader,
                arrayOf(Player::class.java),
            ) { _, method, args ->
                when (method.name) {
                    "getTrackSelectionParameters" -> params
                    "setTrackSelectionParameters" -> {
                        params = args?.firstOrNull() as TrackSelectionParameters
                        Unit
                    }
                    "hashCode" -> 0
                    "equals" -> false
                    "toString" -> "FakePlayer"
                    else -> Unit
                }
            } as Player

        defaultApplySubtitleTrackSelection(player, language = null, disabled = true)

        assertTrue(params.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT))
        assertTrue(params.overrides.isEmpty())
    }

    private fun fakePlayer(onMediaItem: (MediaItem) -> Unit = {}): Player =
        Proxy.newProxyInstance(
            Player::class.java.classLoader,
            arrayOf(Player::class.java),
        ) { _, method, args ->
            when (method.name) {
                "setMediaItem" -> {
                    onMediaItem(args?.firstOrNull() as MediaItem)
                    Unit
                }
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
