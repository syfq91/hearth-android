package com.senjya.android.feature.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicRepeatMode
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.formatMinutesSecondsMs
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.theme.SenjyaTheme

@Composable
internal fun WideNowPlayingHero(
    track: MusicTrack,
    playback: MusicPlaybackState,
    artworkSize: Dp,
    isFavorite: Boolean,
    hasLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onArtistClick: ((artistId: String, artistName: String?) -> Unit)?,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SenjyaArtworkImage(
            imageUrl = track.artworkUrl,
            contentDescription = null,
            itemType = MediaItemType.TRACK,
            modifier =
                Modifier
                    .size(artworkSize)
                    .clip(MaterialTheme.shapes.large),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackTitleBlock(
                    track = track,
                    onArtistClick = onArtistClick,
                    modifier = Modifier.weight(1f),
                )
                LyricsActionButton(hasLyrics = hasLyrics, onToggleLyrics = onToggleLyrics)
                FavoriteActionButton(isFavorite = isFavorite, onToggleFavorite = onToggleFavorite)
            }
            InlineProgressSection(
                playback = playback,
                onSeekTo = onSeekTo,
            )
            TransportControls(
                playback = playback,
                onTogglePlayPause = onTogglePlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                playButtonSize = 56.dp,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier,
            )
        }
    }
}

@Composable
internal fun NowPlayingHeader(
    track: MusicTrack,
    isFavorite: Boolean,
    hasLyrics: Boolean,
    onToggleLyrics: () -> Unit,
    onToggleFavorite: () -> Unit,
    onArtistClick: ((artistId: String, artistName: String?) -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SenjyaArtworkImage(
            imageUrl = track.artworkUrl,
            contentDescription = null,
            itemType = MediaItemType.TRACK,
            modifier =
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(220.dp)
                    .aspectRatio(1f)
                    .clip(MaterialTheme.shapes.large),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TrackTitleBlock(
                track = track,
                onArtistClick = onArtistClick,
                modifier = Modifier.weight(1f),
            )
            LyricsActionButton(hasLyrics = hasLyrics, onToggleLyrics = onToggleLyrics)
            FavoriteActionButton(isFavorite = isFavorite, onToggleFavorite = onToggleFavorite)
        }
    }
}

@Composable
internal fun TrackTitleBlock(
    track: MusicTrack,
    modifier: Modifier = Modifier,
    onArtistClick: ((artistId: String, artistName: String?) -> Unit)? = null,
) {
    Column(modifier = modifier) {
        Text(
            text = track.title,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val discLabel =
            track.discNumber
                ?.takeIf { it > 1 }
                ?.let { stringResource(R.string.music_disc_label, it) }
        val artistId = track.artistId
        val artistName = track.artistName
        if (artistId != null && !artistName.isNullOrBlank() && onArtistClick != null) {
            val rest = listOfNotNull(track.albumTitle, discLabel).joinToString(" • ")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = artistName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { onArtistClick(artistId, artistName) },
                )
                if (rest.isNotBlank()) {
                    Text(
                        text = " • $rest",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            val subtitle = listOfNotNull(artistName, track.albumTitle, discLabel).joinToString(" • ")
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
}

@Composable
internal fun LyricsActionButton(
    hasLyrics: Boolean,
    onToggleLyrics: () -> Unit,
) {
    IconButton(
        onClick = onToggleLyrics,
        enabled = hasLyrics,
    ) {
        Icon(
            imageVector = Icons.Filled.Lyrics,
            contentDescription = stringResource(R.string.music_show_lyrics),
            tint =
                if (hasLyrics) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                },
        )
    }
}

@Composable
internal fun FavoriteActionButton(
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    IconButton(onClick = onToggleFavorite) {
        Icon(
            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription =
                stringResource(
                    if (isFavorite) R.string.music_favorite_remove else R.string.music_favorite_add,
                ),
            tint =
                if (isFavorite) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
    }
}

/**
 * Seek slider that tracks the drag locally and only seeks once the gesture
 * ends, instead of issuing a seek for every drag frame.
 */
@Composable
internal fun SeekSlider(
    playback: MusicPlaybackState,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val duration = playback.durationMs.takeIf { it > 0L } ?: 1L
    val position = playback.positionMs.coerceIn(0L, duration)
    var scrubPosition by remember { mutableStateOf<Float?>(null) }
    Slider(
        value = scrubPosition ?: position.toFloat(),
        onValueChange = { scrubPosition = it },
        onValueChangeFinished = {
            val target = scrubPosition
            scrubPosition = null
            if (target != null) {
                onSeekTo(target.toLong())
            }
        },
        valueRange = 0f..duration.toFloat(),
        modifier = modifier,
    )
}

@Composable
internal fun ProgressSection(
    playback: MusicPlaybackState,
    onSeekTo: (Long) -> Unit,
) {
    val duration = playback.durationMs.takeIf { it > 0L } ?: 1L
    val position = playback.positionMs.coerceIn(0L, duration)
    Column(modifier = Modifier.fillMaxWidth()) {
        SeekSlider(playback = playback, onSeekTo = onSeekTo)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = formatMinutesSecondsMs(position), style = MaterialTheme.typography.labelSmall)
            Text(text = formatMinutesSecondsMs(playback.durationMs), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun InlineProgressSection(
    playback: MusicPlaybackState,
    onSeekTo: (Long) -> Unit,
) {
    val duration = playback.durationMs.takeIf { it > 0L } ?: 1L
    val position = playback.positionMs.coerceIn(0L, duration)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = formatMinutesSecondsMs(position),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SeekSlider(
            playback = playback,
            onSeekTo = onSeekTo,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatMinutesSecondsMs(playback.durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun TransportControls(
    playback: MusicPlaybackState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
    playButtonSize: Dp = 64.dp,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.SpaceEvenly,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = horizontalArrangement,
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
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(playButtonSize)) {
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
internal fun QueueHeader(count: Int) {
    Row(
        modifier = Modifier.padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.music_queue_up_next),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun QueueRow(
    track: MusicTrack,
    isCurrent: Boolean,
    showInlineArtist: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val rowBackground =
        if (isCurrent) {
            Modifier.background(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium,
            )
        } else {
            Modifier
        }
    val titleColor =
        if (isCurrent) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        }

    Row(
        modifier = Modifier.fillMaxWidth().then(rowBackground).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SenjyaArtworkImage(
                imageUrl = track.artworkUrl,
                contentDescription = null,
                itemType = MediaItemType.TRACK,
                modifier = Modifier.size(36.dp).clip(MaterialTheme.shapes.small),
            )
            if (showInlineArtist) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                track.artistName?.let { artist ->
                    Text(
                        text = artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 220.dp),
                    )
                }
                track.durationLabel()?.let { duration ->
                    Text(
                        text = duration,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = titleColor,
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
            }
        }
        if (showInlineArtist) {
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
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            var menuExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_move_up)) },
                        enabled = canMoveUp,
                        onClick = {
                            menuExpanded = false
                            onMoveUp()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_move_down)) },
                        enabled = canMoveDown,
                        onClick = {
                            menuExpanded = false
                            onMoveDown()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.music_remove_from_queue)) },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        },
                    )
                }
            }
        }
    }
}

internal fun MusicTrack.durationLabel(): String? = durationMs.takeIf { it > 0L }?.let { formatMinutesSecondsMs(it) }

@Preview(showBackground = true)
@Composable
internal fun NowPlayingScreenPreview() {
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
    SenjyaTheme {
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
                onCollapseClick = {},
                onCloseClick = {},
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
