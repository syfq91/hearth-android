package com.senjya.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.ui.theme.SenjyaTheme
import com.senjya.android.feature.library.LibraryItemsScreen
import com.senjya.android.feature.library.LibraryItemsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class LibraryItemsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleState =
        LibraryItemsUiState(
            library = Library("1", "Anime", LibraryType.TV),
            items =
                listOf(
                    MediaItemSummary("1", "Frieren", "28 episodes", MediaItemType.SERIES, 2023, progressFraction = 0.4f),
                    MediaItemSummary("2", "Dungeon Meshi", "24 episodes", MediaItemType.SERIES, 2024),
                    MediaItemSummary("3", "Odd Taxi", "13 episodes", MediaItemType.SERIES, 2021),
                ),
        )

    @Test
    fun phoneItemsGrid() {
        composeRule.setContent {
            SenjyaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LibraryItemsScreen(
                        uiState = sampleState,
                        onBackClick = {},
                        onItemClick = {},
                        onLoadMore = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletItemsGrid() {
        composeRule.setContent {
            SenjyaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LibraryItemsScreen(
                        uiState = sampleState,
                        onBackClick = {},
                        onItemClick = {},
                        onLoadMore = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
