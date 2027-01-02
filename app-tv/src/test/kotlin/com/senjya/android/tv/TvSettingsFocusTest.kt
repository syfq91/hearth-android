package com.senjya.android.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.senjya.android.feature.settings.ServerEditState
import com.senjya.android.feature.settings.SettingsActions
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
                    state =
                        TvShellState(
                            settingsUiState =
                                SettingsUiState(
                                    username = "testuser",
                                    role = "admin",
                                    serverUrl = "http://192.168.0.100:8009",
                                    localServerUrl = "http://senjya.local:8009",
                                    serverVersion = "1.0.0",
                                    allowCleartext = true,
                                ),
                            initialDestination = TvDestination.SETTINGS,
                            appVersionName = "0.1.2",
                        ),
                    actions =
                        TvShellActions(
                            settings =
                                SettingsActions(
                                    onSignOutClicked = {},
                                    onChangeServerClicked = {},
                                    onEditServerClicked = {},
                                    onPreferredAudioLanguageChanged = {},
                                    onPreferredSubtitleLanguageChanged = {},
                                    onSubtitleModeChanged = {},
                                    onAutoCheckUpdatesDailyChanged = {},
                                    onCheckForUpdateClicked = {},
                                ),
                        ),
                )
            }
        }

        val bottomAction = composeRule.onNodeWithText("Check for updates")
        bottomAction.performScrollTo()
        bottomAction.performSemanticsAction(SemanticsActions.RequestFocus)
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

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `clicking edit addresses keeps settings open and focuses server url field`() {
        var editClicked = false
        composeRule.setContent {
            var isEditing by remember { mutableStateOf(false) }
            var serverUrlInput by remember { mutableStateOf("http://192.168.0.100:8009") }
            var localUrlInput by remember { mutableStateOf("http://senjya.local:8009") }
            SenjyaTvTheme {
                TvAppShell(
                    state =
                        TvShellState(
                            settingsUiState =
                                SettingsUiState(
                                    username = "testuser",
                                    role = "admin",
                                    serverUrl = "http://192.168.0.100:8009",
                                    localServerUrl = "http://senjya.local:8009",
                                    serverVersion = "1.0.0",
                                    allowCleartext = true,
                                    serverEdit =
                                        ServerEditState(
                                            isEditing = isEditing,
                                            serverUrlInput = serverUrlInput,
                                            localUrlInput = localUrlInput,
                                            allowCleartext = true,
                                        ),
                                ),
                            initialDestination = TvDestination.SETTINGS,
                        ),
                    actions =
                        TvShellActions(
                            settings =
                                SettingsActions(
                                    onSignOutClicked = {},
                                    onChangeServerClicked = {},
                                    onEditServerClicked = {
                                        editClicked = true
                                        isEditing = true
                                    },
                                    onEditServerUrlChanged = { serverUrlInput = it },
                                    onEditLocalUrlChanged = { localUrlInput = it },
                                    onSaveServerClicked = { isEditing = false },
                                    onCancelEditServerClicked = { isEditing = false },
                                ),
                        ),
                )
            }
        }

        val editServer = composeRule.onNodeWithText("Edit addresses")
        editServer.performScrollTo()
        editServer.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        editServer.assertIsFocused()

        editServer.performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertTrue("Expected onEditServerClicked to be called", editClicked)

        val urlField = composeRule.onAllNodes(hasSetTextAction())[0]
        urlField.performScrollTo()
        urlField.assertIsDisplayed()
        urlField.assertIsFocused()

        urlField.performClick()
        composeRule.waitForIdle()
        urlField.assertIsDisplayed()
        urlField.assertIsFocused()
    }
}
