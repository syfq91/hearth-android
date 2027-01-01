package com.senjya.android

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.ui.theme.SenjyaTheme
import com.senjya.android.feature.library.HomeUiState
import com.senjya.android.feature.settings.SettingsUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w840dp-h480dp-xhdpi")
class MobileGamepadTest {
    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `gamepad shortcuts switch tabs open search now playing and go back`() {
        var nowPlayingOpened = false
        val track =
            MusicTrack(
                id = "t1",
                title = "Track 1",
                artistName = "Artist",
                albumTitle = "Album",
                durationMs = 180_000L,
                streamUrl = "http://localhost/audio/1",
            )
        composeRule.setContent {
            SenjyaTheme {
                SenjyaMobileShell(
                    widthSizeClass = WindowWidthSizeClass.Medium,
                    state =
                        MobileShellState(
                            settingsUiState =
                                SettingsUiState(username = "u", role = "user", serverUrl = "http://localhost"),
                            homeUiState = HomeUiState.Empty,
                            nowPlaying = MusicPlaybackState(queue = MusicQueue(items = listOf(track))),
                        ),
                    actions = MobileShellActions(onExpandNowPlaying = { nowPlayingOpened = true }),
                )
            }
        }

        val homeTab = composeRule.onNode(isSelectable() and hasText("Home"))
        val downloadsTab = composeRule.onNode(isSelectable() and hasText("Downloads"))
        homeTab.assertIsSelected()
        homeTab.performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()

        homeTab.performKeyInput { pressKey(Key.ButtonR1) }
        composeRule.waitForIdle()
        downloadsTab.assertIsSelected()

        homeTab.performKeyInput { pressKey(Key.ButtonL1) }
        composeRule.waitForIdle()
        homeTab.assertIsSelected()

        homeTab.performKeyInput { pressKey(Key.ButtonR1) }
        composeRule.waitForIdle()
        homeTab.performKeyInput { pressKey(Key.ButtonB) }
        composeRule.waitForIdle()
        homeTab.assertIsSelected()

        homeTab.performKeyInput { pressKey(Key.ButtonR1) }
        composeRule.waitForIdle()
        homeTab.performKeyInput { pressKey(Key.ButtonSelect) }
        composeRule.waitForIdle()
        homeTab.assertIsSelected()

        homeTab.performKeyInput { pressKey(Key.ButtonX) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search").assertExists()

        homeTab.performKeyInput { pressKey(Key.ButtonB) }
        composeRule.waitForIdle()
        homeTab.assertIsSelected()

        homeTab.performKeyInput { pressKey(Key.ButtonY) }
        composeRule.waitForIdle()
        assertTrue("Expected ButtonY to open now playing", nowPlayingOpened)
    }
}
