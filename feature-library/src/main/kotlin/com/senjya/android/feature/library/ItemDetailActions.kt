package com.senjya.android.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.api.displayLabel
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.DownloadStatus
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MediaStreamSummary
import com.senjya.android.core.model.PlaybackTrackSelection
import com.senjya.android.core.model.SeasonInfo
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.resolve
import com.senjya.android.core.ui.theme.SenjyaTheme
import kotlin.math.roundToInt

@Composable
internal fun DetailActionButtons(
    detail: MediaDetail,
    onPlayClick: (() -> Unit)?,
    onPlayFromStartClick: (() -> Unit)?,
    hasOngoingProgress: Boolean,
    downloadStatus: DownloadStatus?,
    downloadProgress: Float?,
    isEnqueuingDownload: Boolean,
    onToggleFavorite: (() -> Unit)?,
    onToggleWatched: (() -> Unit)?,
    onDownloadClick: (() -> Unit)?,
    onDeleteDownloadClick: ((String) -> Unit)?,
    onRetryDownloadClick: ((String) -> Unit)?,
    isNarrowWidth: Boolean = false,
    stackPrimaryButton: Boolean = false,
) {
    val showRestart = hasOngoingProgress && onPlayFromStartClick != null
    val showWatched =
        (detail is MediaDetail.Movie || detail is MediaDetail.Series || detail is MediaDetail.Book) &&
            onToggleWatched != null
    val showFavorite = onToggleFavorite != null
    val canDownloadBook =
        detail !is MediaDetail.Book ||
            detail.formats.any { it.lowercase() in listOf("epub", "cbz", "pdf") }
    val showDownload = detail !is MediaDetail.Series && onDownloadClick != null && canDownloadBook
    val actionCount =
        1 +
            (if (showRestart) 1 else 0) +
            (if (showWatched) 1 else 0) +
            (if (showFavorite) 1 else 0) +
            (if (showDownload) 1 else 0)
    val useCompactPlayButton = isNarrowWidth && actionCount >= 4

    val playIcon =
        if (detail is MediaDetail.Book) Icons.AutoMirrored.Filled.MenuBook else Icons.Filled.PlayArrow
    val playLabel =
        when {
            detail is MediaDetail.Book && hasOngoingProgress -> {
                val progressPercent = detail.progressPercent ?: 0.0
                if (progressPercent > 0.0 && progressPercent < 100.0) {
                    stringResource(R.string.detail_resume_percent_action, progressPercent)
                } else {
                    stringResource(R.string.detail_resume_action)
                }
            }

            hasOngoingProgress -> stringResource(R.string.detail_resume_action)
            detail is MediaDetail.Book -> stringResource(R.string.detail_read_action)
            else -> stringResource(R.string.detail_play_action)
        }
    val playButton: @Composable () -> Unit = {
        if (useCompactPlayButton) {
            FilledIconButton(
                onClick = { onPlayClick?.invoke() },
                enabled = onPlayClick != null,
            ) {
                Icon(
                    imageVector = playIcon,
                    contentDescription = playLabel,
                )
            }
        } else {
            Button(
                onClick = { onPlayClick?.invoke() },
                enabled = onPlayClick != null,
                modifier = if (stackPrimaryButton) Modifier.fillMaxWidth() else Modifier,
            ) {
                Icon(
                    imageVector = playIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = playLabel,
                    maxLines = 1,
                )
            }
        }
    }
    val restartButton: @Composable () -> Unit = {
        val restartAction = onPlayFromStartClick?.takeIf { showRestart }
        if (restartAction != null) {
            FilledTonalIconButton(onClick = restartAction) {
                Icon(
                    imageVector = Icons.Filled.Replay,
                    contentDescription = stringResource(R.string.detail_restart_action),
                )
            }
        }
    }
    val watchedButton: @Composable () -> Unit = {
        val watchedAction = onToggleWatched?.takeIf { showWatched }
        if (watchedAction != null) {
            val isWatched =
                when (detail) {
                    is MediaDetail.Movie -> detail.watched
                    is MediaDetail.Series -> detail.watched
                    is MediaDetail.Book -> detail.watched
                    is MediaDetail.Album -> false
                }
            FilledTonalIconButton(onClick = watchedAction) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription =
                        stringResource(
                            if (isWatched) R.string.detail_mark_unplayed else R.string.detail_mark_played,
                        ),
                    tint = if (isWatched) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
        }
    }
    val favoriteButton: @Composable () -> Unit = {
        val favoriteAction = onToggleFavorite?.takeIf { showFavorite }
        if (favoriteAction != null) {
            FilledTonalIconButton(onClick = favoriteAction) {
                Icon(
                    imageVector = if (detail.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription =
                        stringResource(
                            if (detail.isFavorite) R.string.detail_favorite_remove else R.string.detail_favorite_add,
                        ),
                    tint = if (detail.isFavorite) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
        }
    }
    val downloadButton: @Composable () -> Unit = {
        val downloadAction = onDownloadClick?.takeIf { showDownload }
        if (downloadAction != null) {
            HeaderDownloadButton(
                status = downloadStatus,
                progressFraction = downloadProgress,
                isEnqueuing = isEnqueuingDownload,
                onDownloadClick = downloadAction,
                onDeleteClick = {
                    if (detail is MediaDetail.Album) {
                        detail.tracks.forEach { track -> onDeleteDownloadClick?.invoke(track.id) }
                    } else {
                        onDeleteDownloadClick?.invoke(detail.id)
                    }
                },
                onRetryClick = {
                    if (detail is MediaDetail.Album) {
                        detail.tracks.forEach { track -> onRetryDownloadClick?.invoke(track.id) }
                    } else {
                        onRetryDownloadClick?.invoke(detail.id)
                    }
                },
            )
        }
    }

    if (stackPrimaryButton) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            playButton()
            if (showRestart || showWatched || showFavorite || showDownload) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    restartButton()
                    watchedButton()
                    favoriteButton()
                    downloadButton()
                }
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            playButton()
            restartButton()
            watchedButton()
            favoriteButton()
            downloadButton()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GenreChips(genres: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        genres.forEach { genre ->
            AssistChip(onClick = {}, label = { Text(genre) })
        }
    }
}

@Composable
internal fun HeaderDownloadButton(
    status: DownloadStatus?,
    progressFraction: Float?,
    isEnqueuing: Boolean,
    onDownloadClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onRetryClick: () -> Unit,
) {
    when {
        isEnqueuing || status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING -> {
            FilledTonalIconButton(onClick = onDeleteClick) {
                DownloadProgressContent(progressFraction = progressFraction)
            }
        }
        status == DownloadStatus.COMPLETED -> {
            FilledTonalIconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Filled.DownloadDone,
                    contentDescription = stringResource(R.string.detail_download_delete),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        status == DownloadStatus.FAILED -> {
            FilledTonalIconButton(onClick = onRetryClick) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.detail_download_retry),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        else -> {
            FilledTonalIconButton(onClick = onDownloadClick) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = stringResource(R.string.detail_download_action),
                )
            }
        }
    }
}

@Composable
internal fun DownloadProgressContent(progressFraction: Float?) {
    val contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    if (progressFraction != null) {
        val animatedProgress by
            animateFloatAsState(
                targetValue = progressFraction.coerceIn(0f, 1f),
                animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "downloadProgress",
            )
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxSize(),
                color = contentColor,
                trackColor = contentColor.copy(alpha = 0.24f),
                strokeWidth = 3.dp,
            )
            Text(
                text = "${(animatedProgress * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.fillMaxSize(),
                color = contentColor,
                trackColor = contentColor.copy(alpha = 0.24f),
                strokeWidth = 3.dp,
            )
        }
    }
}

