package com.hearth.android.tv

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryRecentlyAddedShelf
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.feature.library.HomeUiState
import com.hearth.android.feature.library.LibraryItemsUiState
import com.hearth.android.feature.library.LibraryListUiState
import com.hearth.android.feature.settings.SettingsUiState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvBrowseFocusTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `tv library list hides book libraries`() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvLibraryListScreen(
                    uiState =
                        LibraryListUiState.Loaded(
                            listOf(
                                Library(id = "1", name = "Movies", type = LibraryType.MOVIE),
                                Library(id = "2", name = "Books", type = LibraryType.BOOK),
                                Library(id = "3", name = "Music", type = LibraryType.MUSIC),
                            ),
                        ),
                    onLibraryClick = {},
                    onRetryClick = {},
                )
            }
        }

        composeRule.onNodeWithText("Movies").assertIsDisplayed()
        composeRule.onNodeWithText("Music").assertIsDisplayed()
        composeRule.onNodeWithText("Books").assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tv home restores focus to last focused item and supports dpad navigation`() {
        val focusedIds = mutableListOf<String>()
        val shelves =
            HomeShelves(
                continueWatching =
                    listOf(
                        MediaItemSummary(id = "m1", title = "First Movie", type = MediaItemType.MOVIE),
                        MediaItemSummary(id = "m2", title = "Second Movie", type = MediaItemType.MOVIE),
                    ),
                recentlyAddedByLibrary =
                    listOf(
                        LibraryRecentlyAddedShelf(
                            libraryId = "lib-books",
                            libraryName = "Books",
                            libraryType = LibraryType.BOOK,
                            items =
                                listOf(
                                    MediaItemSummary(id = "b1", title = "Hidden Book", type = MediaItemType.BOOK),
                                ),
                        ),
                        LibraryRecentlyAddedShelf(
                            libraryId = "lib-tv",
                            libraryName = "TV",
                            libraryType = LibraryType.TV,
                            items =
                                listOf(
                                    MediaItemSummary(id = "s1", title = "Latest Show", type = MediaItemType.SERIES),
                                ),
                        ),
                    ),
            )

        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvHomeScreen(
                    uiState = HomeUiState.Loaded(shelves),
                    onItemClick = {},
                    onRetryClick = {},
                    lastFocusedItemId = "m2",
                    onItemFocused = { focusedIds += it },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Hidden Book").assertDoesNotExist()
        composeRule.onNodeWithText("Second Movie").assertIsFocused()
        assertTrue(focusedIds.contains("m2"))

        composeRule.onNodeWithText("Second Movie").performKeyInput {
            pressKey(Key.DirectionLeft)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("First Movie").assertIsFocused()

        composeRule.onNodeWithText("First Movie").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Latest Show").assertIsFocused()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `selecting library in libraries tab stays on libraries tab`() {
        val movies = Library(id = "lib-movies", name = "Movies", type = LibraryType.MOVIE)
        val firstMovie = MediaItemSummary(id = "m1", title = "Sample Movie", type = MediaItemType.MOVIE)
        composeRule.setContent {
            var selectedLibraryId by remember { mutableStateOf<String?>(null) }
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvAppShell(
                    settingsUiState = SettingsUiState(),
                    onSignOutClicked = {},
                    onChangeServerClicked = {},
                    initialDestination = TvDestination.LIBRARIES,
                    libraryListUiState = LibraryListUiState.Loaded(listOf(movies)),
                    libraryItemsUiState = LibraryItemsUiState(library = movies, items = listOf(firstMovie)),
                    selectedLibraryId = selectedLibraryId,
                    onLibraryClick = { selectedLibraryId = it.id },
                    onBackFromLibraryItems = { selectedLibraryId = null },
                )
            }
        }

        composeRule.onNodeWithText("Movies").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Movies").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Back").assertDoesNotExist()
        composeRule.onNodeWithText("Sample Movie").assertIsDisplayed()
        composeRule.onNodeWithText("Sample Movie").assertIsFocused()
    }
}
