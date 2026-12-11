package com.hearth.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.LoginResult
import com.hearth.android.feature.settings.LoginUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvLoginScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvLoginScreen() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvLoginScreen(
                        uiState =
                            LoginUiState(
                                serverUrl = "http://192.168.0.100:8009",
                                username = "testuser",
                                result = LoginResult.InvalidCredentials,
                            ),
                        onUsernameChanged = {},
                        onPasswordChanged = {},
                        onRememberMeChanged = {},
                        onSignInClicked = {},
                        onChangeServerClicked = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
