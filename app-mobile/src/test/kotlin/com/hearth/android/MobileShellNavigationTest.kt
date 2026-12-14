package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.library.ItemDetailUiState
import com.hearth.android.feature.settings.SettingsUiState
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
class MobileShellNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `clicking rail tab from item detail clears detail and navigates`() {
        var selectedItemId by mutableStateOf<String?>("series-1")

        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HearthMobileShell(
                        widthSizeClass = WindowWidthSizeClass.Expanded,
                        settingsUiState = SettingsUiState(username = "testuser"),
                        itemDetailUiState =
                            ItemDetailUiState(
                                detail = MediaDetail.Series(id = "series-1", title = "Frieren"),
                            ),
                        selectedItemId = selectedItemId,
                        onBackFromDetail = { selectedItemId = null },
                        onSignOutClicked = {},
                        onChangeServerClicked = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Frieren").assertIsDisplayed()
        composeRule.onNodeWithText("Libraries").performClick()

        assertNull(selectedItemId)
        composeRule.onNodeWithText("Frieren").assertDoesNotExist()
    }
}
