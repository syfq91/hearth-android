package com.hearth.android.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryFolderItem
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.theme.HearthTheme

@Composable
fun LibraryItemsScreen(
    uiState: LibraryItemsUiState,
    onBackClick: () -> Unit,
    onItemClick: (MediaItemSummary) -> Unit,
    onLoadMore: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFolderClick: (LibraryFolderItem) -> Unit = {},
) {
    val currentFolderName =
        uiState.currentFolderPath
            ?.trimEnd('/')
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
    val hasContent = uiState.folders.isNotEmpty() || uiState.items.isNotEmpty()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.library_items_back),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentFolderName ?: uiState.library?.name.orEmpty(),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (uiState.isInsideFolder) {
                    val libraryName = uiState.library?.name.orEmpty()
                    val path = uiState.currentFolderPath.orEmpty()
                    val breadcrumb =
                        if (libraryName.isNotBlank()) "$libraryName / $path" else path
                    Text(
                        text = breadcrumb,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        when {
            uiState.isLoading && !hasContent -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            uiState.errorMessage != null && !hasContent -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.library_items_error_format, uiState.errorMessage),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetryClick) {
                            Text(stringResource(R.string.libraries_retry))
                        }
                    }
                }
            }

            !hasContent -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text =
                            stringResource(
                                if (uiState.isInsideFolder) {
                                    R.string.library_folder_empty
                                } else {
                                    R.string.library_items_empty
                                },
                            ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                val aspectRatio =
                    if (uiState.library?.type == LibraryType.MUSIC) 1f else 2f / 3f
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 136.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(uiState.folders, key = { folder -> "folder:${folder.path}" }) { folder ->
                        FolderGridCard(
                            folder = folder,
                            aspectRatio = aspectRatio,
                            onClick = { onFolderClick(folder) },
                        )
                    }

                    itemsIndexed(uiState.items, key = { _, item -> "item:${item.id}" }) { index, item ->
                        if (uiState.hasMore && !uiState.isLoadingMore && index >= uiState.items.size - 6) {
                            LaunchedEffect(uiState.items.size) {
                                onLoadMore()
                            }
                        }
                        MediaItemGridCard(
                            item = item,
                            aspectRatio = aspectRatio,
                            onClick = { onItemClick(item) },
                        )
                    }

                    if (uiState.isLoadingMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderGridCard(
    folder: LibraryFolderItem,
    aspectRatio: Float,
    onClick: () -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            if (folder.imageUrl != null) {
                HearthArtworkImage(
                    imageUrl = folder.imageUrl,
                    contentDescription = folder.name,
                    itemType = MediaItemType.BOOK,
                    modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = pluralStringResource(R.plurals.library_folder_item_count, folder.itemCount, folder.itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MediaItemGridCard(
    item: MediaItemSummary,
    aspectRatio: Float,
    onClick: () -> Unit,
) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            HearthArtworkImage(
                imageUrl = item.imageUrl,
                contentDescription = item.title,
                itemType = item.type,
                modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio),
            )
            item.progressFraction?.let { progress ->
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Column(
                modifier = Modifier.padding(10.dp),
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryItemsScreenPreview() {
    HearthTheme {
        Surface {
            LibraryItemsScreen(
                uiState =
                    LibraryItemsUiState(
                        library = Library("1", "Anime", LibraryType.TV),
                        items =
                            listOf(
                                MediaItemSummary("1", "Frieren", "28 episodes", MediaItemType.SERIES, 2023),
                                MediaItemSummary("2", "Dungeon Meshi", "24 episodes", MediaItemType.SERIES, 2024),
                            ),
                    ),
                onBackClick = {},
                onItemClick = {},
                onLoadMore = {},
                onRetryClick = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun BookFoldersLibraryItemsScreenPreview() {
    HearthTheme {
        Surface {
            LibraryItemsScreen(
                uiState =
                    LibraryItemsUiState(
                        library = Library("2", "Books", LibraryType.BOOK),
                        folders =
                            listOf(
                                LibraryFolderItem(name = "Sci-Fi", path = "Sci-Fi", itemCount = 12),
                                LibraryFolderItem(name = "Manga", path = "Manga", itemCount = 1),
                            ),
                        items =
                            listOf(
                                MediaItemSummary("b1", "Dune", "Frank Herbert", MediaItemType.BOOK, 1965),
                            ),
                    ),
                onBackClick = {},
                onItemClick = {},
                onLoadMore = {},
                onRetryClick = {},
            )
        }
    }
}
