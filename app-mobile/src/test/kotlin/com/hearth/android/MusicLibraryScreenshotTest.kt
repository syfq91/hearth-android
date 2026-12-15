package com.hearth.android

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicArtist
import com.hearth.android.core.model.MusicGenre
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.ui.theme.HearthTheme
import com.hearth.android.feature.music.MusicBrowseTab
import com.hearth.android.feature.music.MusicLibraryScreen
import com.hearth.android.feature.music.MusicLibraryUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class MusicLibraryScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val track =
        MusicTrack(
            id = "t1",
            title = "Merry-Go-Round of Life",
            artistName = "Joe Hisaishi",
            albumTitle = "Howl's Moving Castle",
            durationMs = 234_000L,
            streamUrl = "http://localhost/audio/1",
        )

    private val sampleState =
        MusicLibraryUiState(
            albums =
                listOf(
                    MusicAlbum("a1", "Howl's Moving Castle", "Joe Hisaishi", tracks = listOf(track)),
                    MusicAlbum("a2", "The Promise of the World", "Joe Hisaishi"),
                ),
            artists = listOf(MusicArtist("ar1", "Joe Hisaishi", albumCount = 2, trackCount = 24)),
            tracks = listOf(track),
            genres = listOf(MusicGenre("Soundtrack", albumCount = 2, trackCount = 24)),
        )

    @Test
    fun phoneMusicLibraryAlbums() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MusicLibraryScreen(
                        uiState = sampleState,
                        title = "Music",
                        onBackClick = {},
                        onTabSelected = {},
                        onAlbumClick = {},
                        onArtistClick = {},
                        onTrackClick = {},
                        onGenreClick = {},
                        onClearFilterClick = {},
                        onLoadMore = {},
                        onRetryClick = {},
                        onPlayAllClick = {},
                        onShuffleAllClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun phoneMusicLibraryArtists() {
        composeRule.setContent {
            HearthTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MusicLibraryScreen(
                        uiState = sampleState.copy(selectedTab = MusicBrowseTab.ARTISTS),
                        title = "Music",
                        onBackClick = {},
                        onTabSelected = {},
                        onAlbumClick = {},
                        onArtistClick = {},
                        onTrackClick = {},
                        onGenreClick = {},
                        onClearFilterClick = {},
                        onLoadMore = {},
                        onRetryClick = {},
                        onPlayAllClick = {},
                        onShuffleAllClick = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage()
    }
}
