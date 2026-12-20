package com.hearth.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.feature.library.HomeUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvFavoritesScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvFavorites() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvFavoritesScreen(
                        uiState =
                            HomeUiState.Loaded(
                                HomeShelves(
                                    favorites =
                                        listOf(
                                            MediaItemSummary(
                                                id = "m1",
                                                title = "Spirited Away",
                                                subtitle = "2001",
                                                type = MediaItemType.MOVIE,
                                                libraryId = "lib-movies",
                                                libraryName = "Movies",
                                                watched = true,
                                            ),
                                            MediaItemSummary(
                                                id = "s1",
                                                title = "Frieren",
                                                subtitle = "28 episodes",
                                                type = MediaItemType.SERIES,
                                                libraryId = "lib-tv",
                                                libraryName = "TV Shows",
                                            ),
                                        ),
                                ),
                            ),
                        onItemClick = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
