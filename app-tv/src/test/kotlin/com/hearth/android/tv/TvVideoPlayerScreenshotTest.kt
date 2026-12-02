package com.hearth.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.AudioTrackOption
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackQuality
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.PlaybackState
import com.hearth.android.core.model.SubtitleTrackOption
import com.hearth.android.feature.video.VideoPlayerUiState
import org.junit.Assert.assertEquals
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
class TvVideoPlayerScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleUiState =
        VideoPlayerUiState(
            playback =
                PlaybackState(
                    title = "Spirited Away",
                    isPlaying = true,
                    positionMs = 1_500_000L,
                    durationMs = 7_500_000L,
                ),
            session =
                PlaybackSession(
                    itemId = "movie-1",
                    fileId = "file-1",
                    streamUrl = "http://localhost/stream/1",
                    mode = PlaybackMode.DIRECT_PLAY,
                    audioTracks =
                        listOf(
                            AudioTrackOption(
                                index = 1,
                                codec = "aac",
                                language = "jpn",
                                title = "Japanese",
                                channels = 2,
                            ),
                        ),
                    subtitleTracks =
                        listOf(
                            SubtitleTrackOption(
                                id = "sub-1",
                                streamIndex = 2,
                                label = "English",
                                language = "eng",
                                format = "ass",
                                isExternal = false,
                            ),
                        ),
                ),
            quality = PlaybackQuality.AUTO,
            selectedAudioIndex = 1,
            selectedSubtitleId = "sub-1",
        )

    @Test
    fun tvVideoPlayerControls() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                    TvPlayerControlsOverlay(
                        visible = true,
                        uiState = sampleUiState,
                        onBackClick = {},
                        onTogglePlayPause = {},
                        onRewind = {},
                        onForward = {},
                        onOpenAudioMenu = {},
                        onOpenSubtitleMenu = {},
                        onOpenQualityMenu = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `media keys toggle play pause and seek`() {
        var toggled = false
        var seekedTo: Long? = null
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvVideoPlayerScreen(
                    uiState = sampleUiState,
                    playerProvider = { null },
                    onBackClick = {},
                    onTogglePlayPause = { toggled = true },
                    onSeekTo = { seekedTo = it },
                    onRetryClick = {},
                )
            }
        }

        composeRule.onRoot().performKeyInput {
            pressKey(Key.MediaPlayPause)
        }
        assertTrue(toggled)

        composeRule.onRoot().performKeyInput {
            pressKey(Key.MediaFastForward)
        }
        assertEquals(1_510_000L, seekedTo)
    }
}
