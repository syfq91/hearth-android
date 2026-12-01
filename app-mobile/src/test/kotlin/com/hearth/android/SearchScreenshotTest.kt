package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.PersonResult
import com.hearth.android.core.model.SearchResults
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.library.SearchResultState
import com.hearth.android.feature.library.SearchScreen
import com.hearth.android.feature.library.SearchUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class SearchScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleState =
        SearchUiState(
            query = "Frieren",
            resultState =
                SearchResultState.Loaded(
                    SearchResults(
                        series = listOf(MediaItemSummary("1", "Frieren", "28 episodes", MediaItemType.SERIES)),
                        people = listOf(PersonResult("p1", "Atsumi Tanezaki", "Actor")),
                    ),
                ),
        )

    @Test
    fun phoneSearchLoaded() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SearchScreen(
                        uiState = sampleState,
                        onQueryChanged = {},
                        onSearchSubmitted = {},
                        onItemClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletSearchLoaded() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SearchScreen(
                        uiState = sampleState,
                        onQueryChanged = {},
                        onSearchSubmitted = {},
                        onItemClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
