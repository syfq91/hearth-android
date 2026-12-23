package com.hearth.android.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.formatEpisodeCode
import com.hearth.android.core.model.toFileUriString
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.components.HearthEmptyState
import com.hearth.android.core.ui.components.HearthPageHeader
import com.hearth.android.core.ui.theme.HearthTheme
import java.io.File

@Composable
fun DownloadsScreen(
    uiState: DownloadsUiState,
    onBackClick: (() -> Unit)?,
    onItemClick: (DownloadedItem) -> Unit,
    onRetryClick: (String) -> Unit,
    onDeleteClick: (String) -> Unit,
    onClearAllClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFavoritesClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
    selectedMediaType: DownloadMediaType? = null,
    onLibraryClick: (DownloadMediaType) -> Unit = {},
    onBackFromLibrary: () -> Unit = {},
) {
    var showClearAllConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<DownloadedItem?>(null) }

    val activeItems = selectedMediaType?.let(uiState::itemsFor).orEmpty()
    val effectiveMediaType = selectedMediaType?.takeIf { activeItems.isNotEmpty() }
    val activeBytes = activeItems.sumOf { it.totalBytes.coerceAtLeast(0L) }

    Column(modifier = modifier.fillMaxSize()) {
        HearthPageHeader(
            title =
                if (effectiveMediaType != null) {
                    stringResource(effectiveMediaType.labelRes())
                } else {
                    stringResource(R.string.downloads_title)
                },
            subtitle =
                if (effectiveMediaType != null) {
                    val countLabel =
                        pluralStringResource(
                            R.plurals.library_folder_item_count,
                            activeItems.size,
                            activeItems.size,
                        )
                    if (activeBytes > 0L) {
                        "$countLabel • ${formatBytes(activeBytes)}"
                    } else {
                        countLabel
                    }
                } else if (uiState.totalBytesUsed > 0L) {
                    stringResource(
                        R.string.downloads_storage_used_format,
                        formatBytes(uiState.totalBytesUsed),
                    )
                } else {
                    null
                },
            onBackClick = if (effectiveMediaType != null) onBackFromLibrary else onBackClick,
            onProfileClick = if (effectiveMediaType != null) null else onProfileClick,
            trailingActions =
                if (effectiveMediaType == null &&
                    (uiState.items.isNotEmpty() || onFavoritesClick != null || onSearchClick != null)
                ) {
                    {
                        if (uiState.items.isNotEmpty()) {
                            TextButton(onClick = { showClearAllConfirm = true }) {
                                Text(stringResource(R.string.downloads_clear_all))
                            }
                        }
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

        if (uiState.items.isEmpty()) {
            HearthEmptyState(message = stringResource(R.string.downloads_empty))
        } else if (effectiveMediaType == null) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(uiState.libraryGroups, key = { it.mediaType.name }) { group ->
                    DownloadLibraryCard(
                        group = group,
                        onClick = { onLibraryClick(group.mediaType) },
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(activeItems, key = { it.itemId }) { item ->
                    DownloadedItemCard(
                        item = item,
                        onClick = { if (item.isCompleted) onItemClick(item) },
                        onRetryClick = { onRetryClick(item.itemId) },
                        onDeleteClick = { pendingDeleteItem = item },
                    )
                }
            }
        }
    }
    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text(stringResource(R.string.downloads_clear_all_title)) },
            text = { Text(stringResource(R.string.downloads_clear_all_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllConfirm = false
                        onClearAllClick()
                    },
                ) {
                    Text(stringResource(R.string.downloads_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text(stringResource(R.string.downloads_cancel))
                }
            },
        )
    }

    pendingDeleteItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text(stringResource(R.string.downloads_delete_title)) },
            text = { Text(stringResource(R.string.downloads_delete_message, item.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteItem = null
                        onDeleteClick(item.itemId)
                    },
                ) {
                    Text(stringResource(R.string.downloads_confirm_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text(stringResource(R.string.downloads_cancel))
                }
            },
        )
    }
}

