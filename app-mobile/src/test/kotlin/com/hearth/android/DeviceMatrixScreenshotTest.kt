package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.library.HomeScreen
import com.hearth.android.feature.library.HomeUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeviceMatrixScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleShelves =
        HomeShelves(
            continueWatching = listOf(MediaItemSummary("1", "Frieren", "Ep 4", MediaItemType.SERIES, progressFraction = 0.6f)),
            continueReading = listOf(MediaItemSummary("2", "Spice and Wolf", "35%", MediaItemType.BOOK, progressFraction = 0.35f)),
            favorites = listOf(MediaItemSummary("3", "Spirited Away", "2001", MediaItemType.MOVIE, isFavorite = true)),
        )

    @Test
    @Config(sdk = [24], qualifiers = "w360dp-h640dp-mdpi")
    fun smallPhoneMinSdk24() {
        renderHome()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w673dp-h841dp-xxhdpi")
    fun foldableUnfoldedSdk35() {
        renderHome()
        composeRule.onRoot().captureRoboImage()
    }

    private fun renderHome() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(
                        uiState = HomeUiState.Loaded(sampleShelves),
                        onItemClick = {},
                        onRetryClick = {},
                    )
                }
            }
        }
    }
}
