package com.hearth.android.feature.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicArtist
import com.hearth.android.core.model.MusicGenre
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.theme.HearthTheme

@Composable
fun MusicLibraryScreen(
    uiState: MusicLibraryUiState,
    title: String,
    onBackClick: () -> Unit,
    onTabSelected: (MusicBrowseTab) -> Unit,
    onAlbumClick: (MusicAlbum) -> Unit,
    onArtistClick: (MusicArtist) -> Unit,
    onTrackClick: (MusicTrack) -> Unit,
    onGenreClick: (MusicGenre) -> Unit,
    onClearFilterClick: () -> Unit,
    onLoadMore: () -> Unit,
    onRetryClick: () -> Unit,
    onPlayAllClick: () -> Unit,
    onShuffleAllClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.music_library_back),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        ScrollableTabRow(
            selectedTabIndex = uiState.selectedTab.ordinal,
            edgePadding = 8.dp,
        ) {
            MusicBrowseTab.entries.forEach { tab ->
                Tab(
                    selected = uiState.selectedTab == tab,
                    onClick = { onTabSelected(tab) },
                    text = { Text(stringResource(tabLabelRes(tab))) },
                )
            }
        }

        if (uiState.selectedTab == MusicBrowseTab.ALBUMS &&
            (uiState.artistFilterName != null || uiState.genreFilter != null)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        uiState.artistFilterName?.let { artist ->
                            stringResource(R.string.music_filter_artist, artist)
                        } ?: stringResource(R.string.music_filter_genre, uiState.genreFilter.orEmpty()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onClearFilterClick) {
                    Text(stringResource(R.string.music_clear_filter))
                }
            }
        }

        if (!uiState.isLoading && uiState.currentTabItemCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onPlayAllClick,
                    enabled = !uiState.isResolvingPlayback,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    SpacerWidth()
                    Text(stringResource(R.string.music_play_all))
                }
                OutlinedButton(
                    onClick = onShuffleAllClick,
                    enabled = !uiState.isResolvingPlayback,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    SpacerWidth()
                    Text(stringResource(R.string.music_shuffle_all))
                }
                if (uiState.isResolvingPlayback) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                }
            }
            uiState.playbackErrorMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
        }

        when {
            uiState.isLoading && uiState.currentTabItemCount == 0 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            uiState.errorMessage != null && uiState.currentTabItemCount == 0 -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.music_library_error_format, uiState.errorMessage),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetryClick) {
                            Text(stringResource(R.string.music_retry))
                        }
                    }
                }
            }

            uiState.currentTabItemCount == 0 -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.music_library_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                when (uiState.selectedTab) {
                    MusicBrowseTab.ALBUMS -> {
                        AlbumsGrid(
                            uiState = uiState,
                            onAlbumClick = onAlbumClick,
                            onLoadMore = onLoadMore,
                        )
                    }

                    MusicBrowseTab.ARTISTS -> {
                        ArtistsList(
                            uiState = uiState,
                            onArtistClick = onArtistClick,
                            onLoadMore = onLoadMore,
                        )
                    }

                    MusicBrowseTab.SONGS -> {
                        SongsList(
                            uiState = uiState,
                            onTrackClick = onTrackClick,
                            onLoadMore = onLoadMore,
                        )
                    }

                    MusicBrowseTab.GENRES -> {
                        GenresList(
                            uiState = uiState,
                            onGenreClick = onGenreClick,
                            onLoadMore = onLoadMore,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumsGrid(
    uiState: MusicLibraryUiState,
    onAlbumClick: (MusicAlbum) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 136.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(uiState.albums, key = { _, album -> album.id }) { index, album ->
            if (uiState.hasMore && !uiState.isLoadingMore && index >= uiState.albums.size - 6) {
                LaunchedEffect(uiState.albums.size) { onLoadMore() }
            }
            ElevatedCard(onClick = { onAlbumClick(album) }) {
                Column {
                    HearthArtworkImage(
                        imageUrl = album.artworkUrl,
                        contentDescription = album.title,
                        itemType = MediaItemType.ALBUM,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = album.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        album.artistName?.let { artist ->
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
        }
        if (uiState.isLoadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LoadingMoreRow()
            }
        }
    }
}

@Composable
private fun ArtistsList(
    uiState: MusicLibraryUiState,
    onArtistClick: (MusicArtist) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(uiState.artists, key = { _, artist -> artist.id }) { index, artist ->
            if (uiState.hasMore && !uiState.isLoadingMore && index >= uiState.artists.size - 6) {
                LaunchedEffect(uiState.artists.size) { onLoadMore() }
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onArtistClick(artist) }
                        .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HearthArtworkImage(
                    imageUrl = artist.artworkUrl,
                    contentDescription = artist.name,
                    itemType = MediaItemType.PERSON,
                    modifier = Modifier.size(52.dp).clip(MaterialTheme.shapes.small),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.music_artist_counts,
                                pluralStringResource(R.plurals.music_album_count, artist.albumCount, artist.albumCount),
                                pluralStringResource(R.plurals.music_track_count, artist.trackCount, artist.trackCount),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (uiState.isLoadingMore) {
            item { LoadingMoreRow() }
        }
    }
}

@Composable
private fun SongsList(
    uiState: MusicLibraryUiState,
    onTrackClick: (MusicTrack) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(uiState.tracks, key = { _, track -> track.id }) { index, track ->
            if (uiState.hasMore && !uiState.isLoadingMore && index >= uiState.tracks.size - 6) {
                LaunchedEffect(uiState.tracks.size) { onLoadMore() }
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onTrackClick(track) }
                        .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HearthArtworkImage(
                    imageUrl = track.artworkUrl,
                    contentDescription = track.title,
                    itemType = MediaItemType.TRACK,
                    modifier = Modifier.size(48.dp).clip(MaterialTheme.shapes.small),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = listOfNotNull(track.artistName, track.albumTitle).joinToString(" • ")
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
                if (track.durationMs > 0L) {
                    Text(
                        text = formatTrackDuration(track.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (uiState.isLoadingMore) {
            item { LoadingMoreRow() }
        }
    }
}

@Composable
private fun GenresList(
    uiState: MusicLibraryUiState,
    onGenreClick: (MusicGenre) -> Unit,
    onLoadMore: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(uiState.genres, key = { _, genre -> genre.name }) { index, genre ->
            if (uiState.hasMore && !uiState.isLoadingMore && index >= uiState.genres.size - 6) {
                LaunchedEffect(uiState.genres.size) { onLoadMore() }
            }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onGenreClick(genre) }
                        .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = genre.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.music_artist_counts,
                                pluralStringResource(R.plurals.music_album_count, genre.albumCount, genre.albumCount),
                                pluralStringResource(R.plurals.music_track_count, genre.trackCount, genre.trackCount),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (uiState.isLoadingMore) {
            item { LoadingMoreRow() }
        }
    }
}

@Composable
private fun SpacerWidth() {
    Spacer(modifier = Modifier.width(6.dp))
}

@Composable
private fun LoadingMoreRow() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

private fun tabLabelRes(tab: MusicBrowseTab): Int =
    when (tab) {
        MusicBrowseTab.ALBUMS -> R.string.music_tab_albums
        MusicBrowseTab.ARTISTS -> R.string.music_tab_artists
        MusicBrowseTab.SONGS -> R.string.music_tab_songs
        MusicBrowseTab.GENRES -> R.string.music_tab_genres
    }

private fun formatTrackDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Preview(showBackground = true)
@Composable
private fun MusicLibraryScreenPreview() {
    val track =
        MusicTrack(
            id = "t1",
            title = "Merry-Go-Round of Life",
            artistName = "Joe Hisaishi",
            albumTitle = "Howl's Moving Castle",
            durationMs = 234_000L,
            streamUrl = "http://localhost/audio/1",
        )
    HearthTheme {
        Surface {
            MusicLibraryScreen(
                uiState =
                    MusicLibraryUiState(
                        albums =
                            listOf(
                                MusicAlbum(id = "a1", title = "Howl's Moving Castle", artistName = "Joe Hisaishi", tracks = listOf(track)),
                            ),
                        artists = listOf(MusicArtist(id = "ar1", name = "Joe Hisaishi", albumCount = 3, trackCount = 42)),
                        tracks = listOf(track),
                        genres = listOf(MusicGenre(name = "Soundtrack", albumCount = 3, trackCount = 42)),
                    ),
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
