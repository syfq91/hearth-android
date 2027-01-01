package com.senjya.android.feature.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicPlaybackState
import com.senjya.android.core.model.MusicQueue
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.theme.SenjyaTheme

/**
 * Persistent compact player shown above the navigation bar while music is loaded.
 */
@Composable
fun MiniPlayer(
    playback: MusicPlaybackState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    hasLyrics: Boolean = false,
    onShowLyrics: () -> Unit = {},
    contentWindowInsets: WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
) {
    val track = playback.currentTrack ?: return
    Surface(
        onClick = onExpand,
        tonalElevation = 0.dp,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column {
            val progress =
                if (playback.durationMs > 0L) {
                    (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
                } else {
                    0f
                }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                // Horizontal safe-drawing insets keep the artwork and the
                // end-side transport buttons clear of a punch-hole cutout
                // on a side edge; vertical insets are the caller's concern
                // (above the navigation bar, or below the top inset).
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(contentWindowInsets)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SenjyaArtworkImage(
                    imageUrl = track.artworkUrl,
                    contentDescription = track.title,
                    itemType = MediaItemType.TRACK,
                    modifier = Modifier.size(44.dp).clip(MaterialTheme.shapes.small),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    track.artistName?.let { artist ->
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (hasLyrics) {
                    IconButton(onClick = onShowLyrics) {
                        Icon(
                            imageVector = Icons.Filled.Lyrics,
                            contentDescription = stringResource(R.string.music_show_lyrics),
                        )
                    }
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription =
                            stringResource(
                                if (playback.isPlaying) R.string.music_pause else R.string.music_play,
                            ),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.music_next),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MiniPlayerPreview() {
    val track =
        MusicTrack(
            id = "t1",
            title = "Merry-Go-Round of Life",
            artistName = "Joe Hisaishi",
            durationMs = 234_000L,
            streamUrl = "http://localhost/audio/1",
        )
    SenjyaTheme {
        Surface {
            MiniPlayer(
                playback =
                    MusicPlaybackState(
                        queue = MusicQueue(listOf(track)),
                        isPlaying = true,
                        positionMs = 60_000L,
                        durationMs = 234_000L,
                    ),
                onExpand = {},
                onTogglePlayPause = {},
                onNext = {},
            )
        }
    }
}
