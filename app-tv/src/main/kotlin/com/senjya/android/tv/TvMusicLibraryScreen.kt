package com.senjya.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedIconButton
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Tab
import androidx.tv.material3.TabRow
import androidx.tv.material3.TabRowDefaults
import androidx.tv.material3.Text
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicArtist
import com.senjya.android.core.model.MusicGenre
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.focus.CenterRowBringIntoViewSpec
import com.senjya.android.feature.music.MusicBrowseTab
import com.senjya.android.feature.music.MusicLibraryUiState
import com.senjya.android.feature.music.R as MusicR

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun TvMusicLibraryScreen(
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
    BackHandler(onBack = onBackClick)

    val tabs = MusicBrowseTab.entries
    val selectedIndex = tabs.indexOf(uiState.selectedTab).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Button(
                    onClick = onPlayAllClick,
                    enabled = !uiState.isResolvingPlayback,
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(MusicR.string.music_play_all))
                }
                OutlinedIconButton(
                    onClick = onShuffleAllClick,
                    enabled = !uiState.isResolvingPlayback,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = stringResource(MusicR.string.music_shuffle_all),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            val tabFocusRequesters = remember(tabs.size) { List(tabs.size) { FocusRequester() } }
            TabRow(
                selectedTabIndex = selectedIndex,
                indicator = { tabPositions, doesTabRowHaveFocus ->
                    tabPositions.getOrNull(selectedIndex)?.let { position ->
                        TabRowDefaults.PillIndicator(
                            currentTabPosition = position,
                            doesTabRowHaveFocus = doesTabRowHaveFocus,
                            activeColor = MaterialTheme.colorScheme.primary,
                            inactiveColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                    }
                },
                modifier =
                    Modifier.focusProperties {
                        onEnter = {
                            tabFocusRequesters.getOrNull(selectedIndex)?.requestFocus()
                        }
                    },
            ) {
                tabs.forEachIndexed { index, tab ->
                    val labelRes =
                        when (tab) {
                            MusicBrowseTab.ALBUMS -> MusicR.string.music_tab_albums
                            MusicBrowseTab.ARTISTS -> MusicR.string.music_tab_artists
                            MusicBrowseTab.SONGS -> MusicR.string.music_tab_songs
                            MusicBrowseTab.GENRES -> MusicR.string.music_tab_genres
                        }
                    Tab(
                        selected = index == selectedIndex,
                        onFocus = { onTabSelected(tab) },
                        onClick = { onTabSelected(tab) },
                        colors = senjyaTabColors(),
                        modifier = Modifier.focusRequester(tabFocusRequesters[index]),
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        val activeArtist = uiState.selectedArtist?.takeIf { uiState.isShowingArtistDetail }
        val activeGenre = uiState.selectedGenre?.takeIf { uiState.isShowingGenreDetail }
        if (activeArtist != null || activeGenre != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text =
                        if (activeArtist != null) {
                            stringResource(MusicR.string.music_filter_artist, activeArtist.name)
                        } else {
                            stringResource(MusicR.string.music_filter_genre, activeGenre?.name.orEmpty())
                        },
                    style = MaterialTheme.typography.titleMedium,
                )
                OutlinedButton(onClick = onClearFilterClick) {
                    Text(stringResource(MusicR.string.music_clear_filter))
                }
            }
        }
        uiState.playbackErrorMessage?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        when {
            uiState.isLoading && uiState.currentTabItemCount == 0 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }

            uiState.errorMessage != null && uiState.currentTabItemCount == 0 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(MusicR.string.music_library_error_format, uiState.errorMessage.orEmpty()),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetryClick) {
                            Text(stringResource(MusicR.string.music_retry))
                        }
                    }
                }
            }

            uiState.currentTabItemCount == 0 -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(MusicR.string.music_library_empty),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            else -> {
                CompositionLocalProvider(LocalBringIntoViewSpec provides CenterRowBringIntoViewSpec) {
                    when (uiState.selectedTab) {
                        MusicBrowseTab.ALBUMS ->
                            TvMusicAlbumsGrid(
                                albums = uiState.albums,
                                hasMore = uiState.hasMore,
                                isLoadingMore = uiState.isLoadingMore,
                                onLoadMore = onLoadMore,
                                onAlbumClick = onAlbumClick,
                            )

                        MusicBrowseTab.ARTISTS ->
                            if (uiState.isShowingArtistDetail) {
                                TvMusicAlbumsGrid(
                                    albums = uiState.artistAlbums,
                                    hasMore = uiState.hasMore,
                                    isLoadingMore = uiState.isLoadingMore,
                                    onLoadMore = onLoadMore,
                                    onAlbumClick = onAlbumClick,
                                )
                            } else {
                                TvMusicArtistsList(
                                    artists = uiState.artists,
                                    hasMore = uiState.hasMore,
                                    isLoadingMore = uiState.isLoadingMore,
                                    onLoadMore = onLoadMore,
                                    onArtistClick = onArtistClick,
                                )
                            }

                        MusicBrowseTab.SONGS ->
                            TvMusicTracksList(
                                tracks = uiState.tracks,
                                hasMore = uiState.hasMore,
                                isLoadingMore = uiState.isLoadingMore,
                                onLoadMore = onLoadMore,
                                onTrackClick = onTrackClick,
                            )

                        MusicBrowseTab.GENRES ->
                            if (uiState.isShowingGenreDetail) {
                                TvMusicTracksList(
                                    tracks = uiState.genreTracks,
                                    hasMore = uiState.hasMore,
                                    isLoadingMore = uiState.isLoadingMore,
                                    onLoadMore = onLoadMore,
                                    onTrackClick = onTrackClick,
                                )
                            } else {
                                TvMusicGenresList(
                                    genres = uiState.genres,
                                    hasMore = uiState.hasMore,
                                    isLoadingMore = uiState.isLoadingMore,
                                    onLoadMore = onLoadMore,
                                    onGenreClick = onGenreClick,
                                )
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvMusicAlbumsGrid(
    albums: List<MusicAlbum>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onAlbumClick: (MusicAlbum) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 144.dp),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
            if (hasMore && !isLoadingMore && index >= albums.size - 6) {
                LaunchedEffect(albums.size) { onLoadMore() }
            }
            StandardCardContainer(
                modifier = Modifier.fillMaxWidth(),
                imageCard = { interactionSource ->
                    val albumDescription =
                        listOfNotNull(album.title, album.artistName?.takeIf { it.isNotBlank() }).joinToString(", ")
                    Card(
                        onClick = { onAlbumClick(album) },
                        interactionSource = interactionSource,
                        border = senjyaCardBorder(),
                        modifier = Modifier.semantics { contentDescription = albumDescription },
                    ) {
                        SenjyaArtworkImage(
                            imageUrl = album.artworkUrl,
                            contentDescription = null,
                            itemType = MediaItemType.ALBUM,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        )
                    }
                },
                title = {
                    Text(
                        text = album.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 14.dp),
                    )
                },
                subtitle = {
                    album.artistName?.takeIf { it.isNotBlank() }?.let { artist ->
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun TvMusicArtistsList(
    artists: List<MusicArtist>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onArtistClick: (MusicArtist) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(artists, key = { _, artist -> artist.id }) { index, artist ->
            if (hasMore && !isLoadingMore && index >= artists.size - 6) {
                LaunchedEffect(artists.size) { onLoadMore() }
            }
            Card(
                onClick = { onArtistClick(artist) },
                scale = CardDefaults.scale(focusedScale = 1.02f),
                border = senjyaCardBorder(),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val albumsLabel = pluralStringResource(MusicR.plurals.music_album_count, artist.albumCount, artist.albumCount)
                    val tracksLabel = pluralStringResource(MusicR.plurals.music_track_count, artist.trackCount, artist.trackCount)
                    Text(
                        text = stringResource(MusicR.string.music_artist_counts, albumsLabel, tracksLabel),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TvMusicTracksList(
    tracks: List<MusicTrack>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onTrackClick: (MusicTrack) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
            if (hasMore && !isLoadingMore && index >= tracks.size - 6) {
                LaunchedEffect(tracks.size) { onLoadMore() }
            }
            Card(
                onClick = { onTrackClick(track) },
                scale = CardDefaults.scale(focusedScale = 1.02f),
                border = senjyaCardBorder(),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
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
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle =
                            listOfNotNull(track.artistName, track.albumTitle)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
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
                    track.durationMs.takeIf { it > 0L }?.let { ms ->
                        val sec = ms / 1000L
                        Text(
                            text = "%d:%02d".format(sec / 60L, sec % 60L),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvMusicGenresList(
    genres: List<MusicGenre>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onGenreClick: (MusicGenre) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 200.dp),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(genres, key = { _, genre -> genre.name }) { index, genre ->
            if (hasMore && !isLoadingMore && index >= genres.size - 6) {
                LaunchedEffect(genres.size) { onLoadMore() }
            }
            Card(
                onClick = { onGenreClick(genre) },
                border = senjyaCardBorder(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SenjyaArtworkImage(
                        imageUrl = genre.artworkUrl,
                        contentDescription = null,
                        itemType = MediaItemType.ALBUM,
                        modifier = Modifier.size(56.dp).clip(MaterialTheme.shapes.small),
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = genre.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = pluralStringResource(MusicR.plurals.music_track_count, genre.trackCount, genre.trackCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
