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
import com.hearth.android.feature.library.LibraryListUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvLibraryListScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvLibrariesLoaded() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvLibraryListScreen(
                        uiState =
                            LibraryListUiState.Loaded(
                                listOf(
                                    Library("1", "Anime", LibraryType.TV),
                                    Library("2", "Anime Movies", LibraryType.MOVIE),
                                    Library("3", "Music", LibraryType.MUSIC),
                                    Library("4", "Shows", LibraryType.TV),
                                ),
                            ),
                        onLibraryClick = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
