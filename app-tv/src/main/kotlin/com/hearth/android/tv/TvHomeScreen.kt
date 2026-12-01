package com.hearth.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.feature.library.HomeUiState
import com.hearth.android.feature.library.R as LibraryR

@Composable
fun TvHomeScreen(
    uiState: HomeUiState,
    onItemClick: (MediaItemSummary) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        HomeUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(LibraryR.string.home_title), style = MaterialTheme.typography.bodyLarge)
            }
        }

        HomeUiState.Empty -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(LibraryR.string.home_empty), style = MaterialTheme.typography.bodyLarge)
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
            val shelves = uiState.shelves
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = modifier.fillMaxSize(),
            ) {
                if (shelves.continueWatching.isNotEmpty()) {
                    item {
                        TvHomeShelfRow(
                            title = stringResource(LibraryR.string.home_continue_watching),
                            items = shelves.continueWatching,
                            onItemClick = onItemClick,
                        )
                    }
                }
                if (shelves.favorites.isNotEmpty()) {
                    item {
                        TvHomeShelfRow(
                            title = stringResource(LibraryR.string.home_favorites),
                            items = shelves.favorites,
                            onItemClick = onItemClick,
                        )
                    }
                }
                if (shelves.recentlyAdded.isNotEmpty()) {
                    item {
                        TvHomeShelfRow(
                            title = stringResource(LibraryR.string.home_recently_added),
                            items = shelves.recentlyAdded,
                            onItemClick = onItemClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvHomeShelfRow(
    title: String,
    items: List<MediaItemSummary>,
    onItemClick: (MediaItemSummary) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(items, key = { it.id }) { item ->
                Card(
                    onClick = { onItemClick(item) },
                    modifier = Modifier.width(160.dp),
                ) {
                    Column {
                        HearthArtworkImage(
                            imageUrl = item.imageUrl,
                            contentDescription = item.title,
                            itemType = item.type,
                            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f),
                        )
                        Column(modifier = Modifier.padding(10.dp)) {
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
