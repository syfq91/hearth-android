package com.hearth.android.feature.library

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.components.artworkAspectRatio
import com.hearth.android.core.ui.theme.HearthTheme

/** Favorited items belonging to a single library, shown as one row on the Favorites screen. */
data class FavoritesLibraryShelf(
    val libraryId: String?,
    val libraryName: String?,
    val items: List<MediaItemSummary>,
)

/**
 * Groups favorites by library, preserving first-appearance (server recency) order of both
 * shelves and items within a shelf. Items with no library id form a single trailing shelf.
 */
fun groupFavoritesByLibrary(favorites: List<MediaItemSummary>): List<FavoritesLibraryShelf> =
    favorites.groupBy { it.libraryId }.map { (libraryId, items) ->
        FavoritesLibraryShelf(
            libraryId = libraryId,
            libraryName = items.firstNotNullOfOrNull { it.libraryName },
            items = items,
        )
    }

/**
 * Row heading for a favorites shelf: library name when known, otherwise the library-type
 * label derived from the items in the shelf.
 */
@Composable
fun favoritesShelfTitle(shelf: FavoritesLibraryShelf): String {
    shelf.libraryName?.let { return it }
    val typeLabelRes =
        when (shelf.items.firstOrNull()?.type) {
            MediaItemType.MOVIE -> R.string.library_type_movie
            MediaItemType.SERIES, MediaItemType.EPISODE -> R.string.library_type_tv
            MediaItemType.ALBUM, MediaItemType.TRACK -> R.string.library_type_music
            MediaItemType.BOOK -> R.string.library_type_book
            MediaItemType.PERSON, MediaItemType.UNKNOWN, null -> R.string.library_type_unknown
        }
    return stringResource(typeLabelRes)
}

@Composable
fun FavoritesScreen(
    uiState: HomeUiState,
    onItemClick: (MediaItemSummary) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onBackClick: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (onBackClick != null) 8.dp else 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBackClick != null) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.library_items_back),
                    )
                }
            }
            Text(
                text = stringResource(R.string.favorites_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        }

        when (uiState) {
            HomeUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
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
                    }
                }
            }

            HomeUiState.Empty -> {
                FavoritesEmptyState()
            }

            is HomeUiState.Loaded -> {
                val favorites = uiState.shelves.favorites
                if (favorites.isEmpty()) {
                    FavoritesEmptyState()
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            items = groupFavoritesByLibrary(favorites),
                            key = { "favorites_lib_${it.libraryId ?: "unknown"}" },
                        ) { shelf ->
                            FavoritesShelfRow(
                                title = favoritesShelfTitle(shelf),
                                items = shelf.items,
                                onItemClick = onItemClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritesShelfRow(
    title: String,
    items: List<MediaItemSummary>,
    onItemClick: (MediaItemSummary) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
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
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            item.subtitle?.let { subtitle ->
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
            }
        }
    }
}

@Composable
private fun FavoritesEmptyState() {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.favorites_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoritesScreenPreview() {
    HearthTheme {
        Surface {
            FavoritesScreen(
                uiState =
                    HomeUiState.Loaded(
                        HomeShelves(
                            favorites =
                                listOf(
                                    MediaItemSummary(
                                        id = "1",
                                        title = "Spirited Away",
                                        subtitle = "2001",
                                        type = MediaItemType.MOVIE,
                                        isFavorite = true,
                                        libraryId = "lib-movies",
                                        libraryName = "Movies",
                                    ),
                                    MediaItemSummary(
                                        id = "2",
                                        title = "Frieren",
                                        subtitle = "28 episodes",
                                        type = MediaItemType.SERIES,
                                        isFavorite = true,
                                        libraryId = "lib-tv",
                                        libraryName = "Anime",
                                    ),
                                ),
                        ),
                    ),
                onItemClick = {},
                onRetryClick = {},
            )
        }
    }
}
