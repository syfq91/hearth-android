package com.hearth.android.feature.music

import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.LyricsParser
import com.hearth.android.core.model.MusicPlaybackState
import com.hearth.android.core.model.MusicQueue
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.ParsedLyrics
import com.hearth.android.core.ui.theme.HearthTheme

/**
 * Fullscreen lyrics shown instead of the expanded player. The player itself
 * collapses to a [MiniPlayer] pinned at the bottom so playback stays
 * controllable while the lyrics fill the rest of the screen.
 */
@Composable
fun LyricsScreen(
    lyrics: ParsedLyrics?,
    playback: MusicPlaybackState,
    onClose: () -> Unit,
    onClosePlayerClick: () -> Unit,
    onSeekToLine: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onExpandPlayer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    Surface(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.music_hide_lyrics),
                    )
                }
                Text(
                    text = stringResource(R.string.music_lyrics),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onClosePlayerClick) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.music_close_player),
                    )
                }
            }
            if (lyrics != null) {
                LyricsView(
                    lyrics = lyrics,
                    positionMs = playback.positionMs,
                    onSeekToLine = onSeekToLine,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
            if (playback.currentTrack != null) {
                MiniPlayer(
                    playback = playback,
                    onExpand = onExpandPlayer,
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onNext,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LyricsScreenPreview() {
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
    val lyrics = LyricsParser.parse(track.lyrics) ?: return
    HearthTheme {
        LyricsScreen(
            lyrics = lyrics,
            playback =
                MusicPlaybackState(
                    queue = MusicQueue(listOf(track)),
                    isPlaying = true,
                    positionMs = 30_000L,
                    durationMs = 234_000L,
                ),
            onClose = {},
            onClosePlayerClick = {},
            onSeekToLine = {},
            onTogglePlayPause = {},
            onNext = {},
            onExpandPlayer = {},
        )
    }
}
