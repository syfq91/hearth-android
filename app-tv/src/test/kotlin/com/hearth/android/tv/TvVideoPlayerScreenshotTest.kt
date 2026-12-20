package com.hearth.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvVideoPlayerScreenshotTest {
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
                        nowMs = FIXED_NOW_MS,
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

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `info button opens playback info overlay`() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvVideoPlayerScreen(
                    uiState = sampleUiState,
                    playerProvider = { null },
                    onBackClick = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onRetryClick = {},
                )
            }
        }

        composeRule
            .onNodeWithContentDescription("Playback info")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule
            .onNodeWithContentDescription("Playback info")
            .performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onNodeWithText("Direct play").assertIsDisplayed()
        composeRule.onNodeWithText("Japanese • AAC • 2ch").assertIsDisplayed()
        composeRule.onNodeWithText("English (ASS)").assertIsDisplayed()
        composeRule.onNodeWithText("Dismiss").performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onNodeWithText("Direct play").assertDoesNotExist()
    }

    private companion object {
        const val FIXED_NOW_MS = 1_767_225_600_000L // 2026-01-01T00:00:00Z
    }
}
