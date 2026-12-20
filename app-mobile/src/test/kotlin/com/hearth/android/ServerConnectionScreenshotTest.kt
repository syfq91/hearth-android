package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.core.model.ServerInfo
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.settings.ServerConnectionScreen
import com.hearth.android.feature.settings.ServerConnectionUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ServerConnectionScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun phoneConnectedState() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ServerConnectionScreen(
                        uiState =
                            ServerConnectionUiState(
                                serverUrlInput = "http://192.168.0.100:8009",
                                allowCleartext = true,
                                result =
                                    ServerConnectionResult.Success(
                                        ServerInfo("http://192.168.0.100:8009", "1.0.0", "1"),
                                    ),
                            ),
                        onUrlChanged = {},
                        onLocalUrlChanged = {},
                        onAllowCleartextChanged = {},
                        onConnectClicked = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneCleartextWarningState() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ServerConnectionScreen(
                        uiState =
                            ServerConnectionUiState(
                                serverUrlInput = "http://192.168.0.100:8009",
                                allowCleartext = false,
                                result = ServerConnectionResult.CleartextNotAllowed,
                            ),
                        onUrlChanged = {},
                        onLocalUrlChanged = {},
                        onAllowCleartextChanged = {},
                        onConnectClicked = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletUnreachableState() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ServerConnectionScreen(
                        uiState =
                            ServerConnectionUiState(
                                serverUrlInput = "https://hearth.local",
                                allowCleartext = false,
                                result = ServerConnectionResult.Unreachable("Connection timed out"),
                            ),
                        onUrlChanged = {},
                        onLocalUrlChanged = {},
                        onAllowCleartextChanged = {},
                        onConnectClicked = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
