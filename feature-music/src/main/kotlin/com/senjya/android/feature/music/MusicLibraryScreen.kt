package com.senjya.android.feature.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicArtist
import com.senjya.android.core.model.MusicGenre
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.formatMinutesSecondsMs
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.components.SenjyaPageHeader
import com.senjya.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaTheme

@OptIn(ExperimentalLayoutApi::class)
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
    onDownloadAllClick: () -> Unit = {},
    onPlayNextClick: ((MusicTrack) -> Unit)? = null,
    onAddToQueueClick: ((MusicTrack) -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SenjyaPageHeader(
            title = title,
            onBackClick = onBackClick,
        )

        TabRow(
            selectedTabIndex = uiState.selectedTab.ordinal,
        ) {
            MusicBrowseTab.entries.forEach { tab ->
                Tab(
                    selected = uiState.selectedTab == tab,
                    onClick = { onTabSelected(tab) },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = {
                        Text(
                            text = stringResource(tabLabelRes(tab)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        if (uiState.isShowingArtistDetail || uiState.isShowingGenreDetail) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        if (uiState.isShowingArtistDetail) {
                            stringResource(R.string.music_filter_artist, uiState.selectedArtist?.name.orEmpty())
                        } else {
                            stringResource(R.string.music_filter_genre, uiState.selectedGenre?.name.orEmpty())
                        },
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
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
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
                OutlinedIconButton(
                    onClick = onShuffleAllClick,
                    enabled = !uiState.isResolvingPlayback,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.music_shuffle_all),
                        modifier = Modifier.size(18.dp),
                    )
                }
                if (uiState.isShowingArtistDetail || uiState.isShowingGenreDetail) {
                    OutlinedIconButton(
                        onClick = onDownloadAllClick,
                        enabled = !uiState.isQueueingDownloads,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.music_download_all),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                if (uiState.isResolvingPlayback || uiState.isQueueingDownloads) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                }
            }
            uiState.playbackErrorMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SenjyaSpacing.ScreenHorizontal),
                )
            }
            uiState.downloadErrorMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SenjyaSpacing.ScreenHorizontal),
                )
            }
            uiState.downloadStatusMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SenjyaSpacing.ScreenHorizontal),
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
                            albums = uiState.albums,
                            hasMore = uiState.hasMore,
                            isLoadingMore = uiState.isLoadingMore,
                            onAlbumClick = onAlbumClick,
                            onLoadMore = onLoadMore,
                        )
                    }

                    MusicBrowseTab.ARTISTS -> {
                        if (uiState.selectedArtist != null) {
                            AlbumsGrid(
                                albums = uiState.artistAlbums,
                                hasMore = uiState.hasMore,
                                isLoadingMore = uiState.isLoadingMore,
                                onAlbumClick = onAlbumClick,
                                onLoadMore = onLoadMore,
                            )
                        } else {
                            ArtistsList(
                                uiState = uiState,
                                onArtistClick = onArtistClick,
                                onLoadMore = onLoadMore,
                            )
                        }
                    }

                    MusicBrowseTab.SONGS -> {
                        SongsList(
                            tracks = uiState.tracks,
                            hasMore = uiState.hasMore,
                            isLoadingMore = uiState.isLoadingMore,
                            onTrackClick = onTrackClick,
                            onLoadMore = onLoadMore,
                            onPlayNextClick = onPlayNextClick,
                            onAddToQueueClick = onAddToQueueClick,
                        )
                    }

                    MusicBrowseTab.GENRES -> {
                        if (uiState.selectedGenre != null) {
                            SongsList(
                                tracks = uiState.genreTracks,
                                hasMore = uiState.hasMore,
                                isLoadingMore = uiState.isLoadingMore,
                                onTrackClick = onTrackClick,
                                onLoadMore = onLoadMore,
                                onPlayNextClick = onPlayNextClick,
                                onAddToQueueClick = onAddToQueueClick,
                            )
                        } else {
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
}

@Composable
private fun AlbumsGrid(
    albums: List<MusicAlbum>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onAlbumClick: (MusicAlbum) -> Unit,
    onLoadMore: () -> Unit,
) {
    ProvideCenterRowBringIntoView {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 136.dp),
            contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
                if (hasMore && !isLoadingMore && index >= albums.size - 6) {
                    LaunchedEffect(albums.size) { onLoadMore() }
                }
                ElevatedCard(onClick = { onAlbumClick(album) }) {
                    Column {
                        SenjyaArtworkImage(
                            imageUrl = album.artworkUrl,
                            contentDescription = null,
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
                                minLines = 2,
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
            if (isLoadingMore) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LoadingMoreRow()
                }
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
    ProvideCenterRowBringIntoView {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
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
                    SenjyaArtworkImage(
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
}

@Composable
private fun SongsList(
    tracks: List<MusicTrack>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onTrackClick: (MusicTrack) -> Unit,
    onLoadMore: () -> Unit,
    onPlayNextClick: ((MusicTrack) -> Unit)? = null,
    onAddToQueueClick: ((MusicTrack) -> Unit)? = null,
) {
    ProvideCenterRowBringIntoView {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                if (hasMore && !isLoadingMore && index >= tracks.size - 6) {
                    LaunchedEffect(tracks.size) { onLoadMore() }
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
                    SenjyaArtworkImage(
                        imageUrl = track.artworkUrl,
                        contentDescription = null,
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
                            text = formatMinutesSecondsMs(track.durationMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (onPlayNextClick != null || onAddToQueueClick != null) {
                        var menuExpanded by remember { mutableStateOf(false) }
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(R.string.music_more_options),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            if (onPlayNextClick != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.music_play_next)) },
                                    onClick = {
                                        menuExpanded = false
                                        onPlayNextClick(track)
                                    },
                                )
                            }
                            if (onAddToQueueClick != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.music_add_to_queue)) },
                                    onClick = {
                                        menuExpanded = false
                                        onAddToQueueClick(track)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            if (isLoadingMore) {
                item { LoadingMoreRow() }
            }
        }
    }
}

@Composable
private fun GenresList(
    uiState: MusicLibraryUiState,
    onGenreClick: (MusicGenre) -> Unit,
    onLoadMore: () -> Unit,
) {
    ProvideCenterRowBringIntoView {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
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
                            .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SenjyaArtworkImage(
                        imageUrl = genre.artworkUrl,
                        contentDescription = null,
                        itemType = MediaItemType.ALBUM,
                        modifier = Modifier.size(48.dp).clip(MaterialTheme.shapes.small),
                    )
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
}

@Composable
private fun SpacerWidth() {
    Spacer(modifier = Modifier.width(6.dp))
}

@Composable
private fun LoadingMoreRow() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 16.dp),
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
    SenjyaTheme {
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
