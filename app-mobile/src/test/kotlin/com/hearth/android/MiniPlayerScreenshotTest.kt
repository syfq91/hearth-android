package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.music.MiniPlayer
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class MiniPlayerScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val playback =
        MusicPlaybackState(
            queue =
                MusicQueue(
                    listOf(
                        MusicTrack(
                            id = "t1",
                            title = "Merry-Go-Round of Life",
                            artistName = "Joe Hisaishi",
                            albumTitle = "Howl's Moving Castle",
                            durationMs = 234_000L,
                            streamUrl = "http://localhost/audio/1",
                        ),
                    ),
                ),
            isPlaying = true,
            positionMs = 60_000L,
            durationMs = 234_000L,
        )

    @Test
    fun phoneMiniPlayer() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MiniPlayer(
                        playback = playback,
                        onExpand = {},
                        onTogglePlayPause = {},
                        onNext = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletMiniPlayer() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MiniPlayer(
                        playback = playback,
                        onExpand = {},
                        onTogglePlayPause = {},
                        onNext = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneMiniPlayerWithLyrics() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MiniPlayer(
                        playback = playback,
                        onExpand = {},
                        onTogglePlayPause = {},
                        onNext = {},
                        hasLyrics = true,
                        onShowLyrics = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
