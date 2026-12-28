package com.hearth.android.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.components.HearthEmptyState
import com.hearth.android.core.ui.components.HearthErrorState
import com.hearth.android.core.ui.components.HearthLoadingState
import com.hearth.android.core.ui.components.HearthMediaItemCard
import com.hearth.android.core.ui.components.HearthPageHeader
import com.hearth.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.hearth.android.core.ui.focus.ProvidePaddedHorizontalBringIntoView
import com.hearth.android.core.ui.theme.HearthSpacing
import com.hearth.android.core.ui.theme.HearthTheme

/** Favorited items belonging to a single library, shown as one row on the Favorites screen. */
data class FavoritesLibraryShelf(
    val libraryId: String?,
    val libraryName: String?,
    val items: List<MediaItemSummary>,
)

/**
 * Groups favorites by library, preserving first-appearance (server recency) order of both
 * shelves and items within a shelf. Items with no library id form a single shelf in that order.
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
    onProfileClick: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        HearthPageHeader(
            title = stringResource(R.string.favorites_title),
            onBackClick = onBackClick,
            onProfileClick = onProfileClick,
        )

        when (uiState) {
            HomeUiState.Loading -> HearthLoadingState()

            is HomeUiState.Error -> {
                HearthErrorState(
                    message = stringResource(R.string.home_error_format, uiState.message),
                    onRetryClick = onRetryClick,
                )
            }

            HomeUiState.Empty -> HearthEmptyState(message = stringResource(R.string.favorites_empty))

            is HomeUiState.Loaded -> {
                val favorites = uiState.shelves.favorites
                val shelves = remember(favorites) { groupFavoritesByLibrary(favorites) }
                if (favorites.isEmpty()) {
                    HearthEmptyState(message = stringResource(R.string.favorites_empty))
                } else {
                    ProvideCenterRowBringIntoView {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(20.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(
                                items = shelves,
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
            modifier = Modifier.padding(horizontal = HearthSpacing.ScreenHorizontal),
        )
        ProvidePaddedHorizontalBringIntoView {
            LazyRow(
                contentPadding = PaddingValues(horizontal = HearthSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    HearthMediaItemCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.width(136.dp),
                    )
                }
            }
        }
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
