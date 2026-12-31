package com.senjya.android.tv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.senjya.android.feature.settings.SettingsUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvSettingsFocusTest {
    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `up from top settings control scrolls to top before focusing tab bar`() {
        composeRule.setContent {
            SenjyaTvTheme {
                TvAppShell(
                    settingsUiState =
                        SettingsUiState(
                            username = "testuser",
                            role = "admin",
                            serverUrl = "http://192.168.0.100:8009",
                            localServerUrl = "http://senjya.local:8009",
                            serverVersion = "1.0.0",
                            allowCleartext = true,
                        ),
                    onSignOutClicked = {},
                    onChangeServerClicked = {},
                    onEditServerClicked = {},
                    onPreferredAudioLanguageChanged = {},
                    onPreferredSubtitleLanguageChanged = {},
                    onSubtitleModeChanged = {},
                    onAutoCheckUpdatesDailyChanged = {},
                    onCheckForUpdateClicked = {},
                    appVersionName = "0.1.2",
                    initialDestination = TvDestination.SETTINGS,
                )
            }
        }

        val signOut = composeRule.onNodeWithText("Sign out")
        signOut.performScrollTo()
        signOut.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()

        val editServer = composeRule.onNodeWithText("Edit addresses")
        editServer.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        editServer.assertIsFocused()

        val accountBefore = composeRule.onNodeWithText("Account").getUnclippedBoundsInRoot().top

        editServer.performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()

        val accountAfter = composeRule.onNodeWithText("Account").getUnclippedBoundsInRoot().top
        assertTrue(
            "Expected Account header to scroll down into view (before=$accountBefore, after=$accountAfter)",
            accountAfter > accountBefore,
        )
        composeRule.onNodeWithText("Account").assertIsDisplayed()
        editServer.assertIsFocused()

        editServer.performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsFocused()
    }
}
