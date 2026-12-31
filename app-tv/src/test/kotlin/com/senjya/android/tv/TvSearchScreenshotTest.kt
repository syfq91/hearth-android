package com.senjya.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.Surface
import com.github.takahirom.roborazzi.captureRoboImage
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.SearchResults
import com.senjya.android.feature.library.SearchResultState
import com.senjya.android.feature.library.SearchUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvSearchScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvSearchLoaded() {
        composeRule.setContent {
            SenjyaTvTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvSearchScreen(
                        uiState =
                            SearchUiState(
                                query = "Frieren",
                                resultState =
                                    SearchResultState.Loaded(
                                        SearchResults(
                                            series = listOf(MediaItemSummary("1", "Frieren", "28 episodes", MediaItemType.SERIES)),
                                        ),
                                    ),
                            ),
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
