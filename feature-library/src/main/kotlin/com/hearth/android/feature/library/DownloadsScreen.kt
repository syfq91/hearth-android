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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.DownloadMediaType
import com.hearth.android.core.model.DownloadStatus
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.formatEpisodeCode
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
    onProfileClick: (() -> Unit)? = null,
) {
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var pendingDeleteItem by remember { mutableStateOf<DownloadedItem?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        HearthPageHeader(
            title = stringResource(R.string.downloads_title),
            subtitle =
                if (uiState.totalBytesUsed > 0L) {
                    stringResource(
                        R.string.downloads_storage_used_format,
                        formatBytes(uiState.totalBytesUsed),
                    )
                } else {
                    null
                },
            onBackClick = onBackClick,
            onProfileClick = onProfileClick,
            trailingActions =
                if (uiState.items.isNotEmpty()) {
                    {
                        TextButton(onClick = { showClearAllConfirm = true }) {
                            Text(stringResource(R.string.downloads_clear_all))
                        }
                    }
                } else {
                    null
                },
        )

        if (uiState.items.isEmpty()) {
            HearthEmptyState(message = stringResource(R.string.downloads_empty))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (uiState.videos.isNotEmpty()) {
                    item(key = "header_videos") {
                        Text(
                            text = stringResource(R.string.downloads_section_videos),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(uiState.videos, key = { it.itemId }) { item ->
                        DownloadedItemCard(
                            item = item,
                            onClick = { if (item.isCompleted) onItemClick(item) },
                            onRetryClick = { onRetryClick(item.itemId) },
                            onDeleteClick = { pendingDeleteItem = item },
                        )
                    }
                }
                if (uiState.musicTracks.isNotEmpty()) {
                    item(key = "header_music") {
                        Text(
                            text = stringResource(R.string.downloads_section_music),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(uiState.musicTracks, key = { it.itemId }) { item ->
                        DownloadedItemCard(
                            item = item,
                            onClick = { if (item.isCompleted) onItemClick(item) },
                            onRetryClick = { onRetryClick(item.itemId) },
                            onDeleteClick = { pendingDeleteItem = item },
                        )
                    }
                }
                if (uiState.books.isNotEmpty()) {
                    item(key = "header_books") {
                        Text(
                            text = stringResource(R.string.downloads_section_books),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    items(uiState.books, key = { it.itemId }) { item ->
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
private fun DownloadedItemCard(
    item: DownloadedItem,
    onClick: () -> Unit,
    onRetryClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val artworkModel =
        item.localArtworkPath?.let { path ->
            val f = File(path)
            if (f.exists()) {
                val raw = f.toURI().toString()
                if (raw.startsWith("file:///")) raw else raw.replaceFirst("file:/", "file:///")
            } else {
                null
            }
        } ?: item.remoteArtworkUrl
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
                            ),
                        totalBytesUsed = 1_500_000_000L,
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