@Composable
private fun DownloadLibraryCard(
    group: DownloadLibraryGroup,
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
                imageVector = group.mediaType.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = stringResource(group.mediaType.labelRes()),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val countLabel =
                pluralStringResource(
                    R.plurals.library_folder_item_count,
                    group.itemCount,
                    group.itemCount,
                )
            val metaText =
                if (group.totalBytes > 0L) {
                    "$countLabel • ${formatBytes(group.totalBytes)}"
                } else {
                    countLabel
                }
            Text(
                text = metaText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun DownloadMediaType.icon(): ImageVector =
    when (this) {
        DownloadMediaType.VIDEO -> Icons.Filled.Movie
        DownloadMediaType.MUSIC_TRACK -> Icons.Filled.MusicNote
        DownloadMediaType.BOOK -> Icons.AutoMirrored.Filled.MenuBook
    }

private fun DownloadMediaType.labelRes(): Int =
    when (this) {
        DownloadMediaType.VIDEO -> R.string.downloads_section_videos
        DownloadMediaType.MUSIC_TRACK -> R.string.downloads_section_music
        DownloadMediaType.BOOK -> R.string.downloads_section_books
    }

@Composable
private fun DownloadedItemCard(
    item: DownloadedItem,
    onClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val artworkModel =
        remember(item.localArtworkPath, item.remoteArtworkUrl) {
            item.localArtworkPath?.let { path ->
                val f = File(path)
                if (f.exists()) f.toFileUriString() else null
            } ?: item.remoteArtworkUrl
        }
    val artworkType =
        when (item.mediaType) {
            DownloadMediaType.VIDEO -> MediaItemType.MOVIE
            DownloadMediaType.MUSIC_TRACK -> MediaItemType.ALBUM
            DownloadMediaType.BOOK -> MediaItemType.BOOK
        }
    val episodeCode = formatEpisodeCode(item.seasonNumber, item.episodeNumber)
    val displayTitle =
        if (!item.seriesTitle.isNullOrBlank()) {
            "${item.seriesTitle} — ${episodeCode ?: item.title}"
        } else {
            item.title
        }

    Card(
        onClick = onClick,
        enabled = item.isCompleted,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HearthArtworkImage(
                imageUrl = artworkModel,
                contentDescription = item.title,
                itemType = artworkType,
                modifier = Modifier.size(56.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val statusOrMeta =
                    when (item.status) {
                        DownloadStatus.QUEUED -> stringResource(R.string.downloads_status_queued)
                        DownloadStatus.DOWNLOADING -> stringResource(R.string.downloads_status_downloading)
                        DownloadStatus.PAUSED -> stringResource(R.string.downloads_status_paused)
                        DownloadStatus.FAILED -> item.errorMessage ?: stringResource(R.string.downloads_status_failed)
                        DownloadStatus.COMPLETED ->
                            listOfNotNull(
                                item.subtitle?.takeIf { it != episodeCode },
                                item.totalBytes.takeIf { it > 0L }?.let(::formatBytes),
                            ).joinToString(" • ")
                    }
                if (statusOrMeta.isNotBlank()) {
                    Text(
                        text = statusOrMeta,
                        style = MaterialTheme.typography.bodySmall,
                        color =
                            if (item.status == DownloadStatus.FAILED) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED) {
                    val progress = item.progressFraction
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            if (item.status == DownloadStatus.FAILED) {
                IconButton(onClick = onRetryClick) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = stringResource(R.string.detail_download_retry),
                    )
                }
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.detail_download_delete),
                )
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> "%.1f GB".format(bytes / gb)
        bytes >= mb -> "%.1f MB".format(bytes / mb)
        bytes >= kb -> "%.0f KB".format(bytes / kb)
        else -> "$bytes B"
    }
}

@Preview(showBackground = true)
@Composable
private fun DownloadsScreenPreview() {
    HearthTheme {
        Surface {
            DownloadsScreen(
                uiState =
                    DownloadsUiState(
                        items =
                            listOf(
                                DownloadedItem(
                                    itemId = "1",
                                    mediaType = DownloadMediaType.VIDEO,
                                    title = "Spirited Away",
                                    subtitle = "2001",
                                    remoteUrl = "",
                                    localFilePath = "/tmp/1.bin",
                                    totalBytes = 1_500_000_000L,
                                    status = DownloadStatus.COMPLETED,
                                ),
                                DownloadedItem(
                                    itemId = "2",
                                    mediaType = DownloadMediaType.BOOK,
                                    title = "Dune",
                                    subtitle = "Frank Herbert",
                                    remoteUrl = "",
                                    localFilePath = "/tmp/2.epub",
                                    totalBytes = 4_200_000L,
                                    status = DownloadStatus.COMPLETED,
                                ),
                            ),
                        totalBytesUsed = 1_504_200_000L,
                    ),
                onBackClick = {},
                onItemClick = {},
                onRetryClick = {},
                onDeleteClick = {},
                onClearAllClick = {},
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DownloadsScreenLibraryDetailPreview() {
    HearthTheme {
        Surface {
            DownloadsScreen(
                uiState =
                    DownloadsUiState(
                        items =
                            listOf(
                                DownloadedItem(
                                    itemId = "1",
                                    mediaType = DownloadMediaType.VIDEO,
                                    title = "Spirited Away",
                                    subtitle = "2001",
                                    remoteUrl = "",
                                    localFilePath = "/tmp/1.bin",
                                    totalBytes = 1_500_000_000L,
                                    status = DownloadStatus.COMPLETED,
                                ),
                            ),
                        totalBytesUsed = 1_500_000_000L,
                    ),
                onBackClick = {},
                onItemClick = {},
                onRetryClick = {},
                onDeleteClick = {},
                onClearAllClick = {},
                selectedMediaType = DownloadMediaType.VIDEO,
            )
        }
    }
}
