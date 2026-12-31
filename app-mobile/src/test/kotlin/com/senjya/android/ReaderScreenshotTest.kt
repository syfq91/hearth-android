package com.senjya.android

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.ReaderPageTurnMode
import com.senjya.android.core.model.ReaderPreferences
import com.senjya.android.core.model.ReaderTheme
import com.senjya.android.core.ui.theme.SenjyaTheme
import com.senjya.android.feature.music.MiniPlayer
import com.senjya.android.feature.reader.ReaderControlsOverlay
import com.senjya.android.feature.reader.ReaderSettingsSheet
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ReaderScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun phoneReaderControls() {
        composeRule.setContent {
            SenjyaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ReaderControlsOverlay(
                            visible = true,
                            title = "Adachi and Shimamura Vol. 1",
                            chapterTitle = "Chapter 2: Cherry Blossoms",
                            percentage = 42.5,
                            pageLabel = "120/320",
                            clockTime = "9:41",
                            onBackClick = {},
                            onTocClick = {},
                            onSettingsClick = {},
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletReaderControls() {
        composeRule.setContent {
            SenjyaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ReaderControlsOverlay(
                            visible = true,
                            title = "Adachi and Shimamura Vol. 1",
                            chapterTitle = "Chapter 2: Cherry Blossoms",
                            percentage = 42.5,
                            pageLabel = "120/320",
                            clockTime = "9:41",
                            onBackClick = {},
                            onTocClick = {},
                            onSettingsClick = {},
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneReaderControlsWithMiniPlayer() {
        val track =
            MusicTrack(
                id = "t1",
                title = "Merry-Go-Round of Life",
                artistName = "Joe Hisaishi",
                durationMs = 234_000L,
                streamUrl = "http://localhost/audio/1",
            )
        composeRule.setContent {
            SenjyaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ReaderControlsOverlay(
                            visible = true,
                            title = "Adachi and Shimamura Vol. 1",
                            chapterTitle = "Chapter 2: Cherry Blossoms",
                            percentage = 42.5,
                            pageLabel = "120/320",
                            showStatusBar = false,
                            onBackClick = {},
                            onTocClick = {},
                            onSettingsClick = {},
                            bottomControls = {
                                MiniPlayer(
                                    playback =
                                        MusicPlaybackState(
                                            queue = MusicQueue(listOf(track)),
                                            isPlaying = true,
                                            positionMs = 60_000L,
                                            durationMs = 234_000L,
                                        ),
                                    onExpand = {},
                                    onTogglePlayPause = {},
                                    onNext = {},
                                )
                            },
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneReaderSettingsSheet() {
        composeRule.setContent {
            SenjyaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ReaderSettingsSheet(
                        preferences =
                            ReaderPreferences(
                                theme = ReaderTheme.SYSTEM,
                                fontSizePercent = 120,
                                pageTurnMode = ReaderPageTurnMode.PAGINATED,
                            ),
                        onDismiss = {},
                        onThemeSelected = {},
                        onPageTurnModeSelected = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
