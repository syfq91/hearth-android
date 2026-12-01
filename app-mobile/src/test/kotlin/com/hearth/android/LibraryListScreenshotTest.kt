package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.library.LibraryListScreen
import com.hearth.android.feature.library.LibraryListUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class LibraryListScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleLibraries =
        listOf(
            Library("1", "Anime", LibraryType.TV),
            Library("2", "Anime Movies", LibraryType.MOVIE),
            Library("3", "Manga", LibraryType.BOOK),
            Library("4", "Music", LibraryType.MUSIC),
            Library("5", "Novels", LibraryType.BOOK),
            Library("6", "Shows", LibraryType.TV),
        )

    @Test
    fun phoneLibrariesLoaded() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LibraryListScreen(
                        uiState = LibraryListUiState.Loaded(sampleLibraries),
                        onLibraryClick = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletLibrariesLoaded() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LibraryListScreen(
                        uiState = LibraryListUiState.Loaded(sampleLibraries),
                        onLibraryClick = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
