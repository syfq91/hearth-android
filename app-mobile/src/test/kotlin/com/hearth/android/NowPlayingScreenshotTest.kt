package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.LyricsParser
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.music.LyricsScreen
import com.hearth.android.feature.music.NowPlayingScreen
import com.hearth.android.feature.music.NowPlayingUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class NowPlayingScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val tracks =
        listOf(
            MusicTrack(
                id = "t1",
                title = "Merry-Go-Round of Life",
                artistName = "Joe Hisaishi",
                albumTitle = "Howl's Moving Castle",
                trackNumber = 1,
                durationMs = 234_000L,
                streamUrl = "http://localhost/audio/1",
                lyrics = "[00:10.00]Ashita no asa mo\n[00:30.00]Kaze ga fuku\n[00:50.00]Yume no mukou e",
                isFavorite = true,
            ),
            MusicTrack(
                id = "t2",
                title = "The Promise of the World",
                artistName = "Joe Hisaishi",
                albumTitle = "Howl's Moving Castle",
                trackNumber = 2,
                durationMs = 208_000L,
                streamUrl = "http://localhost/audio/2",
            ),
        )

    private val sampleState =
        NowPlayingUiState(
            album = MusicAlbum("a1", "Howl's Moving Castle", artistName = "Joe Hisaishi", tracks = tracks),
            playback =
                MusicPlaybackState(
                    queue = MusicQueue(tracks),
                    currentIndex = 0,
                    isPlaying = true,
                    positionMs = 60_000L,
                    durationMs = 234_000L,
                ),
            lyrics = LyricsParser.parse(tracks[0].lyrics)!!,
            isFavorite = true,
        )

    @Test
    fun phoneNowPlaying() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NowPlayingScreen(
                        uiState = sampleState,
                        onCollapseClick = {},
                        onCloseClick = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onPrevious = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onMoveInQueue = { _, _ -> },
                        onRemoveFromQueue = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w915dp-h412dp-xxhdpi")
    fun phoneLandscapeNowPlaying() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NowPlayingScreen(
                        uiState = sampleState,
                        onCollapseClick = {},
                        onCloseClick = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onPrevious = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onMoveInQueue = { _, _ -> },
                        onRemoveFromQueue = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletNowPlaying() {
        var clickedTrackIndex: Int? = null
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NowPlayingScreen(
                        uiState = sampleState,
                        onCollapseClick = {},
                        onCloseClick = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onPrevious = {},
                        onSeekTo = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onMoveInQueue = { _, _ -> },
                        onRemoveFromQueue = {},
                        onTrackClick = { clickedTrackIndex = it },
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
        composeRule.onNodeWithText("The Promise of the World").performClick()
        assertEquals(1, clickedTrackIndex)
    }

    @Test
    fun phoneNowPlayingLyrics() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LyricsScreen(
                        lyrics = LyricsParser.parse(tracks[0].lyrics)!!,
                        playback = sampleState.playback,
                        onClose = {},
                        onClosePlayerClick = {},
                        onSeekToLine = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onExpandPlayer = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletNowPlayingLyrics() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LyricsScreen(
                        lyrics = LyricsParser.parse(tracks[0].lyrics)!!,
                        playback = sampleState.playback,
                        onClose = {},
                        onClosePlayerClick = {},
                        onSeekToLine = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onExpandPlayer = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
