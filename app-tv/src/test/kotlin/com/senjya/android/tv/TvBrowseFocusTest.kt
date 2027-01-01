package com.senjya.android.tv

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.senjya.android.core.model.HomeShelves
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryRecentlyAddedShelf
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.feature.library.HomeUiState
import com.senjya.android.feature.library.LibraryItemsUiState
import com.senjya.android.feature.library.LibraryListUiState
import com.senjya.android.feature.settings.SettingsActions
import com.senjya.android.feature.settings.SettingsUiState
import org.junit.Assert.assertEquals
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
        composeRule.onNodeWithContentDescription("Second Movie").assertIsFocused()
        assertTrue(focusedIds.contains("m2"))

        composeRule.onNodeWithContentDescription("Second Movie").performKeyInput {
            pressKey(Key.DirectionLeft)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("First Movie").assertIsFocused()

        composeRule.onNodeWithContentDescription("First Movie").performKeyInput {
            pressKey(Key.DirectionDown)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Latest Show").assertIsFocused()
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
                    state =
                        TvShellState(
                            settingsUiState = SettingsUiState(),
                            libraryListUiState = LibraryListUiState.Loaded(listOf(movies)),
                            libraryItemsUiState = LibraryItemsUiState(library = movies, items = listOf(firstMovie)),
                            selectedLibraryId = selectedLibraryId,
                            initialDestination = TvDestination.LIBRARIES,
                        ),
                    actions =
                        TvShellActions(
                            settings =
                                SettingsActions(
                                    onSignOutClicked = {},
                                    onChangeServerClicked = {},
                                ),
                            onLibraryClick = { selectedLibraryId = it.id },
                            onBackFromLibraryItems = { selectedLibraryId = null },
                        ),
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
        composeRule.onNodeWithContentDescription("Sample Movie").assertIsFocused()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `back navigation moves from library items to list to header bar to home then exits`() {
        val movies = Library(id = "lib-movies", name = "Movies", type = LibraryType.MOVIE)
        val firstMovie = MediaItemSummary(id = "m1", title = "Sample Movie", type = MediaItemType.MOVIE)
        val homeShelves =
            HomeShelves(
                continueWatching =
                    listOf(MediaItemSummary(id = "h1", title = "Home Movie", type = MediaItemType.MOVIE)),
            )
        var exitCount = 0
        var triggerBack: () -> Unit = {}

        composeRule.setContent {
            val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            triggerBack = { dispatcher?.onBackPressed() }
            var selectedLibraryId by remember { mutableStateOf<String?>("lib-movies") }
            MaterialTheme(colorScheme = darkColorScheme()) {
                BackHandler(enabled = true) { exitCount++ }
                TvAppShell(
                    state =
                        TvShellState(
                            settingsUiState = SettingsUiState(),
                            homeUiState = HomeUiState.Loaded(homeShelves),
                            libraryListUiState = LibraryListUiState.Loaded(listOf(movies)),
                            libraryItemsUiState = LibraryItemsUiState(library = movies, items = listOf(firstMovie)),
                            selectedLibraryId = selectedLibraryId,
                            initialDestination = TvDestination.LIBRARIES,
                        ),
                    actions =
                        TvShellActions(
                            settings =
                                SettingsActions(
                                    onSignOutClicked = {},
                                    onChangeServerClicked = {},
                                ),
                            onLibraryClick = { selectedLibraryId = it.id },
                            onBackFromLibraryItems = { selectedLibraryId = null },
                        ),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Sample Movie").assertIsDisplayed()

        // 1. Library items -> Libraries list
        composeRule.runOnIdle { triggerBack() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Movies").assertIsDisplayed()
        composeRule.onNodeWithText("Movies").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Movies").assertIsFocused()
        assertEquals(0, exitCount)

        // 2. Item on Libraries list -> Libraries tab in header bar
        composeRule.runOnIdle { triggerBack() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Libraries").assertIsFocused()
        assertEquals(0, exitCount)

        // 3. Header bar (Libraries) -> Home tab in header bar
        composeRule.runOnIdle { triggerBack() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsFocused()
        composeRule.onNodeWithText("Home Movie").assertIsDisplayed()
        assertEquals(0, exitCount)

        // 4. Header bar (Home) -> exit app
        composeRule.runOnIdle { triggerBack() }
        composeRule.waitForIdle()
        assertEquals(1, exitCount)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `back from home item moves to home tab then exits`() {
        val homeShelves =
            HomeShelves(
                continueWatching =
                    listOf(MediaItemSummary(id = "h1", title = "Home Movie", type = MediaItemType.MOVIE)),
            )
        var exitCount = 0
        var triggerBack: () -> Unit = {}

        composeRule.setContent {
            val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            triggerBack = { dispatcher?.onBackPressed() }
            MaterialTheme(colorScheme = darkColorScheme()) {
                BackHandler(enabled = true) { exitCount++ }
                TvAppShell(
                    state =
                        TvShellState(
                            settingsUiState = SettingsUiState(),
                            homeUiState = HomeUiState.Loaded(homeShelves),
                            initialDestination = TvDestination.HOME,
                        ),
                    actions =
                        TvShellActions(
                            settings =
                                SettingsActions(
                                    onSignOutClicked = {},
                                    onChangeServerClicked = {},
                                ),
                        ),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Home Movie").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Home Movie").assertIsFocused()

        // 1. Home item -> Home tab
        composeRule.runOnIdle { triggerBack() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsFocused()
        assertEquals(0, exitCount)

        // 2. Home tab -> exit app
        composeRule.runOnIdle { triggerBack() }
        composeRule.waitForIdle()
        assertEquals(1, exitCount)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `gamepad button B moves from item to header bar to home tab`() {
        val movies = Library(id = "lib-movies", name = "Movies", type = LibraryType.MOVIE)
        val homeShelves =
            HomeShelves(
                continueWatching =
                    listOf(MediaItemSummary(id = "h1", title = "Home Movie", type = MediaItemType.MOVIE)),
            )

        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvAppShell(
                    state =
                        TvShellState(
                            settingsUiState = SettingsUiState(),
                            homeUiState = HomeUiState.Loaded(homeShelves),
                            libraryListUiState = LibraryListUiState.Loaded(listOf(movies)),
                            initialDestination = TvDestination.LIBRARIES,
                        ),
                    actions =
                        TvShellActions(
                            settings =
                                SettingsActions(
                                    onSignOutClicked = {},
                                    onChangeServerClicked = {},
                                ),
                        ),
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Movies").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Movies").assertIsFocused()

        // 1. Item -> Libraries tab
        composeRule.onNodeWithText("Movies").performKeyInput { pressKey(Key.ButtonB) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Libraries").assertIsFocused()

        // 2. Libraries tab -> Home tab
        composeRule.onNodeWithText("Libraries").performKeyInput { pressKey(Key.ButtonB) }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Home").assertIsFocused()
        composeRule.onNodeWithText("Home Movie").assertIsDisplayed()
    }
}
