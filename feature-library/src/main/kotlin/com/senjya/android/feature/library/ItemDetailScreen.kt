package com.senjya.android.feature.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicatorDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.senjya.android.core.model.formatMediaDisplayTitle
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.components.SenjyaErrorState
import com.senjya.android.core.ui.components.SenjyaLoadingState
import com.senjya.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.senjya.android.core.ui.focus.ProvidePaddedHorizontalBringIntoView
import com.senjya.android.core.ui.resolve
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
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
                                        ProvidePaddedHorizontalBringIntoView {
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                items(detail.seasons, key = { it.id }) { season ->
                                                    FilterChip(
                                                        selected = season.id == uiState.selectedSeasonId,
                                                        onClick = { onSeasonSelected(season.id) },
                                                        label = { Text(season.title) },
                                                    )
                                                }
                                            }
                                        }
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

@Composable
private fun MovieHeroHeader(
    detail: MediaDetail.Movie,
    onPlayClick: (() -> Unit)? = null,
    onPlayFromStartClick: (() -> Unit)? = null,
    hasOngoingProgress: Boolean = false,
    downloadStatus: DownloadStatus? = null,
    downloadProgress: Float? = null,
    isEnqueuingDownload: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onToggleWatched: (() -> Unit)? = null,
    onDownloadClick: (() -> Unit)? = null,
    onDeleteDownloadClick: ((String) -> Unit)? = null,
    onRetryDownloadClick: ((String) -> Unit)? = null,
) {
    val bgColor = MaterialTheme.colorScheme.background
    val heroImageUrl = detail.backdropUrl ?: detail.posterUrl
    val itemType = if (detail.seriesId != null || detail.episodeCode != null) MediaItemType.EPISODE else MediaItemType.MOVIE
    val seriesTitle = detail.seriesTitle?.takeIf { it.isNotBlank() }
    val seasonNumber = detail.seasonNumber
    val episodeNumber = detail.episodeNumber
    val episodeLabel =
        when {
            seasonNumber != null && episodeNumber != null ->
                stringResource(R.string.detail_season_episode_format, seasonNumber, episodeNumber)
            episodeNumber != null ->
                stringResource(R.string.detail_episode_number_format, episodeNumber)
            else -> null
        }
    val meta =
        listOfNotNull(
            detail.year?.toString(),
            detail.contentRating?.takeIf { it.isNotBlank() },
            detail.runtimeSeconds?.let { "${it / 60} min" },
        ).joinToString(" • ")

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWideLayout = maxWidth >= 600.dp
        val heroMinHeight = if (isWideLayout) 280.dp else 320.dp
        val topTextPadding = if (isWideLayout) 136.dp else 184.dp

        Box(modifier = Modifier.fillMaxWidth().heightIn(min = heroMinHeight)) {
            SenjyaArtworkImage(
                imageUrl = heroImageUrl,
                contentDescription = detail.title,
                itemType = itemType,
                showPlaceholderIcon = false,
                modifier = Modifier.matchParentSize(),
            )
            Box(
                modifier =
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.35f to bgColor.copy(alpha = 0.25f),
                                0.72f to bgColor.copy(alpha = 0.85f),
                                1.0f to bgColor,
                            ),
                        ),
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(
                            start = SenjyaSpacing.ScreenHorizontal,
                            end = SenjyaSpacing.ScreenHorizontal,
                            top = topTextPadding,
                            bottom = 4.dp,
                        ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (seriesTitle != null) {
                    Text(
                        text = seriesTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (episodeLabel != null) {
                    Text(
                        text = episodeLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = detail.title,
                    style = MaterialTheme.typography.headlineMedium,
                )
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DetailActionButtons(
                    detail = detail,
                    onPlayClick = onPlayClick,
                    onPlayFromStartClick = onPlayFromStartClick,
                    hasOngoingProgress = hasOngoingProgress,
                    downloadStatus = downloadStatus,
                    downloadProgress = downloadProgress,
                    isEnqueuingDownload = isEnqueuingDownload,
                    onToggleFavorite = onToggleFavorite,
                    onToggleWatched = onToggleWatched,
                    onDownloadClick = onDownloadClick,
                    onDeleteDownloadClick = onDeleteDownloadClick,
                    onRetryDownloadClick = onRetryDownloadClick,
                    stackPrimaryButton = !isWideLayout,
                )
            }
        }
    }
}

@Composable
private fun DetailHeader(
    detail: MediaDetail,
    onPlayClick: (() -> Unit)? = null,
    onPlayFromStartClick: (() -> Unit)? = null,
    hasOngoingProgress: Boolean = false,
    downloadItem: DownloadedItem? = null,
    downloadStatus: DownloadStatus? = null,
    downloadProgress: Float? = null,
    isEnqueuingDownload: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onToggleWatched: (() -> Unit)? = null,
    onDownloadClick: (() -> Unit)? = null,
    onDeleteDownloadClick: ((String) -> Unit)? = null,
    onRetryDownloadClick: ((String) -> Unit)? = null,
) {
    val imageUrl =
        when (detail) {
            is MediaDetail.Movie -> detail.posterUrl
            is MediaDetail.Series -> detail.posterUrl
            is MediaDetail.Album -> detail.posterUrl
            is MediaDetail.Book -> detail.coverUrl
        }
    val itemType =
        when (detail) {
            is MediaDetail.Movie -> MediaItemType.MOVIE
            is MediaDetail.Series -> MediaItemType.SERIES
            is MediaDetail.Album -> MediaItemType.ALBUM
            is MediaDetail.Book -> MediaItemType.BOOK
        }
    val backdropUrl =
        when (detail) {
            is MediaDetail.Movie -> detail.backdropUrl
            is MediaDetail.Series -> detail.backdropUrl
            else -> null
        }
    val aspect = if (detail is MediaDetail.Album) 1f else 2f / 3f

    Box(modifier = Modifier.fillMaxWidth()) {
        if (backdropUrl != null) {
            val bgColor = MaterialTheme.colorScheme.background
            Box(modifier = Modifier.matchParentSize()) {
                SenjyaArtworkImage(
                    imageUrl = backdropUrl,
                    contentDescription = null,
                    itemType = itemType,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors =
                                        listOf(
                                            bgColor.copy(alpha = 0.55f),
                                            bgColor.copy(alpha = 0.92f),
                                            bgColor,
                                        ),
                                ),
                            ),
                )
            }
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val showActionsBesidePoster = maxWidth >= 480.dp
            val isNarrowWidth = maxWidth < 380.dp
            val actions: @Composable () -> Unit = {
                DetailActionButtons(
                    detail = detail,
                    onPlayClick = onPlayClick,
                    onPlayFromStartClick = onPlayFromStartClick,
                    hasOngoingProgress = hasOngoingProgress,
                    downloadStatus = downloadStatus,
                    downloadProgress = downloadProgress,
                    isEnqueuingDownload = isEnqueuingDownload,
                    onToggleFavorite = onToggleFavorite,
                    onToggleWatched = onToggleWatched,
                    onDownloadClick = onDownloadClick,
                    onDeleteDownloadClick = onDeleteDownloadClick,
                    onRetryDownloadClick = onRetryDownloadClick,
                    isNarrowWidth = isNarrowWidth,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    SenjyaArtworkImage(
                        imageUrl = imageUrl,
                        contentDescription = detail.title,
                        itemType = itemType,
                        modifier =
                            Modifier
                                .width(120.dp)
                                .aspectRatio(aspect)
                                .clip(MaterialTheme.shapes.medium),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (detail as? MediaDetail.Movie)?.seriesTitle?.takeIf { it.isNotBlank() }?.let { seriesTitle ->
                            Text(
                                text = seriesTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(text = detail.title, style = MaterialTheme.typography.headlineSmall)
                        val meta =
                            when (detail) {
                                is MediaDetail.Movie ->
                                    listOfNotNull(
                                        detail.episodeCode,
                                        detail.year?.toString(),
                                        detail.contentRating,
                                        detail.runtimeSeconds?.let { "${it / 60} min" },
                                    ).joinToString(" • ")

                                is MediaDetail.Series ->
                                    listOfNotNull(
                                        detail.year?.toString(),
                                        "${detail.seasons.size} seasons",
                                    ).joinToString(" • ")

                                is MediaDetail.Album ->
                                    listOfNotNull(detail.artistName, detail.year?.toString()).joinToString(" • ")

                                is MediaDetail.Book ->
                                    listOfNotNull(
                                        detail.authorName,
                                        detail.seriesName?.takeIf { it.isNotBlank() },
                                        detail.year?.toString(),
                                        detail.pageCount?.let { "$it pages" },
                                    ).joinToString(" • ")
                            }
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (showActionsBesidePoster) {
                            actions()
                        }
                    }
                }
                if (!showActionsBesidePoster) {
                    actions()
                }
            }
        }
    }
}

@Composable
private fun DetailActionButtons(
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
private fun GenreChips(genres: List<String>) {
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
private fun HeaderDownloadButton(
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
private fun DownloadProgressContent(progressFraction: Float?) {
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
private fun EpisodeRow(
    episode: EpisodeInfo,
    downloadItem: DownloadedItem? = null,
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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

@Composable
private fun MediaStreamsCard(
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
private fun <T> TrackDropdownRow(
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
private fun MediaStreamRow(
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
private fun ItemDetailScreenPreview() {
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
