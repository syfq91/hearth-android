package com.senjya.android.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.SeasonInfo
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.formatMediaDisplayTitle
import com.senjya.android.core.ui.components.SenjyaErrorState
import com.senjya.android.core.ui.components.SenjyaLoadingState
import com.senjya.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.senjya.android.core.ui.theme.SenjyaSpacing

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    uiState: ItemDetailUiState,
    onBackClick: () -> Unit,
    onSeasonSelected: (String) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRetryEpisodesClick: () -> Unit = {},
    onToggleFavorite: (() -> Unit)? = null,
    onToggleWatched: (() -> Unit)? = null,
    onToggleEpisodeFavorite: ((EpisodeInfo) -> Unit)? = null,
    onToggleEpisodeWatched: ((EpisodeInfo) -> Unit)? = null,
    onPlayClick: ((itemId: String, title: String) -> Unit)? = null,
    onPlayFromStartClick: ((itemId: String, title: String) -> Unit)? = null,
    onPlayAlbum: ((albumId: String, startTrackId: String?) -> Unit)? = null,
    onReadBook: ((bookId: String, title: String, formats: List<String>) -> Unit)? = null,
    onDownloadClick: (() -> Unit)? = null,
    onDownloadEpisodeClick: ((EpisodeInfo) -> Unit)? = null,
    onDeleteDownloadClick: ((itemId: String) -> Unit)? = null,
    onRetryDownloadClick: ((itemId: String) -> Unit)? = null,
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
) {
    val movieDetail = uiState.detail as? MediaDetail.Movie
    if (movieDetail != null) {
        val displayTitle =
            formatMediaDisplayTitle(
                movieDetail.title,
                movieDetail.seriesTitle,
                movieDetail.seasonNumber,
                movieDetail.episodeNumber,
            )
        Box(modifier = modifier.fillMaxSize()) {
            ProvideCenterRowBringIntoView {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        MovieHeroHeader(
                            detail = movieDetail,
                            hasOngoingProgress = uiState.hasOngoingProgress,
                            downloadStatus = uiState.effectiveDownloadStatus,
                            downloadProgress = uiState.effectiveDownloadProgress,
                            isEnqueuingDownload = uiState.isEnqueuingDownload,
                            onToggleFavorite = onToggleFavorite,
                            onToggleWatched = onToggleWatched,
                            onDownloadClick = onDownloadClick,
                            onDeleteDownloadClick = onDeleteDownloadClick,
                            onRetryDownloadClick = onRetryDownloadClick,
                            onPlayFromStartClick = onPlayFromStartClick?.let { cb -> { cb(movieDetail.id, displayTitle) } },
                            onPlayClick = onPlayClick?.let { cb -> { cb(movieDetail.id, displayTitle) } },
                        )
                    }

                    uiState.downloadErrorMessage?.let { message ->
                        item {
                            Text(
                                text = stringResource(R.string.detail_download_error_format, message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = SenjyaSpacing.ScreenHorizontal),
                            )
                        }
                    }

                    if (movieDetail.genres.isNotEmpty()) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = SenjyaSpacing.ScreenHorizontal)) {
                                GenreChips(movieDetail.genres)
                            }
                        }
                    }
                    movieDetail.overview?.let { overview ->
                        item {
                            Text(
                                text = overview,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = SenjyaSpacing.ScreenHorizontal),
                            )
                        }
                    }
                    if (!movieDetail.mediaStreams.isEmpty) {
                        item {
                            Box(modifier = Modifier.padding(horizontal = SenjyaSpacing.ScreenHorizontal)) {
                                MediaStreamsCard(
                                    streams = movieDetail.mediaStreams,
                                    trackSelection = uiState.trackSelection,
                                    onSelectAudioTrack = onSelectAudioTrack,
                                    onSelectSubtitleTrack = onSelectSubtitleTrack,
                                )
                            }
                        }
                    }
                    if (movieDetail.cast.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = SenjyaSpacing.ScreenHorizontal),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.detail_cast_heading),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = movieDetail.cast.joinToString(", "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onBackClick,
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .background(Color.Black.copy(alpha = 0.45f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.library_items_back),
                    tint = Color.White,
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.library_items_back),
                )
            }
        }

        when {
            uiState.isLoading && uiState.detail == null -> SenjyaLoadingState()

            uiState.errorMessage != null && uiState.detail == null -> {
                SenjyaErrorState(
                    message = stringResource(R.string.detail_error_format, uiState.errorMessage),
                    onRetryClick = onRetryClick,
                )
            }

            uiState.detail != null -> {
                val detail = uiState.detail
                ProvideCenterRowBringIntoView {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item {
                            DetailHeader(
                                detail = detail,
                                hasOngoingProgress = uiState.hasOngoingProgress,
                                downloadItem = uiState.downloadItem,
                                downloadStatus = uiState.effectiveDownloadStatus,
                                downloadProgress = uiState.effectiveDownloadProgress,
                                isEnqueuingDownload = uiState.isEnqueuingDownload,
                                onToggleFavorite = onToggleFavorite,
                                onToggleWatched = onToggleWatched,
                                onDownloadClick = onDownloadClick,
                                onDeleteDownloadClick = onDeleteDownloadClick,
                                onRetryDownloadClick = onRetryDownloadClick,
                                onPlayFromStartClick =
                                    when (detail) {
                                        is MediaDetail.Movie ->
                                            onPlayFromStartClick?.let { cb ->
                                                {
                                                    cb(
                                                        detail.id,
                                                        formatMediaDisplayTitle(
                                                            detail.title,
                                                            detail.seriesTitle,
                                                            detail.seasonNumber,
                                                            detail.episodeNumber,
                                                        ),
                                                    )
                                                }
                                            }
                                        is MediaDetail.Series ->
                                            onPlayFromStartClick?.let { cb ->
                                                uiState.episodes.firstOrNull()?.let { ep ->
                                                    { cb(ep.id, "${detail.title} - E${ep.episodeNumber} ${ep.title}") }
                                                }
                                            }
                                        else -> null
                                    },
                                onPlayClick =
                                    when (detail) {
                                        is MediaDetail.Movie ->
                                            onPlayClick?.let { cb ->
                                                {
                                                    cb(
                                                        detail.id,
                                                        formatMediaDisplayTitle(
                                                            detail.title,
                                                            detail.seriesTitle,
                                                            detail.seasonNumber,
                                                            detail.episodeNumber,
                                                        ),
                                                    )
                                                }
                                            }
                                        is MediaDetail.Series ->
                                            onPlayClick?.let { cb ->
                                                uiState.episodes.firstOrNull()?.let { ep ->
                                                    { cb(ep.id, "${detail.title} - E${ep.episodeNumber} ${ep.title}") }
                                                }
                                            }
                                        is MediaDetail.Album ->
                                            onPlayAlbum?.let { albumCallback ->
                                                ({ albumCallback(detail.id, detail.tracks.firstOrNull()?.id) })
                                            }
                                        is MediaDetail.Book ->
                                            onReadBook?.let { readCallback ->
                                                ({ readCallback(detail.id, detail.title, detail.formats) })
                                            }
                                    },
                            )
                        }

                        uiState.downloadErrorMessage?.let { message ->
                            item {
                                Text(
                                    text = stringResource(R.string.detail_download_error_format, message),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }

                        when (detail) {
                            is MediaDetail.Movie -> {
                                if (detail.genres.isNotEmpty()) {
                                    item { GenreChips(detail.genres) }
                                }
                                detail.overview?.let { overview ->
                                    item { Text(text = overview, style = MaterialTheme.typography.bodyMedium) }
                                }
                                if (!detail.mediaStreams.isEmpty) {
                                    item {
                                        MediaStreamsCard(
                                            streams = detail.mediaStreams,
                                            trackSelection = uiState.trackSelection,
                                            onSelectAudioTrack = onSelectAudioTrack,
                                            onSelectSubtitleTrack = onSelectSubtitleTrack,
                                        )
                                    }
                                }
                                if (detail.cast.isNotEmpty()) {
                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = stringResource(R.string.detail_cast_heading),
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            Text(
                                                text = detail.cast.joinToString(", "),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            is MediaDetail.Series -> {
                                if (detail.genres.isNotEmpty()) {
                                    item { GenreChips(detail.genres) }
                                }
                                detail.overview?.let { overview ->
                                    item { Text(text = overview, style = MaterialTheme.typography.bodyMedium) }
                                }
                                if (detail.seasons.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = stringResource(R.string.detail_seasons_heading),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        SeasonDropdown(
                                            seasons = detail.seasons,
                                            selectedSeasonId = uiState.selectedSeasonId,
                                            onSeasonSelected = onSeasonSelected,
                                        )
                                    }
                                    item {
                                        Text(
                                            text = stringResource(R.string.detail_episodes_heading),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                    }
                                    if (uiState.isLoadingEpisodes) {
                                        item {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                CircularProgressIndicator()
                                            }
                                        }
                                    } else if (uiState.episodesErrorMessage != null) {
                                        item {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text =
                                                        stringResource(
                                                            R.string.detail_episodes_error_format,
                                                            uiState.episodesErrorMessage,
                                                        ),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                                TextButton(onClick = onRetryEpisodesClick) {
                                                    Text(stringResource(R.string.libraries_retry))
                                                }
                                            }
                                        }
                                    } else {
                                        items(uiState.episodes, key = { it.id }) { episode ->
                                            EpisodeRow(
                                                episode = episode,
                                                downloadItem = uiState.downloadsByItemId[episode.id],
                                                onToggleFavorite = onToggleEpisodeFavorite?.let { cb -> ({ cb(episode) }) },
                                                onToggleWatched = onToggleEpisodeWatched?.let { cb -> ({ cb(episode) }) },
                                                onDownloadClick = onDownloadEpisodeClick?.let { cb -> ({ cb(episode) }) },
                                                onDeleteDownloadClick = onDeleteDownloadClick?.let { cb -> ({ cb(episode.id) }) },
                                                onRetryDownloadClick = onRetryDownloadClick?.let { cb -> ({ cb(episode.id) }) },
                                                onClick =
                                                    onPlayClick?.let { callback ->
                                                        {
                                                            callback(
                                                                episode.id,
                                                                "${detail.title} - E${episode.episodeNumber} ${episode.title}",
                                                            )
                                                        }
                                                    },
                                            )
                                        }
                                    }
                                }
                            }

                            is MediaDetail.Album -> {
                                if (detail.genres.isNotEmpty()) {
                                    item { GenreChips(detail.genres) }
                                }
                                item {
                                    Text(
                                        text = stringResource(R.string.detail_tracks_heading),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                }
                                item {
                                    val discs = detail.tracks.mapNotNull { it.discNumber }.distinct()
                                    val showDiscHeaders = discs.size > 1
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        var lastDisc: Int? = null
                                        detail.tracks.forEach { track ->
                                            val discNumber = track.discNumber
                                            if (showDiscHeaders && discNumber != null && discNumber != lastDisc) {
                                                lastDisc = discNumber
                                                Text(
                                                    text = stringResource(R.string.detail_disc_heading, discNumber),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                                )
                                            }
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .clickable(
                                                            enabled = onPlayAlbum != null,
                                                            role = Role.Button,
                                                        ) {
                                                            onPlayAlbum?.invoke(detail.id, track.id)
                                                        }.padding(vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${track.trackNumber}. ${track.title}",
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                track.durationSeconds?.let { sec ->
                                                    Text(
                                                        text = "%d:%02d".format(sec / 60, sec % 60),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            is MediaDetail.Book -> {
                                detail.overview?.let { overview ->
                                    item { Text(text = overview, style = MaterialTheme.typography.bodyMedium) }
                                }
                                if (detail.formats.isNotEmpty()) {
                                    item {
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.detail_formats_format,
                                                    detail.formats.joinToString(", ").uppercase(),
                                                ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeasonDropdown(
    seasons: List<SeasonInfo>,
    selectedSeasonId: String?,
    onSeasonSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedSeason = seasons.firstOrNull { it.id == selectedSeasonId } ?: seasons.first()
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = selectedSeason.title,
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
            seasons.forEach { season ->
                DropdownMenuItem(
                    text = { Text(text = season.title) },
                    onClick = {
                        onSeasonSelected(season.id)
                        expanded = false
                    },
                )
            }
        }
    }
}
