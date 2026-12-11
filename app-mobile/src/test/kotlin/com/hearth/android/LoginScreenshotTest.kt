package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.settings.LoginScreen
import com.hearth.android.feature.settings.LoginUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class LoginScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun phoneLoginErrorState() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LoginScreen(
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
