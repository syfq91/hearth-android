package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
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
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class AccessibilityScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleShelves =
        HomeShelves(
            continueWatching = listOf(MediaItemSummary("1", "Frieren", "Ep 4", MediaItemType.SERIES, progressFraction = 0.6f)),
            favorites = listOf(MediaItemSummary("2", "Spirited Away", "2001", MediaItemType.MOVIE, isFavorite = true)),
        )

    @Test
    fun homeLargeFontAndRtl() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.5f),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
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
        composeRule.onRoot().captureRoboImage()
    }
}
