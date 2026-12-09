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
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class VideoPlayerScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    // The "Ends at" pill renders wall-clock time; pin clock + timezone so
    // screenshots are deterministic across runs and machines.
    private var originalTimeZone: TimeZone? = null

    @Before
    fun setUp() {
        originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        originalTimeZone?.let { TimeZone.setDefault(it) }
    }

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
                        nowMs = FIXED_NOW_MS,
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
                        nowMs = FIXED_NOW_MS,
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    private companion object {
        const val FIXED_NOW_MS = 1_767_225_600_000L // 2026-01-01T00:00:00Z
    }
}
