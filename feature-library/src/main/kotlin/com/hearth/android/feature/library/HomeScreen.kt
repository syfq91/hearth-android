package com.hearth.android.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.components.artworkAspectRatio
import com.hearth.android.core.ui.theme.HearthTheme

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onItemClick: (MediaItemSummary) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDownloadsClick: (() -> Unit)? = null,
    onFavoritesClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
    onOpenLibraryClick: ((Library) -> Unit)? = null,
    onOpenMusicLibraryClick: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    var isTopBarVisible by remember { mutableStateOf(true) }
    val topBarScrollConnection =
        remember(listState) {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (available.y < -1f && listState.canScrollForward) {
                        isTopBarVisible = false
                    } else if (available.y > 1f) {
                        isTopBarVisible = true
                    }
                    return Offset.Zero
                }
            }
        }

    Column(modifier = modifier.fillMaxSize().nestedScroll(topBarScrollConnection)) {
        AnimatedVisibility(visible = isTopBarVisible) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_title),
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (onSearchClick != null || onFavoritesClick != null || onProfileClick != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onFavoritesClick != null) {
                            IconButton(onClick = onFavoritesClick) {
                                Icon(
                                    imageVector = Icons.Filled.Favorite,
                                    contentDescription = stringResource(R.string.favorites_title),
                                )
                            }
                        }
                        if (onSearchClick != null) {
                            IconButton(onClick = onSearchClick) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.search_title),
                                )
                            }
                        }
                        if (onProfileClick != null) {
                            IconButton(onClick = onProfileClick) {
                                Icon(
                                    imageVector = Icons.Filled.AccountCircle,
                                    contentDescription = stringResource(R.string.home_profile),
                                )
                            }
                        }
                    }
                }
            }
        }

        when (uiState) {
            HomeUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            HomeUiState.Empty -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.home_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            is HomeUiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_error_format, uiState.message),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetryClick) {
                            Text(stringResource(R.string.libraries_retry))
                        }
                        if (onDownloadsClick != null) {
                            OutlinedButton(onClick = onDownloadsClick) {
                                Text(stringResource(R.string.downloads_view_action))
                            }
                        }
                    }
                }
            }

            is HomeUiState.Loaded -> {
                val shelves = uiState.shelves
                val hasHomeShelves =
                    shelves.continueWatching.isNotEmpty() ||
                        shelves.continueReading.isNotEmpty() ||
                        shelves.recentAlbums.isNotEmpty() ||
                        shelves.recentlyAddedByLibrary.isNotEmpty()
                if (uiState.isRefreshing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (uiState.refreshErrorMessage != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.home_refresh_error_format, uiState.refreshErrorMessage),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = onRetryClick) {
                            Text(stringResource(R.string.libraries_retry))
                        }
                    }
                }
                if (!hasHomeShelves) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.home_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (shelves.continueWatching.isNotEmpty()) {
                            item {
                                HomeShelfRow(
                                    title = stringResource(R.string.home_continue_watching),
                                    items = shelves.continueWatching,
                                    onItemClick = onItemClick,
                                )
                            }
                        }
                        if (shelves.continueReading.isNotEmpty()) {
                            item {
                                HomeShelfRow(
                                    title = stringResource(R.string.home_continue_reading),
                                    items = shelves.continueReading,
                                    onItemClick = onItemClick,
                                )
                            }
                        }
                        if (shelves.recentAlbums.isNotEmpty()) {
                            item {
                                HomeShelfRow(
                                    title = stringResource(R.string.home_recently_added_albums),
                                    items = shelves.recentAlbums,
                                    onItemClick = onItemClick,
                                    onOpenLibraryClick = onOpenMusicLibraryClick,
                                    openLibraryContentDescription =
                                        stringResource(R.string.home_open_music_library),
                                )
                            }
                        }
                        if (shelves.recentlyAddedByLibrary.isNotEmpty()) {
                            items(
                                items = shelves.recentlyAddedByLibrary,
                                key = { "recently_added_lib_${it.libraryId}" },
                            ) { shelf ->
                                HomeShelfRow(
                                    title = stringResource(R.string.home_recently_added_library, shelf.libraryName),
                                    items = shelf.items,
                                    onItemClick = onItemClick,
                                    onOpenLibraryClick =
                                        onOpenLibraryClick?.let { callback ->
                                            { callback(Library(shelf.libraryId, shelf.libraryName, shelf.libraryType)) }
                                        },
                                    openLibraryContentDescription =
                                        stringResource(R.string.home_open_library, shelf.libraryName),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeShelfRow(
    title: String,
    items: List<MediaItemSummary>,
    onItemClick: (MediaItemSummary) -> Unit,
    onOpenLibraryClick: (() -> Unit)? = null,
    openLibraryContentDescription: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (onOpenLibraryClick != null) {
                IconButton(onClick = onOpenLibraryClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = openLibraryContentDescription,
                    )
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                ElevatedCard(
                    onClick = { onItemClick(item) },
                    modifier = Modifier.width(136.dp),
                ) {
                    Column {
                        HearthArtworkImage(
                            imageUrl = item.imageUrl,
                            contentDescription = item.title,
                            itemType = item.type,
                            modifier = Modifier.fillMaxWidth().aspectRatio(artworkAspectRatio(item.type)),
                        )
                        item.progressFraction?.let { progress ->
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            item.subtitle?.let { sub ->
                                Text(
                                    text = sub,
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
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    HearthTheme {
        Surface {
            HomeScreen(
                uiState =
                    HomeUiState.Loaded(
                        HomeShelves(
                            continueWatching =
                                listOf(
                                    MediaItemSummary("1", "Frieren", "Ep 4", MediaItemType.SERIES, progressFraction = 0.6f),
                                ),
                            continueReading =
                                listOf(
                                    MediaItemSummary("2", "Spice and Wolf", "35%", MediaItemType.BOOK, progressFraction = 0.35f),
                                ),
                            favorites =
                                listOf(
                                    MediaItemSummary("3", "Spirited Away", "2001", MediaItemType.MOVIE, isFavorite = true),
                                ),
                        ),
                    ),
                onItemClick = {},
                onRetryClick = {},
            )
        }
    }
}
