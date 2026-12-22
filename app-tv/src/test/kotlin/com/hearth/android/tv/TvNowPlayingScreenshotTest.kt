package com.hearth.android.tv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.LyricsParser
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.feature.music.NowPlayingUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvNowPlayingScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val tracks =
        listOf(
            MusicTrack(
                id = "t1",
                title = "Merry-Go-Round of Life",
                artistName = "Joe Hisaishi",
                albumTitle = "Howl's Moving Castle",
                durationMs = 234_000L,
                streamUrl = "http://localhost/audio/1",
                lyrics = "[00:10.00]Ashita no asa mo\n[00:30.00]Kaze ga fuku\n[00:50.00]Yume no mukou e",
            ),
            MusicTrack(
                id = "t2",
                title = "The Flower Garden",
                artistName = "Joe Hisaishi",
                albumTitle = "Howl's Moving Castle",
                durationMs = 178_000L,
                streamUrl = "http://localhost/audio/2",
            ),
        )

    private val sampleState =
        NowPlayingUiState(
            playback =
                MusicPlaybackState(
                    queue = MusicQueue(items = tracks),
                    currentIndex = 0,
                    isPlaying = true,
                    positionMs = 62_000L,
                    durationMs = 234_000L,
                ),
        )

    @Test
    fun tvNowPlaying() {
        composeRule.setContent {
            MaterialTheme(colorScheme = HearthTvDarkColorScheme) {
                Surface {
                    TvNowPlayingScreen(
                        uiState = sampleState,
                        onBackClick = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onPrevious = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onRemoveFromQueue = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tv now playing responds to media keys`() {
        var toggled = false
        var nextCalled = false
        var prevCalled = false
        composeRule.setContent {
            MaterialTheme(colorScheme = HearthTvDarkColorScheme) {
                Surface {
                    TvNowPlayingScreen(
                        uiState = sampleState,
                        onBackClick = {},
                        onTogglePlayPause = { toggled = true },
                        onNext = { nextCalled = true },
                        onPrevious = { prevCalled = true },
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onRemoveFromQueue = {},
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onRoot().performKeyInput {
            pressKey(Key.MediaPlayPause)
            pressKey(Key.MediaNext)
            pressKey(Key.MediaPrevious)
        }
        assertTrue(toggled)
        assertTrue(nextCalled)
        assertTrue(prevCalled)
    }

    @Test
    fun tvNowPlayingLyrics() {
        val lyricsState =
            sampleState.copy(
                lyrics = LyricsParser.parse(tracks[0].lyrics),
                showLyrics = true,
            )
        composeRule.setContent {
            MaterialTheme(colorScheme = HearthTvDarkColorScheme) {
                Surface {
                    TvNowPlayingScreen(
                        uiState = lyricsState,
                        onBackClick = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onPrevious = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onRemoveFromQueue = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tv now playing favorite button invokes callback`() {
        var favoriteToggled = false
        composeRule.setContent {
            MaterialTheme(colorScheme = HearthTvDarkColorScheme) {
                Surface {
                    TvNowPlayingScreen(
                        uiState = sampleState.copy(isFavorite = false),
                        onBackClick = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        onPrevious = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onRemoveFromQueue = {},
                        onToggleFavorite = { favoriteToggled = true },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Add to favorites").apply {
            performSemanticsAction(SemanticsActions.RequestFocus)
            performKeyInput { pressKey(Key.DirectionCenter) }
        }
        assertTrue(favoriteToggled)
    }
}
