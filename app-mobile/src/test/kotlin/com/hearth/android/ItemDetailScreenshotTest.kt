package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.SeasonInfo
import com.hearth.android.core.model.TrackInfo
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.library.ItemDetailScreen
import com.hearth.android.feature.library.ItemDetailUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ItemDetailScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun phoneMovieDetail() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ItemDetailScreen(
                        uiState =
                            ItemDetailUiState(
                                detail =
                                    MediaDetail.Movie(
                                        id = "m1",
                                        title = "Spirited Away",
                                        year = 2001,
                                        contentRating = "PG",
                                        runtimeSeconds = 7500,
                                        genres = listOf("Animation", "Fantasy"),
                                        overview = "Chihiro enters a mysterious spirit world.",
                                        cast = listOf("Rumi Hiiragi", "Miyu Irino"),
                                    ),
                            ),
                        onBackClick = {},
                        onSeasonSelected = {},
                        onRetryClick = {},
                        onToggleFavorite = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w915dp-h412dp-xxhdpi")
    fun phoneMovieDetailLandscape() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ItemDetailScreen(
                        uiState =
                            ItemDetailUiState(
                                detail =
                                    MediaDetail.Movie(
                                        id = "e12",
                                        title = "The Witch, the Knight, and the Love Potion",
                                        seriesId = "s1",
                                        seriesTitle = "Sample Series",
                                        seasonNumber = 1,
                                        episodeNumber = 12,
                                        year = 2026,
                                        runtimeSeconds = 1380,
                                        overview = "Since the marriage proposal, Rose still hasn't been able to answer Harij.",
                                        cast = listOf("Mikako Komatsu", "Yohei Azakami"),
                                    ),
                            ),
                        onBackClick = {},
                        onSeasonSelected = {},
                        onRetryClick = {},
                        onToggleFavorite = {},
                        onToggleWatched = {},
                        onPlayClick = { _, _ -> },
                        onDownloadClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp-xhdpi")
    fun tabletSeriesDetail() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ItemDetailScreen(
                        uiState =
                            ItemDetailUiState(
                                detail =
                                    MediaDetail.Series(
                                        id = "s1",
                                        title = "Frieren: Beyond Journey's End",
                                        year = 2023,
                                        genres = listOf("Adventure", "Fantasy"),
                                        seasons = listOf(SeasonInfo("sn1", 1, "Season 1", 28)),
                                    ),
                                selectedSeasonId = "sn1",
                                episodes = listOf(EpisodeInfo("e1", 1, "The Journey's End")),
                            ),
                        onBackClick = {},
                        onSeasonSelected = {},
                        onRetryClick = {},
                        onToggleFavorite = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneAlbumDetail() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ItemDetailScreen(
                        uiState =
                            ItemDetailUiState(
                                detail =
                                    MediaDetail.Album(
                                        id = "a1",
                                        title = "Discovery",
                                        artistName = "Daft Punk",
                                        year = 2001,
                                        tracks = listOf(TrackInfo("t1", 1, "One More Time", 320)),
                                    ),
                            ),
                        onBackClick = {},
                        onSeasonSelected = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneBookDetail() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ItemDetailScreen(
                        uiState =
                            ItemDetailUiState(
                                detail =
                                    MediaDetail.Book(
                                        id = "b1",
                                        title = "Spice and Wolf, Vol. 1",
                                        authorName = "Isuna Hasekura",
                                        year = 2006,
                                        formats = listOf("epub"),
                                        pageCount = 240,
                                    ),
                            ),
                        onBackClick = {},
                        onSeasonSelected = {},
                        onRetryClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
