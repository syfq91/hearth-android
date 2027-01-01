package com.senjya.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicRepeatMode
import com.senjya.android.core.model.formatMinutesSecondsMs
import com.senjya.android.core.model.queueItemKeys
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.feature.music.LyricsView
import com.senjya.android.feature.music.NowPlayingUiState
import com.senjya.android.feature.library.R as LibraryR

@Composable
fun TvNowPlayingScreen(
    uiState: NowPlayingUiState,
    onBackClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    modifier: Modifier = Modifier,
    onMoveInQueue: (Int, Int) -> Unit = { _, _ -> },
    onTrackClick: (Int) -> Unit = {},
    onToggleLyrics: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
) {
    BackHandler(onBack = onBackClick)
    val playPauseRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { playPauseRequester.requestFocus() }
    }

    val playback = uiState.playback
    val track = playback.currentTrack
    val durationMs = playback.durationMs.coerceAtLeast(0L)
    val positionMs = playback.positionMs.coerceIn(0L, durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
    val rootFocusRequester = remember { FocusRequester() }

    // The lyrics view has no focusable content; keep the screen root focused
    // so the media-key shortcuts on this Row keep receiving key events.
    LaunchedEffect(uiState.showLyrics) {
        if (uiState.showLyrics) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    Row(
        modifier =
            modifier
                .fillMaxSize()
                .focusRequester(rootFocusRequester)
                .focusable()
                .padding(horizontal = 48.dp, vertical = 32.dp)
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
                            onSeekTo((positionMs - MUSIC_SEEK_STEP_MS).coerceAtLeast(0L))
                            true
                        }
                        Key.ButtonR2 -> {
                            val maxPos = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                            onSeekTo((positionMs + MUSIC_SEEK_STEP_MS).coerceAtMost(maxPos))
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
                            onBackClick()
                            true
                        }
                        else -> false
                    }
                },
        horizontalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(LibraryR.string.library_items_back),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SenjyaArtworkImage(
                    imageUrl = track?.artworkUrl ?: uiState.album?.artworkUrl,
                    contentDescription = track?.title.orEmpty(),
                    itemType = MediaItemType.ALBUM,
                    modifier =
                        Modifier
                            .width(160.dp)
                            .aspectRatio(1f)
                            .clip(MaterialTheme.shapes.large),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = track?.title ?: stringResource(R.string.tv_music_now_playing),
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    track?.artistName?.let { artist ->
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    track?.albumTitle?.let { album ->
                        Text(
                            text = album,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val progress =
                if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
            LinearProgressIndicator(
                progress = { progress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier.fillMaxWidth().height(6.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatMinutesSecondsMs(positionMs),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = formatMinutesSecondsMs(durationMs),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector =
                            if (uiState.isFavorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Filled.FavoriteBorder
                            },
                        contentDescription =
                            stringResource(
                                if (uiState.isFavorite) {
                                    R.string.tv_music_favorite_remove
                                } else {
                                    R.string.tv_music_favorite_add
                                },
                            ),
                        tint =
                            if (uiState.isFavorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.tv_music_shuffle),
                        tint =
                            if (playback.shuffleEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.tv_music_previous),
                    )
                }
                Button(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.focusRequester(playPauseRequester),
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription =
                            stringResource(
                                if (playback.isPlaying) R.string.tv_player_pause else R.string.tv_player_play,
                            ),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.tv_music_next),
                    )
                }
                IconButton(onClick = onCycleRepeat) {
                    val repeatDesc =
                        when (playback.repeatMode) {
                            MusicRepeatMode.OFF -> R.string.tv_music_repeat_off
                            MusicRepeatMode.ALL -> R.string.tv_music_repeat_all
                            MusicRepeatMode.ONE -> R.string.tv_music_repeat_one
                        }
                    Icon(
                        imageVector =
                            if (playback.repeatMode == MusicRepeatMode.ONE) {
                                Icons.Filled.RepeatOne
                            } else {
                                Icons.Filled.Repeat
                            },
                        contentDescription = stringResource(repeatDesc),
                        tint =
                            if (playback.repeatMode != MusicRepeatMode.OFF) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
                val hasLyrics = uiState.lyrics != null
                IconButton(
                    onClick = onToggleLyrics,
                    enabled = hasLyrics,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lyrics,
                        contentDescription =
                            stringResource(
                                if (uiState.showLyrics && hasLyrics) {
                                    R.string.tv_music_hide_lyrics
                                } else {
                                    R.string.tv_music_show_lyrics
                                },
                            ),
                        tint =
                            when {
                                !hasLyrics -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                                uiState.showLyrics -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val lyrics = uiState.lyrics
            if (uiState.showLyrics && lyrics != null) {
                Text(
                    text = stringResource(R.string.tv_music_lyrics),
                    style = MaterialTheme.typography.headlineSmall,
                )
                LyricsView(
                    lyrics = lyrics,
                    positionMs = playback.positionMs,
                    onSeekToLine = null,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = stringResource(R.string.tv_music_queue),
                    style = MaterialTheme.typography.headlineSmall,
                )
                val queueKeys = remember(playback.queue.items) { playback.queue.items.queueItemKeys() }
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(playback.queue.items, key = { index, _ -> queueKeys[index] }) { index, queueTrack ->
                        val isCurrent = index == playback.currentIndex
                        val lastIndex = playback.queue.items.lastIndex
                        val actionsSlotWidth =
                            when {
                                playback.queue.items.size <= 1 -> 0.dp
                                playback.queue.items.size == 2 -> 100.dp
                                else -> 152.dp
                            }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Card(
                                onClick = { onTrackClick(index) },
                                border = senjyaCardBorder(),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "${index + 1}. ${queueTrack.title}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color =
                                                if (isCurrent) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        queueTrack.artistName?.let { artist ->
                                            Text(
                                                text = artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                            if (actionsSlotWidth > 0.dp) {
                                Row(
                                    modifier = Modifier.width(actionsSlotWidth),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (!isCurrent) {
                                        if (index > 0) {
                                            IconButton(onClick = { onMoveInQueue(index, index - 1) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                                    contentDescription = stringResource(R.string.tv_music_queue_move_up),
                                                )
                                            }
                                        }
                                        if (index < lastIndex) {
                                            IconButton(onClick = { onMoveInQueue(index, index + 1) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                                    contentDescription = stringResource(R.string.tv_music_queue_move_down),
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onRemoveFromQueue(index) }) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = stringResource(R.string.tv_music_queue_remove),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val MUSIC_SEEK_STEP_MS = 10_000L
