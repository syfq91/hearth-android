package com.hearth.android.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.hearth.android.feature.settings.ServerConnectionUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvServerConnectionFocusTest {
    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `dpad navigates server url to cleartext toggle and toggles it`() {
        composeRule.setContent {
            var allowCleartext by remember { mutableStateOf(false) }
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvServerConnectionScreen(
                    uiState = ServerConnectionUiState(allowCleartext = allowCleartext),
                    onUrlChanged = {},
                    onLocalUrlChanged = {},
                    onAllowCleartextChanged = { allowCleartext = it },
                    onConnectClicked = {},
                )
            }
        }

        val urlField = composeRule.onAllNodes(hasSetTextAction())[0]
        urlField.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        urlField.assertIsFocused()

        urlField.performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasSetTextAction())[1].assertIsFocused()

        composeRule.onAllNodes(hasSetTextAction())[1].performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNode(isToggleable()).assertIsFocused()

        composeRule.onNode(isToggleable()).performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()
        composeRule.onNode(isToggleable()).assertIsOn()

        composeRule.onNode(isToggleable()).performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Connect").assertIsFocused()

        composeRule.onNodeWithText("Connect").performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()
        composeRule.onNode(isToggleable()).assertIsFocused()
    }
}
