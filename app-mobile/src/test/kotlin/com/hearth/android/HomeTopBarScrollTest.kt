package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.LibraryRecentlyAddedShelf
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.library.HomeScreen
import com.hearth.android.feature.library.HomeUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class HomeTopBarScrollTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val shelves =
        HomeShelves(
            recentlyAddedByLibrary =
                (1..5).map { index ->
                    LibraryRecentlyAddedShelf(
                        libraryId = "lib$index",
                        libraryName = "Library $index",
                        libraryType = LibraryType.MOVIE,
                        items =
                            listOf(
                                MediaItemSummary(
                                    id = "item$index",
                                    title = "Movie $index",
                                    subtitle = "2024",
                                    type = MediaItemType.MOVIE,
                                ),
                            ),
                    )
                },
        )

    private fun setContent() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(
                        uiState = HomeUiState.Loaded(shelves),
                        onItemClick = {},
                        onRetryClick = {},
                        onDownloadsClick = {},
                        onSearchClick = {},
                        onProfileClick = {},
                    )
                }
            }
        }
    }

    @Test
    fun `top bar hides on scroll down and returns on scroll up`() {
        setContent()
        composeRule.onNodeWithText("Home").assertIsDisplayed()

        composeRule.onRoot().performTouchInput { swipeUp(durationMillis = 500) }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        composeRule.onRoot().captureRoboImage()
        composeRule.onNodeWithText("Home").assertDoesNotExist()

        composeRule.onRoot().performTouchInput { swipeDown(durationMillis = 500) }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Home").assertIsDisplayed()
    }
}