@Composable
internal fun EpisodeRow(
    episode: EpisodeInfo,
    downloadItem: DownloadedItem? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onToggleWatched: (() -> Unit)? = null,
    onDownloadClick: (() -> Unit)? = null,
    onDeleteDownloadClick: (() -> Unit)? = null,
    onRetryDownloadClick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SenjyaArtworkImage(
                imageUrl = episode.stillUrl,
                contentDescription = episode.title,
                itemType = MediaItemType.EPISODE,
                modifier =
                    Modifier
                        .width(120.dp)
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.small),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.title}",
                    style = MaterialTheme.typography.titleSmall,
                )
                episode.overview?.let { overview ->
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onToggleFavorite != null || onToggleWatched != null || onDownloadClick != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onToggleFavorite != null) {
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (episode.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription =
                                    stringResource(
                                        if (episode.isFavorite) R.string.detail_favorite_remove else R.string.detail_favorite_add,
                                    ),
                                tint = if (episode.isFavorite) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                            )
                        }
                    }
                    if (onToggleWatched != null) {
                        IconButton(onClick = onToggleWatched) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription =
                                    stringResource(
                                        if (episode.watched) R.string.detail_mark_unplayed else R.string.detail_mark_played,
                                    ),
                                tint = if (episode.watched) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                            )
                        }
                    }
                    if (onDownloadClick != null) {
                        when (downloadItem?.status) {
                            DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING -> {
                                FilledTonalIconButton(onClick = { onDeleteDownloadClick?.invoke() }) {
                                    DownloadProgressContent(progressFraction = downloadItem.progressFraction)
                                }
                            }
                            DownloadStatus.COMPLETED -> {
                                IconButton(onClick = { onDeleteDownloadClick?.invoke() }) {
                                    Icon(
                                        imageVector = Icons.Filled.DownloadDone,
                                        contentDescription = stringResource(R.string.detail_download_delete),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            DownloadStatus.FAILED -> {
                                IconButton(onClick = { onRetryDownloadClick?.invoke() }) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.detail_download_retry),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            else -> {
                                IconButton(onClick = onDownloadClick) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = stringResource(R.string.detail_download_action),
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

@Composable
internal fun MediaStreamsCard(
    streams: MediaStreamSummary,
    trackSelection: PlaybackTrackSelection = PlaybackTrackSelection(),
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
) {
    val resources = LocalResources.current
    Surface(
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (streams.video.isNotEmpty()) {
                MediaStreamRow(
                    label = stringResource(R.string.detail_stream_video),
                    values = streams.video,
                )
            }
            if (streams.audioTracks.size > 1 && onSelectAudioTrack != null) {
                val selectedAudio =
                    streams.audioTracks.firstOrNull { it.index == trackSelection.audioTrackIndex }
                        ?: streams.audioTracks.firstOrNull { it.isDefault }
                        ?: streams.audioTracks.first()
                TrackDropdownRow(
                    label = stringResource(R.string.detail_stream_audio),
                    selectedLabel = selectedAudio.displayLabel().resolve(resources),
                    options = streams.audioTracks.map { it to it.displayLabel().resolve(resources) },
                    onOptionSelected = { track -> onSelectAudioTrack(track) },
                )
            } else if (streams.audio.isNotEmpty()) {
                MediaStreamRow(
                    label = stringResource(R.string.detail_stream_audio),
                    values = streams.audio,
                )
            }
            if (streams.subtitleTracks.size > 1 && onSelectSubtitleTrack != null) {
                val offLabel = stringResource(R.string.detail_subtitles_off)
                val selectedSubLabel =
                    when {
                        trackSelection.subtitlesDisabled -> offLabel
                        trackSelection.subtitleTrackId != null ->
                            streams.subtitleTracks
                                .firstOrNull { it.id == trackSelection.subtitleTrackId }
                                ?.displayLabel()
                                ?.resolve(resources)
                                ?: offLabel
                        else ->
                            streams.subtitleTracks
                                .firstOrNull { it.isDefault }
                                ?.displayLabel()
                                ?.resolve(resources)
                                ?: offLabel
                    }
                val options: List<Pair<SubtitleTrackOption?, String>> =
                    listOf(null to offLabel) + streams.subtitleTracks.map { it to it.displayLabel().resolve(resources) }
                TrackDropdownRow(
                    label = stringResource(R.string.detail_stream_subtitles),
                    selectedLabel = selectedSubLabel,
                    options = options,
                    onOptionSelected = { track -> onSelectSubtitleTrack(track) },
                )
            } else if (streams.subtitles.isNotEmpty()) {
                MediaStreamRow(
                    label = stringResource(R.string.detail_stream_subtitles),
                    values = streams.subtitles,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> TrackDropdownRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onOptionSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(80.dp),
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.weight(1f),
        ) {
            OutlinedTextField(
                value = selectedLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                options.forEach { (value, optionLabel) ->
                    DropdownMenuItem(
                        text = { Text(text = optionLabel) },
                        onClick = {
                            onOptionSelected(value)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun MediaStreamRow(
    label: String,
    values: List<String>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(80.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            values.forEach { value ->
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
internal fun ItemDetailScreenPreview() {
    SenjyaTheme {
        Surface {
            ItemDetailScreen(
                uiState =
                    ItemDetailUiState(
                        detail =
                            MediaDetail.Series(
                                id = "1",
                                title = "Frieren: Beyond Journey's End",
                                year = 2023,
                                overview = "An elven mage reflects on mortality and companionship.",
                                genres = listOf("Adventure", "Fantasy"),
                                seasons = listOf(SeasonInfo("s1", 1, "Season 1", 28)),
                            ),
                        selectedSeasonId = "s1",
                        episodes =
                            listOf(
                                EpisodeInfo("e1", 1, "The Journey's End", "The party returns."),
                            ),
                    ),
                onBackClick = {},
                onSeasonSelected = {},
                onRetryClick = {},
            )
        }
    }
}
