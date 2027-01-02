package com.senjya.android.tv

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
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MediaStreamSummary
import com.senjya.android.core.model.SearchResults
import com.senjya.android.feature.library.ItemDetailUiState
import com.senjya.android.feature.library.SearchResultState
import com.senjya.android.feature.library.SearchUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvDetailSearchTest {
    @get:Rule
    val composeRule = createComposeRule()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tv movie detail focuses play action and starts playback on enter`() {
        var played: Pair<String, String>? = null
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvItemDetailScreen(
                    uiState =
                        ItemDetailUiState(
                            detail =
                                MediaDetail.Movie(
                                    id = "m-1",
                                    title = "Spirited Away",
                                    year = 2001,
                                    runtimeSeconds = 7500,
                                    genres = listOf("Animation", "Fantasy"),
                                ),
                        ),
                    onBackClick = {},
                    onSeasonSelected = {},
                    onRetryClick = {},
                    onPlayClick = { id, title -> played = id to title },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Play").assertIsFocused()
        composeRule.onNodeWithText("Play").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals("m-1" to "Spirited Away", played)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tv movie detail shows resume restart watched and favorite actions`() {
        var restarted: Pair<String, String>? = null
        var toggledWatched = false
        var toggledFavorite = false
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvItemDetailScreen(
                    uiState =
                        ItemDetailUiState(
                            detail =
                                MediaDetail.Movie(
                                    id = "m-1",
                                    title = "Spirited Away",
                                    year = 2001,
                                    positionMs = 120_000L,
                                    mediaStreams =
                                        MediaStreamSummary(
                                            video = listOf("HEVC • 1920x1080 • 8.5 Mbps"),
                                            audio = listOf("Japanese • AAC • 2ch"),
                                            subtitles = listOf("English • ASS • External"),
                                            videoBadges = listOf("1080p", "HEVC", "HDR"),
                                        ),
                                ),
                        ),
                    onBackClick = {},
                    onSeasonSelected = {},
                    onRetryClick = {},
                    onPlayClick = { _, _ -> },
                    onPlayFromStartClick = { id, title -> restarted = id to title },
                    onToggleWatched = { toggledWatched = true },
                    onToggleFavorite = { toggledFavorite = true },
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Resume").assertIsFocused()
        composeRule.onNodeWithContentDescription("Start from beginning").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithText("Start from beginning").assertIsDisplayed()
        composeRule.onNodeWithText("Start from beginning").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals("m-1" to "Spirited Away", restarted)

        composeRule.onNodeWithContentDescription("Mark as played").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithText("Mark as played").assertIsDisplayed()
        composeRule.onNodeWithText("Mark as played").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(true, toggledWatched)

        composeRule.onNodeWithContentDescription("Add to favorites").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithText("Add to favorites").assertIsDisplayed()
        composeRule.onNodeWithText("Add to favorites").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(true, toggledFavorite)

        composeRule.onNodeWithText("1080p").assertIsDisplayed()
        composeRule.onNodeWithText("HEVC").assertIsDisplayed()
        composeRule.onNodeWithText("HDR").assertIsDisplayed()
        composeRule.onNodeWithText("Audio: Japanese • AAC • 2ch").assertIsDisplayed()
        composeRule.onNodeWithText("Subtitles: English • ASS • External").assertIsDisplayed()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `tv search results open selected item without touch`() {
        var openedItem: MediaItemSummary? = null
        val movie = MediaItemSummary(id = "m-2", title = "My Neighbor Totoro", type = MediaItemType.MOVIE)
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvSearchScreen(
                    uiState =
                        SearchUiState(
                            query = "Totoro",
                            resultState = SearchResultState.Loaded(SearchResults(movies = listOf(movie))),
                        ),
                    onQueryChanged = {},
                    onSearchSubmitted = {},
                    onItemClick = { openedItem = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("My Neighbor Totoro").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("My Neighbor Totoro").performKeyInput {
            pressKey(Key.DirectionCenter)
        }
        assertEquals(movie, openedItem)
    }
}
