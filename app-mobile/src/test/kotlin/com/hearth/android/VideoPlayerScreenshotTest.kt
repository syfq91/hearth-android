package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.AudioTrackOption
import com.hearth.android.core.model.PlaybackMode
import com.hearth.android.core.model.PlaybackSession
import com.hearth.android.core.model.PlaybackState
import com.hearth.android.core.model.SubtitleTrackOption
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.video.VideoPlayerScreen
import com.hearth.android.feature.video.VideoPlayerUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class VideoPlayerScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleState =
        VideoPlayerUiState(
            playback =
                PlaybackState(
                    itemId = "item-1",
                    title = "Spirited Away",
                    mode = PlaybackMode.DIRECT_PLAY,
                    isPlaying = true,
                    positionMs = 325_000L,
                    durationMs = 7_500_000L,
                ),
            session =
                PlaybackSession(
                    itemId = "item-1",
                    fileId = "file-1",
                    mode = PlaybackMode.DIRECT_PLAY,
                    streamUrl = "http://localhost/stream/1",
                    audioTracks =
                        listOf(
                            AudioTrackOption(
                                index = 0,
                                codec = "aac",
                                language = "jpn",
                                title = "Japanese",
                                channels = 2,
                            ),
                        ),
                    subtitleTracks =
                        listOf(
                            SubtitleTrackOption(
                                id = "sub-0",
                                streamIndex = 2,
                                label = "English (ASS)",
                                language = "eng",
                                format = "ass",
                                isExternal = false,
                            ),
                        ),
                ),
            selectedAudioIndex = 0,
            selectedSubtitleId = "sub-0",
        )

    @Test
    fun phoneVideoPlayerControls() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VideoPlayerScreen(
                        uiState = sampleState,
                        playerProvider = { null },
                        onBackClick = {},
                        onTogglePlayPause = {},
                        onSeekTo = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletVideoPlayerControls() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VideoPlayerScreen(
                        uiState = sampleState,
                        playerProvider = { null },
                        onBackClick = {},
                        onTogglePlayPause = {},
                        onSeekTo = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
