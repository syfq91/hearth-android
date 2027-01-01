package com.senjya.android.tv

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.AutoPlayNextMode
import com.senjya.android.core.model.PlaybackQuality
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.formatEpisodeCode
import com.senjya.android.feature.video.VideoPlayerUiState
import kotlinx.coroutines.delay
import com.senjya.android.feature.library.R as LibraryR

internal val PlayerBackdropColor = Color.Black
internal val PlayerOverlayScrimColor = Color.Black.copy(alpha = 0.65f)
internal val PlayerOnOverlayColor = Color.White
internal val PlayerOnOverlaySecondaryColor = Color.White.copy(alpha = 0.9f)

internal enum class TvPlayerMenu {
    AUDIO,
    SUBTITLES,
    QUALITY,
    INFO,
}

@OptIn(UnstableApi::class)
@Composable
fun TvVideoPlayerScreen(
    uiState: VideoPlayerUiState,
    playerProvider: () -> Player?,
    onBackClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectAudioTrack: (AudioTrackOption) -> Unit = {},
    onSelectSubtitleTrack: (SubtitleTrackOption?) -> Unit = {},
    onSelectQuality: (PlaybackQuality) -> Unit = {},
    onAttachSubtitleView: (SubtitleView) -> Unit = {},
    onPlayNextEpisode: () -> Unit = {},
    onPlayPreviousEpisode: () -> Unit = {},
    onDismissNextEpisode: () -> Unit = {},
    onSkipPreviousChapter: () -> Unit = {},
    onSkipNextChapter: () -> Unit = {},
    onSkipCredits: () -> Unit = {},
    onDismissCredits: () -> Unit = {},
    onSkipSegment: () -> Unit = {},
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var activeMenu by remember { mutableStateOf<TvPlayerMenu?>(null) }
    val rootFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val errorActionFocusRequester = remember { FocusRequester() }
    val playback = uiState.playback
    val error = uiState.resolveError ?: playback.errorMessage

    BackHandler {
        if (activeMenu != null) {
            activeMenu = null
        } else {
            onBackClick()
        }
    }

    LaunchedEffect(controlsVisible, playback.isPlaying, activeMenu, error) {
        if (controlsVisible && playback.isPlaying && activeMenu == null && error == null) {
            delay(CONTROLS_HIDE_DELAY_MS)
            controlsVisible = false
        }
    }

    // Restore focus whenever the focused control leaves composition: the error
    // card appearing, a menu closing, controls hiding, or skip/next-episode
    // buttons coming and going.
    LaunchedEffect(controlsVisible, activeMenu, error) {
        when {
            error != null -> runCatching { errorActionFocusRequester.requestFocus() }
            activeMenu != null -> Unit
            controlsVisible -> runCatching { playPauseFocusRequester.requestFocus() }
            else -> runCatching { rootFocusRequester.requestFocus() }
        }
    }

    val activeCredits = uiState.activeCreditsChapter()
    val activeSegment = uiState.activeSegment()
    val activeSkipKey = activeCredits?.let { "credits:${it.startMs}" } ?: activeSegment?.let { "${it.type}:${it.startMs}" }
    var skipAutoHidden by remember(activeSkipKey) { mutableStateOf(false) }

    LaunchedEffect(activeSkipKey, controlsVisible, skipAutoHidden) {
        if (activeSkipKey == null) return@LaunchedEffect
        if (controlsVisible) {
            skipAutoHidden = false
        } else if (!skipAutoHidden) {
            delay(CONTROLS_HIDE_DELAY_MS)
            skipAutoHidden = true
        }
    }

    val durationMs = playback.durationMs.coerceAtLeast(0L)
    val positionMs = playback.positionMs.coerceIn(0L, durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
    val shouldKeepScreenOn = uiState.isResolvingStream || playback.isPlaying || playback.isBuffering

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(PlayerBackdropColor)
                .focusRequester(rootFocusRequester)
                .focusProperties { canFocus = activeMenu == null && error == null }
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.MediaPlayPause, Key.Spacebar, Key.ButtonX, Key.ButtonStart -> {
                            onTogglePlayPause()
                            controlsVisible = true
                            true
                        }
                        Key.MediaPlay -> {
                            if (!playback.isPlaying) onTogglePlayPause()
                            controlsVisible = true
                            true
                        }
                        Key.MediaPause -> {
                            if (playback.isPlaying) onTogglePlayPause()
                            controlsVisible = true
                            true
                        }
                        Key.MediaFastForward, Key.MediaSkipForward, Key.ButtonR1 -> {
                            onSeekTo((positionMs + SEEK_STEP_MS).coerceAtMost(durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE))
                            controlsVisible = true
                            true
                        }
                        Key.MediaRewind, Key.MediaSkipBackward, Key.ButtonL1 -> {
                            onSeekTo((positionMs - SEEK_STEP_MS).coerceAtLeast(0L))
                            controlsVisible = true
                            true
                        }
                        Key.MediaNext -> {
                            onSkipNextChapter()
                            controlsVisible = true
                            true
                        }
                        Key.MediaPrevious -> {
                            onSkipPreviousChapter()
                            controlsVisible = true
                            true
                        }
                        Key.ButtonR2 -> {
                            if (uiState.chapters.isNotEmpty()) onSkipNextChapter() else onPlayNextEpisode()
                            controlsVisible = true
                            true
                        }
                        Key.ButtonL2 -> {
                            if (uiState.chapters.isNotEmpty()) onSkipPreviousChapter() else onPlayPreviousEpisode()
                            controlsVisible = true
                            true
                        }
                        Key.ButtonY -> {
                            if (uiState.activeSegment() != null) {
                                onSkipSegment()
                            } else if (uiState.activeCreditsChapter() != null) {
                                onSkipCredits()
                            } else {
                                controlsVisible = true
                                activeMenu =
                                    when (activeMenu) {
                                        null -> TvPlayerMenu.SUBTITLES
                                        TvPlayerMenu.SUBTITLES -> TvPlayerMenu.AUDIO
                                        TvPlayerMenu.AUDIO -> TvPlayerMenu.QUALITY
                                        TvPlayerMenu.QUALITY, TvPlayerMenu.INFO -> null
                                    }
                            }
                            true
                        }
                        Key.ButtonB -> {
                            when {
                                activeMenu != null -> activeMenu = null
                                controlsVisible -> {
                                    controlsVisible = false
                                    runCatching { rootFocusRequester.requestFocus() }
                                }
                                else -> onBackClick()
                            }
                            true
                        }
                        Key.ButtonSelect -> {
                            controlsVisible = !controlsVisible
                            if (!controlsVisible) {
                                runCatching { rootFocusRequester.requestFocus() }
                            }
                            true
                        }
                        Key.DirectionRight -> {
                            if (!controlsVisible && activeMenu == null) {
                                onSeekTo((positionMs + SEEK_STEP_MS).coerceAtMost(durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE))
                                controlsVisible = true
                                true
                            } else {
                                false
                            }
                        }
                        Key.DirectionLeft -> {
                            if (!controlsVisible && activeMenu == null) {
                                onSeekTo((positionMs - SEEK_STEP_MS).coerceAtLeast(0L))
                                controlsVisible = true
                                true
                            } else {
                                false
                            }
                        }
                        Key.DirectionCenter, Key.Enter, Key.DirectionUp, Key.DirectionDown, Key.Menu, Key.ButtonA -> {
                            if (!controlsVisible) {
                                controlsVisible = true
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = playerProvider()
                    subtitleView?.let(onAttachSubtitleView)
                }
            },
            update = { view ->
                val active = playerProvider()
                if (view.player !== active) {
                    view.player = active
                }
                view.keepScreenOn = shouldKeepScreenOn
            },
            onRelease = { view ->
                view.keepScreenOn = false
                view.player = null
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (uiState.isResolvingStream || playback.isBuffering) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        val errorMessage = error
        if (errorMessage != null) {
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(48.dp),
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedButton(onClick = onBackClick) {
                            Text(stringResource(LibraryR.string.library_items_back))
                        }
                        Button(
                            onClick = onRetryClick,
                            modifier = Modifier.focusRequester(errorActionFocusRequester),
                        ) {
                            Text(stringResource(LibraryR.string.libraries_retry))
                        }
                    }
                }
            }
        }

        TvPlayerControlsOverlay(
            visible = controlsVisible && error == null && activeMenu == null,
            uiState = uiState,
            playPauseFocusRequester = playPauseFocusRequester,
            onBackClick = onBackClick,
            onTogglePlayPause = onTogglePlayPause,
            onRewind = { onSeekTo((positionMs - SEEK_STEP_MS).coerceAtLeast(0L)) },
            onForward = {
                onSeekTo((positionMs + SEEK_STEP_MS).coerceAtMost(durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE))
            },
            onSkipPreviousChapter = onSkipPreviousChapter,
            onSkipNextChapter = onSkipNextChapter,
            onPlayPreviousEpisode = onPlayPreviousEpisode,
            onPlayNextEpisode = onPlayNextEpisode,
            onOpenAudioMenu = { activeMenu = TvPlayerMenu.AUDIO },
            onOpenSubtitleMenu = { activeMenu = TvPlayerMenu.SUBTITLES },
            onOpenQualityMenu = { activeMenu = TvPlayerMenu.QUALITY },
            onOpenInfoMenu = { activeMenu = TvPlayerMenu.INFO },
        )

        val showSkip = controlsVisible || !skipAutoHidden
        val controlsBottomOffset = if (controlsVisible && error == null) 180.dp else 48.dp
        if (activeSegment != null &&
            activeCredits == null &&
            !playback.hasEnded &&
            error == null &&
            showSkip &&
            activeMenu == null
        ) {
            Button(
                onClick = onSkipSegment,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(start = 48.dp, end = 48.dp, bottom = controlsBottomOffset),
            ) {
                Text(stringResource(tvSegmentSkipLabelRes(activeSegment.type)))
            }
        }

        val nextEp = uiState.nextEpisode
        val showNextEp =
            nextEp != null &&
                !uiState.nextEpisodeDismissed &&
                uiState.autoPlayNextMode != AutoPlayNextMode.NO &&
                (playback.hasEnded || activeCredits != null) &&
                error == null

        if (activeCredits != null && !playback.hasEnded && error == null && showSkip && activeMenu == null) {
            val skipCreditsBottom =
                if (showNextEp) {
                    controlsBottomOffset + 180.dp
                } else {
                    controlsBottomOffset
                }
            Button(
                onClick = onSkipCredits,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(start = 48.dp, end = 48.dp, bottom = skipCreditsBottom),
            ) {
                Text(stringResource(R.string.tv_player_skip_credits))
            }
        }

        if (showNextEp && nextEp != null && activeMenu == null) {
            Surface(
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            start = 48.dp,
                            end = 48.dp,
                            top = 48.dp,
                            bottom = controlsBottomOffset,
                        ),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tv_player_next_episode),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    val nextCode = formatEpisodeCode(nextEp.seasonNumber, nextEp.episodeNumber)
                    Text(
                        text = if (nextCode != null) "$nextCode • ${nextEp.title}" else nextEp.title,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = onPlayNextEpisode) {
                            Text(stringResource(R.string.tv_player_play_next))
                        }
                        OutlinedButton(onClick = onDismissNextEpisode) {
                            Text(stringResource(R.string.tv_player_dismiss))
                        }
                    }
                }
            }
        }

        activeMenu?.let { menu ->
            TvPlayerMenuOverlay(
                menu = menu,
                uiState = uiState,
                playerProvider = playerProvider,
                onDismiss = { activeMenu = null },
                onSelectAudioTrack = {
                    onSelectAudioTrack(it)
                    activeMenu = null
                },
                onSelectSubtitleTrack = {
                    onSelectSubtitleTrack(it)
                    activeMenu = null
                },
                onSelectQuality = {
                    onSelectQuality(it)
                    activeMenu = null
                },
            )
        }
    }
}
