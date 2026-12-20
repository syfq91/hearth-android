package com.hearth.android.tv

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.darkColorScheme
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaStreamSummary
import com.hearth.android.core.model.SeasonInfo
import com.hearth.android.feature.library.ItemDetailUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TvItemDetailScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvSeriesDetail() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvItemDetailScreen(
                        uiState =
                            ItemDetailUiState(
                                detail =
                                    MediaDetail.Series(
                                        id = "s1",
                                        title = "Frieren: Beyond Journey's End",
                                        year = 2023,
                                        overview = "An elven mage reflects on mortality and companionship.",
                                        seasons = listOf(SeasonInfo("sn1", 1, "Season 1", 28)),
                                    ),
                                selectedSeasonId = "sn1",
                                episodes =
                                    listOf(
                                        EpisodeInfo(
                                            "e1",
                                            1,
                                            "The Journey's End",
                                            runtimeSeconds = 1560,
                                            watched = true,
                                        ),
                                        EpisodeInfo(
                                            "e2",
                                            2,
                                            "It Didn't Have to Be Magic...",
                                            runtimeSeconds = 1560,
                                            positionMs = 600_000L,
                                        ),
                                    ),
                            ),
                        onBackClick = {},
                        onSeasonSelected = {},
                        onRetryClick = {},
                        onToggleFavorite = {},
                        onToggleWatched = {},
                        onPlayClick = { _, _ -> },
                        onPlayFromStartClick = { _, _ -> },
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun tvMovieDetailWithStreams() {
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TvItemDetailScreen(
                        uiState =
                            ItemDetailUiState(
                                detail =
                                    MediaDetail.Movie(
                                        id = "m1",
                                        title = "Spirited Away",
                                        year = 2001,
                                        contentRating = "PG",
                                        rating = 8.6,
                                        runtimeSeconds = 7500,
                                        genres = listOf("Animation", "Fantasy"),
                                        overview =
                                            "During her family's move to the suburbs, Chihiro wanders " +
                                                "into a world ruled by gods, witches, and spirits.",
                                        cast = listOf("Rumi Hiiragi", "Miyu Irino", "Mari Natsuki"),
                                        positionMs = 120_000L,
                                        mediaStreams =
                                            MediaStreamSummary(
                                                video = listOf("HEVC • 1920x1080 • 8.5 Mbps"),
                                                audio = listOf("Japanese • AAC • 2ch"),
                                                subtitles = listOf("English • ASS • External"),
                                            ),
                                    ),
                            ),
                        onBackClick = {},
                        onSeasonSelected = {},
                        onRetryClick = {},
                        onToggleFavorite = {},
                        onToggleWatched = {},
                        onPlayClick = { _, _ -> },
                        onPlayFromStartClick = { _, _ -> },
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
