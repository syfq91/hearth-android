package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.settings.SettingsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class MobileShellScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleSettings =
        SettingsUiState(
            username = "testuser",
            role = "user",
            serverUrl = "http://192.168.0.100:8009",
            serverVersion = "1.0.0",
            allowCleartext = true,
        )

    private val samplePlayback =
        MusicPlaybackState(
            queue =
                MusicQueue(
                    listOf(
                        MusicTrack(
                            id = "t1",
                            title = "Merry-Go-Round of Life",
                            artistName = "Joe Hisaishi",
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
    fun phoneBottomBarHome() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HearthMobileShell(
                        widthSizeClass = WindowWidthSizeClass.Compact,
                        settingsUiState = sampleSettings,
                        onSignOutClicked = {},
                        onChangeServerClicked = {},
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Profile").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneProfile() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HearthMobileShell(
                        widthSizeClass = WindowWidthSizeClass.Compact,
                        settingsUiState = sampleSettings,
                        onSignOutClicked = {},
                        onChangeServerClicked = {},
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.onNodeWithText("testuser").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletNavigationRailSettings() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HearthMobileShell(
                        widthSizeClass = WindowWidthSizeClass.Expanded,
                        settingsUiState = sampleSettings,
                        onSignOutClicked = {},
                        onChangeServerClicked = {},
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.onNodeWithText("http://192.168.0.100:8009").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w915dp-h412dp-xxhdpi")
    fun phoneLandscapeMiniPlayerAtBottom() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HearthMobileShell(
                        widthSizeClass = WindowWidthSizeClass.Expanded,
                        settingsUiState = sampleSettings,
                        onSignOutClicked = {},
                        onChangeServerClicked = {},
                        nowPlaying = samplePlayback,
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("Profile").performClick()
        composeRule.onNodeWithText("Sign out").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }
}
