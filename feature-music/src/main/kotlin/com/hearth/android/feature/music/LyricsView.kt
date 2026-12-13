package com.hearth.android.feature.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.ParsedLyrics

/**
 * Renders parsed embedded lyrics.
 *
 * Synced lyrics auto-scroll so the active line stays near the top and the
 * active line is highlighted. When [onSeekToLine] is non-null, tapping a
 * synced line seeks to it. Plain lyrics render as a static text list.
 * Callers own sizing (height/weight); this fills the given bounds.
 */
@Composable
fun LyricsView(
    lyrics: ParsedLyrics,
    positionMs: Long,
    onSeekToLine: ((Long) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    when (lyrics) {
        is ParsedLyrics.Synced -> SyncedLyrics(lyrics, positionMs, onSeekToLine, modifier)
        is ParsedLyrics.Plain -> PlainLyrics(lyrics, modifier)
    }
}

@Composable
private fun SyncedLyrics(
    lyrics: ParsedLyrics.Synced,
    positionMs: Long,
    onSeekToLine: ((Long) -> Unit)?,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val activeIndex = remember(lyrics, positionMs) { lyrics.activeLineIndex(positionMs) }
    LaunchedEffect(activeIndex, lyrics) {
        val target = activeIndex.coerceAtLeast(0)
        if (lyrics.lines.isNotEmpty()) {
            listState.animateScrollToItem(target, scrollOffset = -80)
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
    ) {
        itemsIndexed(lyrics.lines, key = { index, line -> "${line.startMs}:$index" }) { index, line ->
            val isActive = index == activeIndex
            val lineModifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (onSeekToLine != null) {
                            Modifier.clickable { onSeekToLine(line.startMs) }
                        } else {
                            Modifier
                        },
                    ).padding(horizontal = 4.dp, vertical = 6.dp)
            Text(
                text = line.text.ifEmpty { " " },
                style =
                    if (isActive) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.bodyLarge
                    },
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                color =
                    if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                modifier = lineModifier,
            )
        }
    }
}

@Composable
private fun PlainLyrics(
    lyrics: ParsedLyrics.Plain,
    modifier: Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth()) {
        items(lyrics.lines) { line ->
            Text(
                text = line.ifEmpty { " " },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 3.dp),
            )
        }
    }
}
