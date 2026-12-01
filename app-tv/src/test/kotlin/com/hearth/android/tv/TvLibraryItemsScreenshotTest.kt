package com.hearth.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.feature.library.LibraryItemsUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvLibraryItemsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvItemsGrid() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvLibraryItemsScreen(
                        uiState =
                            LibraryItemsUiState(
                                library = Library("1", "Anime", LibraryType.TV),
                                items =
                                    listOf(
                                        MediaItemSummary("1", "Frieren", "28 episodes", MediaItemType.SERIES),
                                        MediaItemSummary("2", "Dungeon Meshi", "24 episodes", MediaItemType.SERIES),
                                    ),
                            ),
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
