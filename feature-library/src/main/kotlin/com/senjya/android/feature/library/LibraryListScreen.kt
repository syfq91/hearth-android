package com.senjya.android.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.ui.components.SenjyaEmptyState
import com.senjya.android.core.ui.components.SenjyaErrorState
import com.senjya.android.core.ui.components.SenjyaLoadingState
import com.senjya.android.core.ui.components.SenjyaPageHeader
import com.senjya.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaTheme

@Composable
fun LibraryListScreen(
    uiState: LibraryListUiState,
    onLibraryClick: (Library) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFavoritesClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        SenjyaPageHeader(
            title = stringResource(R.string.libraries_title),
            onProfileClick = onProfileClick,
            trailingActions =
                if (onFavoritesClick != null || onSearchClick != null) {
                    {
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
                    }
                } else {
                    null
                },
        )

        when (uiState) {
            LibraryListUiState.Loading -> SenjyaLoadingState()

            LibraryListUiState.Empty -> SenjyaEmptyState(message = stringResource(R.string.libraries_empty))

            is LibraryListUiState.Error -> {
                SenjyaErrorState(
                    message = stringResource(R.string.libraries_error_format, uiState.message),
                    onRetryClick = onRetryClick,
                )
            }

            is LibraryListUiState.Loaded -> {
                ProvideCenterRowBringIntoView {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(uiState.libraries, key = { it.id }) { library ->
                            LibraryCard(
                                library = library,
                                onClick = { onLibraryClick(library) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryCard(
    library: Library,
    onClick: () -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = library.type.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = library.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(library.type.labelRes()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

fun LibraryType.icon(): ImageVector =
    when (this) {
        LibraryType.MOVIE -> Icons.Filled.Movie
        LibraryType.TV -> Icons.Filled.Tv
        LibraryType.MUSIC -> Icons.Filled.MusicNote
        LibraryType.BOOK -> Icons.AutoMirrored.Filled.MenuBook
        LibraryType.UNKNOWN -> Icons.Filled.Folder
    }

fun LibraryType.labelRes(): Int =
    when (this) {
        LibraryType.MOVIE -> R.string.library_type_movie
        LibraryType.TV -> R.string.library_type_tv
        LibraryType.MUSIC -> R.string.library_type_music
        LibraryType.BOOK -> R.string.library_type_book
        LibraryType.UNKNOWN -> R.string.library_type_unknown
    }

@Preview(showBackground = true)
@Composable
private fun LibraryListScreenPreview() {
    SenjyaTheme {
        Surface {
            LibraryListScreen(
                uiState =
                    LibraryListUiState.Loaded(
                        listOf(
                            Library("1", "Anime", LibraryType.TV),
                            Library("2", "Anime Movies", LibraryType.MOVIE),
                            Library("3", "Music", LibraryType.MUSIC),
                            Library("4", "Manga", LibraryType.BOOK),
                        ),
                    ),
                onLibraryClick = {},
                onRetryClick = {},
            )
        }
    }
}
