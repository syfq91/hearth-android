package com.hearth.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.OutlinedIconButton
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.hearth.android.core.model.AudioTrackOption
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.MediaStreamSummary
import com.hearth.android.core.model.PlaybackTrackSelection
import com.hearth.android.core.model.SubtitleTrackOption
import com.hearth.android.core.model.displayLabel
import com.hearth.android.core.model.formatMediaDisplayTitle
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.feature.library.ItemDetailUiState
import com.hearth.android.feature.library.R as LibraryR

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvItemDetailScreen(
    uiState: ItemDetailUiState,
    onBackClick: () -> Unit,
    onSeasonSelected: (String) -> Unit,
    onRetryClick: () -> Unit,
    onRetryEpisodesClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    onToggleFavorite: (() -> Unit)? = null,
    onToggleWatched: (() -> Unit)? = null,
    onPlayClick: ((itemId: String, title: String) -> Unit)? = null,
    onPlayFromStartClick: ((itemId: String, title: String) -> Unit)? = null,
    onPlayAlbum: ((albumId: String, startTrackId: String?) -> Unit)? = null,
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
) {
    BackHandler(onBack = onBackClick)
    val primaryActionRequester = remember { FocusRequester() }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (keyEvent.key) {
                        Key.ButtonB -> {
                            onBackClick()
                            true
                        }
                        Key.ButtonX -> {
                            val detail = uiState.detail
                            if (detail != null && onToggleFavorite != null && detail !is MediaDetail.Book) {
                                onToggleFavorite()
                                true
                            } else {
                                false
                            }
                        }
                        Key.ButtonStart -> {
                            when (val detail = uiState.detail) {
                                is MediaDetail.Movie ->
                                    if (onPlayClick != null) {
                                        onPlayClick(
                                            detail.id,
                                            formatMediaDisplayTitle(
                                                detail.title,
                                                detail.seriesTitle,
                                                detail.seasonNumber,
                                                detail.episodeNumber,
                                            ),
                                        )
                                        true
                                    } else {
                                        false
                                    }
                                is MediaDetail.Series -> {
                                    val ep = uiState.episodes.firstOrNull()
                                    if (ep != null && onPlayClick != null) {
                                        onPlayClick(ep.id, "${detail.title} - E${ep.episodeNumber} ${ep.title}")
                                        true
                                    } else {
                                        false
                                    }
                                }
                                is MediaDetail.Album ->
                                    if (onPlayAlbum != null) {
                                        onPlayAlbum(detail.id, detail.tracks.firstOrNull()?.id)
                                        true
                                    } else {
                                        false
                                    }
                                else -> false
                            }
                        }
                        else -> false
                    }
                },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            uiState.isLoading && uiState.detail == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }

            uiState.errorMessage != null && uiState.detail == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(LibraryR.string.detail_error_format, uiState.errorMessage.orEmpty()),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetryClick) {
                            Text(stringResource(LibraryR.string.libraries_retry))
                        }
                    }
                }
            }

            else -> {
                val detail = uiState.detail ?: return@Column
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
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
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (backdropUrl != null) {
                                val bgColor = MaterialTheme.colorScheme.background
                                Box(modifier = Modifier.matchParentSize()) {
                                    HearthArtworkImage(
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
                                                                bgColor.copy(alpha = 0.90f),
                                                                bgColor,
                                                            ),
                                                    ),
                                                ),
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            ) {
                                HearthArtworkImage(
                                    imageUrl = imageUrl,
                                    contentDescription = detail.title,
                                    itemType = itemType,
                                    modifier =
                                        Modifier
                                            .width(160.dp)
                                            .aspectRatio(if (detail is MediaDetail.Album) 1f else 2f / 3f)
                                            .clip(MaterialTheme.shapes.medium),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    (detail as? MediaDetail.Movie)?.seriesTitle?.takeIf { it.isNotBlank() }?.let { seriesTitle ->
                                        Text(
                                            text = seriesTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(text = detail.title, style = MaterialTheme.typography.headlineLarge)
                                    val meta =
                                        when (detail) {
                                            is MediaDetail.Movie ->
                                                listOfNotNull(
                                                    detail.episodeCode,
                                                    detail.year?.toString(),
                                                    detail.contentRating?.takeIf { it.isNotBlank() },
                                                    detail.rating?.let { "★ %.1f".format(it) },
                                                    detail.runtimeSeconds?.let { "${it / 60}m" },
                                                    detail.genres
                                                        .take(3)
                                                        .joinToString(", ")
                                                        .takeIf { it.isNotBlank() },
                                                ).joinToString(" • ")
                                            is MediaDetail.Series ->
                                                listOfNotNull(
                                                    detail.year?.toString(),
                                                    "${detail.seasons.size} seasons",
                                                    detail.genres
                                                        .take(3)
                                                        .joinToString(", ")
                                                        .takeIf { it.isNotBlank() },
                                                ).joinToString(" • ")
                                            is MediaDetail.Album ->
                                                listOfNotNull(detail.artistName, detail.year?.toString()).joinToString(" • ")
                                            is MediaDetail.Book ->
                                                listOfNotNull(
                                                    detail.authorName,
                                                    detail.seriesName?.takeIf { it.isNotBlank() },
                                                    detail.year?.toString(),
                                                ).joinToString(" • ")
                                        }
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    val overview =
                                        when (detail) {
                                            is MediaDetail.Movie -> detail.overview
                                            is MediaDetail.Series -> detail.overview
                                            is MediaDetail.Album -> null
                                            is MediaDetail.Book -> detail.overview
                                        }
                                    overview?.let {
                                        Text(text = it, style = MaterialTheme.typography.bodyLarge)
                                    }
                                    val hasOngoingProgress =
                                        when (detail) {
                                            is MediaDetail.Movie -> detail.positionMs > 0L
                                            is MediaDetail.Series -> (uiState.episodes.firstOrNull()?.positionMs ?: 0L) > 0L
                                            else -> false
                                        }
                                    val hasPlayAction =
                                        when (detail) {
                                            is MediaDetail.Movie -> onPlayClick != null
                                            is MediaDetail.Series -> onPlayClick != null && uiState.episodes.isNotEmpty()
                                            is MediaDetail.Album -> onPlayAlbum != null
                                            is MediaDetail.Book -> false
                                        }
                                    val hasWatchedAction =
                                        onToggleWatched != null && (detail is MediaDetail.Movie || detail is MediaDetail.Series)
                                    val hasFavoriteAction = onToggleFavorite != null && detail !is MediaDetail.Book
                                    if (hasPlayAction || hasWatchedAction || hasFavoriteAction) {
                                        // For a series the primary action only exists once
                                        // episodes load, so re-run the request when they arrive.
                                        LaunchedEffect(detail.id, uiState.episodes.firstOrNull()?.id) {
                                            runCatching { primaryActionRequester.requestFocus() }
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val primaryLabel =
                                                stringResource(
                                                    if (hasOngoingProgress) {
                                                        LibraryR.string.detail_resume_action
                                                    } else {
                                                        LibraryR.string.detail_play_action
                                                    },
                                                )
                                            when (detail) {
                                                is MediaDetail.Movie -> {
                                                    val displayTitle =
                                                        formatMediaDisplayTitle(
                                                            detail.title,
                                                            detail.seriesTitle,
                                                            detail.seasonNumber,
                                                            detail.episodeNumber,
                                                        )
                                                    if (onPlayClick != null) {
                                                        Button(
                                                            onClick = { onPlayClick(detail.id, displayTitle) },
                                                            modifier = Modifier.focusRequester(primaryActionRequester),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.PlayArrow,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(primaryLabel)
                                                        }
                                                    }
                                                    if (hasOngoingProgress && onPlayFromStartClick != null) {
                                                        OutlinedIconButton(
                                                            onClick = { onPlayFromStartClick(detail.id, displayTitle) },
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Replay,
                                                                contentDescription =
                                                                    stringResource(LibraryR.string.detail_restart_action),
                                                            )
                                                        }
                                                    }
                                                }
                                                is MediaDetail.Series -> {
                                                    uiState.episodes.firstOrNull()?.let { ep ->
                                                        val epTitle = "${detail.title} - E${ep.episodeNumber} ${ep.title}"
                                                        if (onPlayClick != null) {
                                                            Button(
                                                                onClick = { onPlayClick(ep.id, epTitle) },
                                                                modifier = Modifier.focusRequester(primaryActionRequester),
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.PlayArrow,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(18.dp),
                                                                )
                                                                Spacer(modifier = Modifier.width(6.dp))
                                                                Text(primaryLabel)
                                                            }
                                                        }
                                                        if (hasOngoingProgress && onPlayFromStartClick != null) {
                                                            OutlinedIconButton(
                                                                onClick = { onPlayFromStartClick(ep.id, epTitle) },
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Replay,
                                                                    contentDescription =
                                                                        stringResource(LibraryR.string.detail_restart_action),
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                is MediaDetail.Album -> {
                                                    if (onPlayAlbum != null) {
                                                        Button(
                                                            onClick = { onPlayAlbum(detail.id, detail.tracks.firstOrNull()?.id) },
                                                            modifier = Modifier.focusRequester(primaryActionRequester),
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.PlayArrow,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                            )
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Text(stringResource(LibraryR.string.detail_play_action))
                                                        }
                                                    }
                                                }
                                                is MediaDetail.Book -> Unit
                                            }
                                            if (hasWatchedAction) {
                                                val isWatched =
                                                    (detail is MediaDetail.Movie && detail.watched) ||
                                                        (detail is MediaDetail.Series && detail.watched)
                                                OutlinedIconButton(onClick = { onToggleWatched() }) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription =
                                                            stringResource(
                                                                if (isWatched) {
                                                                    LibraryR.string.detail_mark_unplayed
                                                                } else {
                                                                    LibraryR.string.detail_mark_played
                                                                },
                                                            ),
                                                        tint =
                                                            if (isWatched) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                LocalContentColor.current
                                                            },
                                                    )
                                                }
                                            }
                                            if (hasFavoriteAction) {
                                                OutlinedIconButton(onClick = { onToggleFavorite() }) {
                                                    Icon(
                                                        imageVector =
                                                            if (detail.isFavorite) {
                                                                Icons.Filled.Favorite
                                                            } else {
                                                                Icons.Filled.FavoriteBorder
                                                            },
                                                        contentDescription =
                                                            stringResource(
                                                                if (detail.isFavorite) {
                                                                    LibraryR.string.detail_favorite_remove
                                                                } else {
                                                                    LibraryR.string.detail_favorite_add
                                                                },
                                                            ),
                                                        tint =
                                                            if (detail.isFavorite) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                LocalContentColor.current
                                                            },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (detail is MediaDetail.Movie && !detail.mediaStreams.isEmpty) {
                        item {
                            TvMediaStreamsCard(
                                streams = detail.mediaStreams,
                                trackSelection = uiState.trackSelection,
                                onSelectAudioTrack = onSelectAudioTrack,
                                onSelectSubtitleTrack = onSelectSubtitleTrack,
                            )
                        }
                    }

                    val cast =
                        when (detail) {
                            is MediaDetail.Movie -> detail.cast
                            is MediaDetail.Series -> detail.cast
                            else -> emptyList()
                        }
                    if (cast.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = stringResource(LibraryR.string.detail_cast_heading),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = cast.joinToString(", "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (detail is MediaDetail.Series && detail.seasons.isNotEmpty()) {
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(detail.seasons, key = { it.id }) { season ->
                                    FilterChip(
                                        selected = season.id == uiState.selectedSeasonId,
                                        onClick = { onSeasonSelected(season.id) },
                                    ) {
                                        Text(season.title)
                                    }
                                }
                            }
                        }
                        val episodesError = uiState.episodesErrorMessage
                        if (episodesError != null && !uiState.isLoadingEpisodes) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text =
                                            stringResource(
                                                LibraryR.string.detail_episodes_error_format,
                                                episodesError,
                                            ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    Button(onClick = onRetryEpisodesClick) {
                                        Text(stringResource(LibraryR.string.libraries_retry))
                                    }
                                }
                            }
                        }
                        items(uiState.episodes, key = { it.id }) { ep ->
                            val epProgress =
                                ep.runtimeSeconds
                                    ?.takeIf { it > 0 && ep.positionMs > 0L }
                                    ?.let { (ep.positionMs.toFloat() / (it * 1000f)).coerceIn(0f, 1f) }
                            androidx.tv.material3.Card(
                                onClick = {
                                    onPlayClick?.invoke(ep.id, "${detail.title} - E${ep.episodeNumber} ${ep.title}")
                                },
                                scale = CardDefaults.scale(focusedScale = 1.02f),
                                border = hearthCardBorder(),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .width(160.dp)
                                                    .aspectRatio(16f / 9f)
                                                    .clip(MaterialTheme.shapes.small),
                                        ) {
                                            HearthArtworkImage(
                                                imageUrl = ep.stillUrl,
                                                contentDescription = null,
                                                itemType = MediaItemType.EPISODE,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(
                                                    text = "${ep.episodeNumber}. ${ep.title}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    ep.runtimeSeconds?.takeIf { it > 0 }?.let { sec ->
                                                        Text(
                                                            text = "${sec / 60}m",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                    if (ep.watched) {
                                                        Icon(
                                                            imageVector = Icons.Filled.CheckCircle,
                                                            contentDescription = stringResource(LibraryR.string.detail_mark_unplayed),
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            ep.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                                                Text(
                                                    text = overview,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    if (epProgress != null && !ep.watched) {
                                        LinearProgressIndicator(
                                            progress = { epProgress },
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            gapSize = 0.dp,
                                            drawStopIndicator = {},
                                            modifier = Modifier.fillMaxWidth().height(3.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (detail is MediaDetail.Album) {
                        val discs = detail.tracks.mapNotNull { it.discNumber }.distinct()
                        val showDiscHeaders = discs.size > 1
                        val grouped =
                            if (showDiscHeaders) {
                                detail.tracks.groupBy { it.discNumber }
                            } else {
                                mapOf(null to detail.tracks)
                            }
                        grouped.forEach { (discNumber, discTracks) ->
                            if (showDiscHeaders && discNumber != null) {
                                item(key = "disc-$discNumber") {
                                    Text(
                                        text = stringResource(LibraryR.string.detail_disc_heading, discNumber),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                                    )
                                }
                            }
                            items(discTracks, key = { it.id }) { track ->
                                androidx.tv.material3.Card(
                                    onClick = { onPlayAlbum?.invoke(detail.id, track.id) },
                                    border = hearthCardBorder(),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "${track.trackNumber}. ${track.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(16.dp),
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
private fun TvMediaStreamsCard(
    streams: MediaStreamSummary,
    trackSelection: PlaybackTrackSelection = PlaybackTrackSelection(),
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (streams.video.isNotEmpty()) {
                TvMediaStreamRow(
                    label = stringResource(R.string.tv_player_info_video),
                    values = streams.video,
                )
            }
            if (streams.audioTracks.size > 1 && onSelectAudioTrack != null) {
                val selectedAudio =
                    streams.audioTracks.firstOrNull { it.index == trackSelection.audioTrackIndex }
                        ?: streams.audioTracks.firstOrNull { it.isDefault }
                        ?: streams.audioTracks.first()
                TvTrackDropdownRow(
                    label = stringResource(R.string.tv_player_audio),
                    selectedLabel = selectedAudio.displayLabel(),
                    options = streams.audioTracks.map { it to it.displayLabel() },
                    onOptionSelected = { track -> onSelectAudioTrack(track) },
                )
            } else if (streams.audio.isNotEmpty()) {
                TvMediaStreamRow(
                    label = stringResource(R.string.tv_player_audio),
                    values = streams.audio,
                )
            }
            if (streams.subtitleTracks.size > 1 && onSelectSubtitleTrack != null) {
                val offLabel = stringResource(LibraryR.string.detail_subtitles_off)
                val selectedSubLabel =
                    when {
                        trackSelection.subtitlesDisabled -> offLabel
                        trackSelection.subtitleTrackId != null ->
                            streams.subtitleTracks
                                .firstOrNull { it.id == trackSelection.subtitleTrackId }
                                ?.displayLabel()
                                ?: offLabel
                        else ->
                            streams.subtitleTracks
                                .firstOrNull { it.isDefault }
                                ?.displayLabel()
                                ?: offLabel
                    }
                val options: List<Pair<SubtitleTrackOption?, String>> =
                    listOf(null to offLabel) + streams.subtitleTracks.map { it to it.displayLabel() }
                TvTrackDropdownRow(
                    label = stringResource(R.string.tv_player_subtitles),
                    selectedLabel = selectedSubLabel,
                    options = options,
                    onOptionSelected = { track -> onSelectSubtitleTrack(track) },
                )
            } else if (streams.subtitles.isNotEmpty()) {
                TvMediaStreamRow(
                    label = stringResource(R.string.tv_player_subtitles),
                    values = streams.subtitles,
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun <T> TvTrackDropdownRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onOptionSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(100.dp),
        )
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            DropdownMenu(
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
private fun TvMediaStreamRow(
    label: String,
    values: List<String>,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(100.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            values.forEach { value ->
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
