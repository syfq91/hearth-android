package com.senjya.android.tv

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.PlaybackMode
import com.senjya.android.core.model.PlaybackSession
import com.senjya.android.core.model.PlaybackState
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.feature.music.NowPlayingUiState
import com.senjya.android.feature.settings.SettingsActions
import com.senjya.android.feature.settings.SettingsUiState
import com.senjya.android.feature.video.VideoPlayerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
@OptIn(ExperimentalTestApi::class)
class TvGamepadTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `tv shell switches tabs with L1 R1 and opens now playing with Y`() {
        var nowPlayingOpened = false
        val track = MusicTrack(id = "t1", title = "Song", streamUrl = "http://example/t1.mp3")
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvAppShell(
                    state =
                        TvShellState(
                            settingsUiState = SettingsUiState(),
                            nowPlaying = MusicPlaybackState(queue = MusicQueue(listOf(track)), currentIndex = 0),
                        ),
                    actions =
                        TvShellActions(
                            settings =
                                SettingsActions(
                                    onSignOutClicked = {},
                                    onChangeServerClicked = {},
                                ),
                            onOpenNowPlaying = { nowPlayingOpened = true },
                        ),
                )
            }
        }

        composeRule.onAllNodesWithText("Song", substring = true).onFirst().requestFocus()
        composeRule.onRoot().performKeyInput {
            pressKey(Key.ButtonR1)
            pressKey(Key.ButtonR1)
            pressKey(Key.ButtonL1)
            pressKey(Key.ButtonY)
        }
        assertTrue(nowPlayingOpened)
    }

    @Test
    fun `tv video player handles gamepad play seek skip and menu keys`() {
        var toggled = 0
        var lastSeek = -1L
        var nextEpisode = 0
        var backed = 0
        val session =
            PlaybackSession(
                itemId = "m1",
                fileId = "f1",
                streamUrl = "http://example/m1.mp4",
                mode = PlaybackMode.DIRECT_PLAY,
                subtitleTracks =
                    listOf(
                        SubtitleTrackOption(
                            id = "s1",
                            label = "English",
                            format = "srt",
                            isExternal = false,
                        ),
                    ),
            )
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvVideoPlayerScreen(
                    uiState =
                        VideoPlayerUiState(
                            playback = PlaybackState(positionMs = 20_000L, durationMs = 120_000L),
                            session = session,
                        ),
                    playerProvider = { null },
                    onBackClick = { backed++ },
                    onTogglePlayPause = { toggled++ },
                    onSeekTo = { lastSeek = it },
                    onRetryClick = {},
                    onPlayNextEpisode = { nextEpisode++ },
                )
            }
        }

        composeRule.onRoot().performKeyInput {
            pressKey(Key.ButtonX)
            pressKey(Key.ButtonR1)
            pressKey(Key.ButtonR2)
            pressKey(Key.ButtonY)
        }
        assertEquals(1, toggled)
        assertEquals(30_000L, lastSeek)
        assertEquals(1, nextEpisode)
        composeRule.onNodeWithText("English").assertIsDisplayed()

        // First B closes menu, second B hides controls, third B exits player
        composeRule.onRoot().performKeyInput {
            pressKey(Key.ButtonB)
            pressKey(Key.ButtonB)
            pressKey(Key.ButtonB)
        }
        assertEquals(1, backed)
    }

    @Test
    fun `tv now playing handles gamepad transport seek repeat and back`() {
        var toggled = 0
        var next = 0
        var prev = 0
        var lastSeek = -1L
        var repeat = 0
        var backed = 0
        val track = MusicTrack(id = "t1", title = "Song", durationMs = 180_000L, streamUrl = "http://example/t1.mp3")
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                TvNowPlayingScreen(
                    uiState =
                        NowPlayingUiState(
                            playback =
                                MusicPlaybackState(
                                    queue = MusicQueue(listOf(track)),
                                    currentIndex = 0,
                                    positionMs = 30_000L,
                                    durationMs = 180_000L,
                                ),
                        ),
                    onBackClick = { backed++ },
                    onTogglePlayPause = { toggled++ },
                    onNext = { next++ },
                    onPrevious = { prev++ },
                    onToggleShuffle = {},
                    onCycleRepeat = { repeat++ },
                    onRemoveFromQueue = {},
                    onSeekTo = { lastSeek = it },
                )
            }
        }

        composeRule.onRoot().performKeyInput {
            pressKey(Key.ButtonX)
            pressKey(Key.ButtonR1)
            pressKey(Key.ButtonL1)
            pressKey(Key.ButtonR2)
            pressKey(Key.ButtonSelect)
            pressKey(Key.ButtonB)
        }
        assertEquals(1, toggled)
        assertEquals(1, next)
        assertEquals(1, prev)
        assertEquals(40_000L, lastSeek)
        assertEquals(1, repeat)
        assertEquals(1, backed)
    }
}
