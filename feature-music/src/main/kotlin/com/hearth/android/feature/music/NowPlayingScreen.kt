package com.hearth.android.feature.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.LyricsParser
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicRepeatMode
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.theme.HearthTheme

@Composable
fun NowPlayingScreen(
    uiState: NowPlayingUiState,
    onBackClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onMoveInQueue: (Int, Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onRetryClick: () -> Unit = {},
    onToggleLyrics: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val playback = uiState.playback
    val current = playback.currentTrack

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.music_back),
                )
            }
            Text(
                text = stringResource(R.string.music_queue_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.weight(1f))
            if (uiState.lyrics != null) {
                IconButton(onClick = onToggleLyrics) {
                    Icon(
                        imageVector = Icons.Filled.Lyrics,
                        contentDescription =
                            stringResource(
                                if (uiState.showLyrics) R.string.music_hide_lyrics else R.string.music_show_lyrics,
                            ),
                        tint =
                            if (uiState.showLyrics) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                }
            }
        }

        when {
            uiState.isLoadingAlbum -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            uiState.errorMessage != null -> {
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
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        val lyrics = uiState.lyrics
                        if (uiState.showLyrics && lyrics != null) {
                            LyricsView(
                                lyrics = lyrics,
                                positionMs = playback.positionMs,
                                onSeekToLine = onSeekTo,
                                modifier = Modifier.fillMaxWidth().height(280.dp),
                            )
                        } else {
                            NowPlayingHeader(track = current)
                        }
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
                    item {
                        Text(
                            text = stringResource(R.string.music_queue_up_next),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    itemsIndexed(playback.queue.items, key = { _, track -> track.id }) { index, track ->
                        QueueRow(
                            track = track,
                            isCurrent = index == playback.currentIndex,
                            canMoveUp = index > 0,
                            canMoveDown = index < playback.queue.items.lastIndex,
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

@Composable
private fun NowPlayingHeader(track: MusicTrack) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HearthArtworkImage(
            imageUrl = track.artworkUrl,
            contentDescription = track.title,
            itemType = MediaItemType.TRACK,
            modifier =
                Modifier
                    .width(220.dp)
                    .aspectRatio(1f)
                    .clip(MaterialTheme.shapes.large),
        )
        Text(
            text = track.title,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = listOfNotNull(track.artistName, track.albumTitle).joinToString(" • ")
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ProgressSection(
    playback: MusicPlaybackState,
    onSeekTo: (Long) -> Unit,
) {
    val duration = playback.durationMs.takeIf { it > 0L } ?: 1L
    val position = playback.positionMs.coerceIn(0L, duration)
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = position.toFloat(),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..duration.toFloat(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = formatDuration(position), style = MaterialTheme.typography.labelSmall)
            Text(text = formatDuration(playback.durationMs), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun TransportControls(
    playback: MusicPlaybackState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onToggleShuffle) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.music_shuffle),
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
                contentDescription = stringResource(R.string.music_previous),
            )
        }
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.primary,
        ) {
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(64.dp)) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription =
                        stringResource(
                            if (playback.isPlaying) R.string.music_pause else R.string.music_play,
                        ),
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
        IconButton(onClick = onNext) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.music_next),
            )
        }
        IconButton(onClick = onCycleRepeat) {
            Icon(
                imageVector =
                    if (playback.repeatMode == MusicRepeatMode.ONE) {
                        Icons.Filled.RepeatOne
                    } else {
                        Icons.Filled.Repeat
                    },
                contentDescription = stringResource(R.string.music_repeat),
                tint =
                    if (playback.repeatMode != MusicRepeatMode.OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
    }
}

@Composable
private fun QueueRow(
    track: MusicTrack,
    isCurrent: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = track.trackNumber?.toString().orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                color =
                    if (isCurrent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = listOfNotNull(track.artistName, track.durationLabel()).joinToString(" • ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.music_move_up),
            )
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.music_move_down),
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.music_remove_from_queue),
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private fun MusicTrack.durationLabel(): String? = durationMs.takeIf { it > 0L }?.let { formatDuration(it) }

private fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

@Preview(showBackground = true)
@Composable
private fun NowPlayingScreenPreview() {
    val track =
        MusicTrack(
            id = "t1",
            title = "Merry-Go-Round of Life",
            artistName = "Joe Hisaishi",
            albumTitle = "Howl's Moving Castle",
            durationMs = 234_000L,
            streamUrl = "http://localhost/audio/1",
            lyrics = "[00:10.00]Ashita no asa mo\n[00:30.00]Kaze ga fuku",
        )
    HearthTheme {
        Surface {
            NowPlayingScreen(
                uiState =
                    NowPlayingUiState(
                        album = MusicAlbum("a1", "Howl's Moving Castle", tracks = listOf(track)),
                        playback =
                            MusicPlaybackState(
                                queue = MusicQueue(listOf(track)),
                                isPlaying = true,
                                positionMs = 30_000L,
                                durationMs = 234_000L,
                            ),
                    ),
                onBackClick = {},
                onTogglePlayPause = {},
                onNext = {},
                onPrevious = {},
                onSeekTo = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onMoveInQueue = { _, _ -> },
                onRemoveFromQueue = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NowPlayingLyricsPreview() {
    val track =
        MusicTrack(
            id = "t1",
            title = "Merry-Go-Round of Life",
            artistName = "Joe Hisaishi",
            albumTitle = "Howl's Moving Castle",
            durationMs = 234_000L,
            streamUrl = "http://localhost/audio/1",
            lyrics = "[00:10.00]Ashita no asa mo\n[00:30.00]Kaze ga fuku\n[00:50.00]Yume no mukou e",
        )
    HearthTheme {
        Surface {
            NowPlayingScreen(
                uiState =
                    NowPlayingUiState(
                        album = MusicAlbum("a1", "Howl's Moving Castle", tracks = listOf(track)),
                        playback =
                            MusicPlaybackState(
                                queue = MusicQueue(listOf(track)),
                                isPlaying = true,
                                positionMs = 30_000L,
                                durationMs = 234_000L,
                            ),
                        lyrics = LyricsParser.parse(track.lyrics),
                        showLyrics = true,
                    ),
                onBackClick = {},
                onTogglePlayPause = {},
                onNext = {},
                onPrevious = {},
                onSeekTo = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onMoveInQueue = { _, _ -> },
                onRemoveFromQueue = {},
            )
        }
    }
}
