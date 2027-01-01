package com.senjya.android.feature.music

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.senjya.android.core.model.queueItemKeys
import com.senjya.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.senjya.android.core.ui.theme.SenjyaSpacing

@Composable
fun NowPlayingScreen(
    uiState: NowPlayingUiState,
    onCollapseClick: () -> Unit,
    onCloseClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onTrackClick: (Int) -> Unit = {},
    onRetryClick: () -> Unit = {},
    onToggleLyrics: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onArtistClick: ((artistId: String, artistName: String?) -> Unit)? = null,
) {
    val playback = uiState.playback
    val current = playback.currentTrack
    val rootFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { rootFocusRequester.requestFocus() }
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .focusRequester(rootFocusRequester)
                .focusable()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.MediaPlayPause, Key.Spacebar, Key.ButtonX, Key.ButtonStart -> {
                            onTogglePlayPause()
                            true
                        }
                        Key.MediaNext, Key.ButtonR1 -> {
                            onNext()
                            true
                        }
                        Key.MediaPrevious, Key.ButtonL1 -> {
                            onPrevious()
                            true
                        }
                        Key.ButtonL2 -> {
                            onSeekTo((playback.positionMs - 10_000L).coerceAtLeast(0L))
                            true
                        }
                        Key.ButtonR2 -> {
                            val maxPos = playback.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                            onSeekTo((playback.positionMs + 10_000L).coerceAtMost(maxPos))
                            true
                        }
                        Key.ButtonY -> {
                            if (uiState.lyrics != null) {
                                onToggleLyrics()
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonSelect -> {
                            onCycleRepeat()
                            true
                        }
                        Key.ButtonB -> {
                            onCollapseClick()
                            true
                        }
                        else -> false
                    }
                },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCollapseClick) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.music_minimize_player),
                )
            }
            Text(
                text = stringResource(R.string.music_queue_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onCloseClick) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.music_close_player),
                )
            }
        }

        val inlineErrorMessage = uiState.errorMessage ?: uiState.actionErrorMessage
        if (inlineErrorMessage != null && current != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = inlineErrorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                if (uiState.errorMessage != null) {
                    TextButton(onClick = onRetryClick) {
                        Text(stringResource(R.string.music_retry))
                    }
                }
            }
        }

        when {
            uiState.isLoadingAlbum && current == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            uiState.errorMessage != null && current == null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = uiState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        androidx.compose.material3.Button(onClick = onRetryClick) {
                            Text(stringResource(R.string.music_retry))
                        }
                    }
                }
            }

            current == null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.music_queue_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                BoxWithConstraints(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val useWideHero = maxWidth >= 600.dp
                    val showInlineQueueArtist = maxWidth >= 840.dp
                    val wideArtworkSize = min(maxWidth * 0.24f, maxHeight * 0.45f).coerceIn(136.dp, 260.dp)
                    val queueKeys = remember(playback.queue.items) { playback.queue.items.queueItemKeys() }

                    ProvideCenterRowBringIntoView {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxHeight().widthIn(max = 1200.dp).fillMaxWidth(),
                        ) {
                            if (useWideHero) {
                                item {
                                    WideNowPlayingHero(
                                        track = current,
                                        playback = playback,
                                        artworkSize = wideArtworkSize,
                                        isFavorite = uiState.isFavorite,
                                        hasLyrics = uiState.lyrics != null,
                                        onToggleLyrics = onToggleLyrics,
                                        onToggleFavorite = onToggleFavorite,
                                        onArtistClick = onArtistClick,
                                        onSeekTo = onSeekTo,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onNext = onNext,
                                        onPrevious = onPrevious,
                                        onToggleShuffle = onToggleShuffle,
                                        onCycleRepeat = onCycleRepeat,
                                    )
                                }
                                item { HorizontalDivider() }
                            } else {
                                item {
                                    NowPlayingHeader(
                                        track = current,
                                        isFavorite = uiState.isFavorite,
                                        hasLyrics = uiState.lyrics != null,
                                        onToggleLyrics = onToggleLyrics,
                                        onToggleFavorite = onToggleFavorite,
                                        onArtistClick = onArtistClick,
                                    )
                                }
                                item {
                                    ProgressSection(
                                        playback = playback,
                                        onSeekTo = onSeekTo,
                                    )
                                }
                                item {
                                    TransportControls(
                                        playback = playback,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onNext = onNext,
                                        onPrevious = onPrevious,
                                        onToggleShuffle = onToggleShuffle,
                                        onCycleRepeat = onCycleRepeat,
                                    )
                                }
                            }
                            item {
                                QueueHeader(count = playback.queue.items.size)
                            }
                            itemsIndexed(
                                playback.queue.items,
                                key = { index, _ -> queueKeys[index] },
                            ) { index, track ->
                                QueueRow(
                                    track = track,
                                    isCurrent = index == playback.currentIndex,
                                    showInlineArtist = showInlineQueueArtist,
                                    canMoveUp = index > 0,
                                    canMoveDown = index < playback.queue.items.lastIndex,
                                    onClick = { onTrackClick(index) },
                                    onMoveUp = { onMoveInQueue(index, index - 1) },
                                    onMoveDown = { onMoveInQueue(index, index + 1) },
                                    onRemove = { onRemoveFromQueue(index) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
