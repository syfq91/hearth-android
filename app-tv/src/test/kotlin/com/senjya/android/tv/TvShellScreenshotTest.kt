package com.senjya.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.tv.material3.Surface
import com.github.takahirom.roborazzi.captureRoboImage
import com.senjya.android.feature.settings.SettingsActions
import com.senjya.android.feature.settings.SettingsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvShellScreenshotTest {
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

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun tvShellDpadNavigationAndSettings() {
        composeRule.setContent {
            SenjyaTvTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvAppShell(
                        state =
                            TvShellState(
                                settingsUiState = sampleSettings,
                                clockText = "10:30 AM",
                            ),
                        actions =
                            TvShellActions(
                                settings =
                                    SettingsActions(
                                        onSignOutClicked = {},
                                        onChangeServerClicked = {},
                                    ),
                            ),
                    )
                }
            }
        }
        composeRule.onAllNodesWithText("Home").onFirst().requestFocus()
        composeRule.onRoot().performKeyInput {
            // Home -> Libraries -> Favorites -> Search -> Settings
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionRight)
            pressKey(Key.DirectionRight)
        }
        composeRule.onNodeWithText("testuser").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage()
    }
}
