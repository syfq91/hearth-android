package com.hearth.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.components.artworkAspectRatio
import com.hearth.android.feature.library.HomeUiState
import com.hearth.android.feature.library.R as LibraryR

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TvFavoritesScreen(
    uiState: HomeUiState,
    onItemClick: (MediaItemSummary) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    lastFocusedItemId: String? = null,
    onItemFocused: (String) -> Unit = {},
) {
    when (uiState) {
        HomeUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(LibraryR.string.favorites_title), style = MaterialTheme.typography.bodyLarge)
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
                val gridState = rememberLazyGridState()
                val restoreRequester = remember { FocusRequester() }
                var restored by remember(lastFocusedItemId) { mutableStateOf(false) }
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 180.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = modifier.fillMaxSize().focusRestorer(),
                ) {
                    items(favorites, key = { it.id }) { item ->
                        val cardModifier =
                            Modifier
                                .fillMaxWidth()
                                .then(
                                    if (item.id == lastFocusedItemId) {
                                        Modifier
                                            .focusRequester(restoreRequester)
                                            .onGloballyPositioned {
                                                if (!restored) {
                                                    restored = true
                                                    runCatching { restoreRequester.requestFocus() }
                                                }
                                            }
                                    } else {
                                        Modifier
                                    },
                                ).onFocusChanged { state ->
                                    if (state.isFocused) onItemFocused(item.id)
                                }
                        Card(
                            onClick = { onItemClick(item) },
                            modifier = cardModifier,
                        ) {
                            Column {
                                HearthArtworkImage(
                                    imageUrl = item.imageUrl,
                                    contentDescription = item.title,
                                    itemType = item.type,
                                    modifier = Modifier.fillMaxWidth().aspectRatio(artworkAspectRatio(item.type)),
                                )
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    item.subtitle?.let { subtitle ->
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall,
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
    }
}
