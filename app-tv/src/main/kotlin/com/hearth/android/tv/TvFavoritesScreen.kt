package com.hearth.android.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.focus.CenterRowBringIntoViewSpec
import com.hearth.android.core.ui.focus.paddedBringIntoViewSpec
import com.hearth.android.feature.library.HomeUiState
import com.hearth.android.feature.library.favoritesShelfTitle
import com.hearth.android.feature.library.groupFavoritesByLibrary
import com.hearth.android.feature.library.R as LibraryR

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvFavoritesScreen(
    uiState: HomeUiState,
    onItemClick: (MediaItemSummary) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    lastFocusedItemId: String? = null,
    restoreFocus: Boolean = true,
    onItemFocused: (String) -> Unit = {},
) {
    val shouldRestoreFocus = remember { restoreFocus }
    when (uiState) {
        HomeUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }

        HomeUiState.Empty -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(LibraryR.string.favorites_empty), style = MaterialTheme.typography.bodyLarge)
            }
        }

        is HomeUiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(LibraryR.string.home_error_format, uiState.message),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetryClick) {
                        Text(stringResource(LibraryR.string.libraries_retry))
                    }
                }
            }
        }

        is HomeUiState.Loaded -> {
            val favorites = uiState.shelves.favorites.filter { it.type != MediaItemType.BOOK }
            if (favorites.isEmpty()) {
                Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(LibraryR.string.favorites_empty),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                val listState = rememberLazyListState()
                val horizontalMarginPx = with(LocalDensity.current) { 16.dp.toPx() }
                val horizontalBringIntoViewSpec =
                    remember(horizontalMarginPx) { paddedBringIntoViewSpec(horizontalMarginPx) }
                val shelves = remember(favorites) { groupFavoritesByLibrary(favorites) }
                CompositionLocalProvider(LocalBringIntoViewSpec provides CenterRowBringIntoViewSpec) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = modifier.fillMaxSize(),
                    ) {
                        items(
                            items = shelves,
                            key = { "favorites_lib_${it.libraryId ?: "unknown"}" },
                        ) { shelf ->
                            TvMediaShelfRow(
                                title = favoritesShelfTitle(shelf),
                                items = shelf.items,
                                lastFocusedItemId = if (shouldRestoreFocus) lastFocusedItemId else null,
                                onItemFocused = onItemFocused,
                                horizontalBringIntoViewSpec = horizontalBringIntoViewSpec,
                                onItemClick = onItemClick,
                                verticalPadding = 12.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}
