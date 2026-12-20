package com.hearth.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.core.model.ServerInfo
import com.hearth.android.feature.settings.ServerConnectionUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvServerConnectionScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvConnectedState() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvServerConnectionScreen(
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
}
