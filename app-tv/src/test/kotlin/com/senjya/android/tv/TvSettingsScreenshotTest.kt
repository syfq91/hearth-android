package com.senjya.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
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
class TvSettingsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvSettings() {
        composeRule.setContent {
            SenjyaTvTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvSettingsScreen(
                        uiState =
                            SettingsUiState(
                                username = "testuser",
                                role = "admin",
                                serverUrl = "http://192.168.0.100:8009",
                                serverVersion = "1.0.0",
                                allowCleartext = true,
                            ),
                        actions =
                            SettingsActions(
                                onSignOutClicked = {},
                                onChangeServerClicked = {},
                                onAutoCheckUpdatesDailyChanged = {},
                                onCheckForUpdateClicked = {},
                            ),
                        appVersionName = "0.1.2",
                        modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp),
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
