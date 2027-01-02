package com.senjya.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.senjya.android.core.api.displayLabel
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.CastMember
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MediaStreamSummary
import com.senjya.android.core.model.PlaybackTrackSelection
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.formatEpisodeCode
import com.senjya.android.core.model.formatMediaDisplayTitle
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.resolve
import com.senjya.android.feature.library.ItemDetailUiState
import java.util.Locale
import com.senjya.android.feature.library.R as LibraryR

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TvItemDetailScreen(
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
    onEpisodeClick: ((episodeId: String) -> Unit)? = null,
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
                        val isEpisodeDetail = detail is MediaDetail.Movie && !detail.seriesId.isNullOrBlank()
                        val imageUrl =
                            when (detail) {
                                is MediaDetail.Movie ->
                                    if (isEpisodeDetail) {
                                        uiState.parentSeasonPosterUrl ?: detail.posterUrl
                                    } else {
                                        detail.posterUrl
                                    }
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
                                is MediaDetail.Movie ->
                                    if (isEpisodeDetail) {
                                        detail.backdropUrl
                                            ?: uiState.episodes.firstOrNull { it.id == detail.id }?.stillUrl
                                            ?: detail.posterUrl
                                    } else {
                                        detail.backdropUrl ?: detail.posterUrl
                                    }
                                is MediaDetail.Series -> detail.backdropUrl ?: detail.posterUrl
                                else -> null
                            }
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (backdropUrl != null) {
                                            Modifier.clip(MaterialTheme.shapes.large)
                                        } else {
                                            Modifier
                                        },
                                    ),
                        ) {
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
                                                        0.0f to bgColor.copy(alpha = 0.85f),
                                                        0.20f to bgColor.copy(alpha = 0.50f),
                                                        0.68f to bgColor.copy(alpha = 0.84f),
                                                        1.0f to bgColor,
                                                    ),
                                                ),
                                    )
                                    Box(
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.horizontalGradient(
                                                        0.0f to bgColor,
                                                        0.10f to bgColor.copy(alpha = 0.35f),
                                                        0.55f to Color.Transparent,
                                                        0.90f to bgColor.copy(alpha = 0.35f),
                                                        1.0f to bgColor,
                                                    ),
                                                ),
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (backdropUrl != null) {
                                                Modifier.padding(horizontal = 24.dp, vertical = 20.dp)
                                            } else {
                                                Modifier.padding(bottom = 8.dp)
                                            },
                                        ),
                            ) {
                                SenjyaArtworkImage(
                                    imageUrl = imageUrl,
                                    contentDescription = detail.title,
                                    itemType = itemType,
                                    modifier =
                                        Modifier
                                            .width(176.dp)
                                            .aspectRatio(if (detail is MediaDetail.Album) 1f else 2f / 3f)
                                            .clip(MaterialTheme.shapes.medium),
                                )
                                Column(
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .heightIn(min = if (detail is MediaDetail.Album) 176.dp else 264.dp),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(bottom = 12.dp),
                                    ) {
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
                                                        detail.runtimeSeconds?.let { "${it / 60} min" },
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
                                        val videoBadges =
                                            (detail as? MediaDetail.Movie)?.mediaStreams?.videoBadges.orEmpty()
                                        if (meta.isNotBlank() || videoBadges.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                itemVerticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                if (meta.isNotBlank()) {
                                                    Text(
                                                        text = meta,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                videoBadges.forEach { badge ->
                                                    Surface(
                                                        shape = MaterialTheme.shapes.small,
                                                        border =
                                                            Border(
                                                                BorderStroke(
                                                                    1.dp,
                                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                                                ),
                                                            ),
                                                        colors =
                                                            SurfaceDefaults.colors(
                                                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                                                            ),
                                                    ) {
                                                        Text(
                                                            text = badge,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        val overview =
                                            when (detail) {
                                                is MediaDetail.Movie -> detail.overview
                                                is MediaDetail.Series -> detail.overview
                                                is MediaDetail.Album -> null
                                                is MediaDetail.Book -> detail.overview
                                            }
                                        overview?.takeIf { it.isNotBlank() }?.let { text ->
                                            TvOverviewText(
                                                title = detail.title,
                                                overview = text,
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                                            TvExpandableActionButton(
                                                                icon = Icons.Filled.Replay,
                                                                label = stringResource(LibraryR.string.detail_restart_action),
                                                                active = false,
                                                                onClick = { onPlayFromStartClick(detail.id, displayTitle) },
                                                            )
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
                                                                TvExpandableActionButton(
                                                                    icon = Icons.Filled.Replay,
                                                                    label = stringResource(LibraryR.string.detail_restart_action),
                                                                    active = false,
                                                                    onClick = { onPlayFromStartClick(ep.id, epTitle) },
                                                                )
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
                                                    TvExpandableActionButton(
                                                        icon = Icons.Filled.Check,
                                                        label =
                                                            stringResource(
                                                                if (isWatched) {
                                                                    LibraryR.string.detail_mark_unplayed
                                                                } else {
                                                                    LibraryR.string.detail_mark_played
                                                                },
                                                            ),
                                                        active = isWatched,
                                                        onClick = { onToggleWatched() },
                                                    )
                                                }
                                                if (hasFavoriteAction) {
                                                    TvExpandableActionButton(
                                                        icon =
                                                            if (detail.isFavorite) {
                                                                Icons.Filled.Favorite
                                                            } else {
                                                                Icons.Filled.FavoriteBorder
                                                            },
                                                        label =
                                                            stringResource(
                                                                if (detail.isFavorite) {
                                                                    LibraryR.string.detail_favorite_remove
                                                                } else {
                                                                    LibraryR.string.detail_favorite_add
                                                                },
                                                            ),
                                                        active = detail.isFavorite,
                                                        onClick = { onToggleFavorite() },
                                                    )
                                                }
                                            }
                                        }
                                        if (detail is MediaDetail.Movie && !detail.mediaStreams.isEmpty) {
                                            TvInlineTrackSelectors(
                                                streams = detail.mediaStreams,
                                                trackSelection = uiState.trackSelection,
                                                onSelectAudioTrack = onSelectAudioTrack,
                                                onSelectSubtitleTrack = onSelectSubtitleTrack,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (detail is MediaDetail.Movie && !detail.seriesId.isNullOrBlank() && uiState.episodes.isNotEmpty()) {
                        item {
                            val episodesRowState = rememberLazyListState()
                            LaunchedEffect(detail.id, uiState.episodes) {
                                val currentIdx = uiState.episodes.indexOfFirst { it.id == detail.id }
                                if (currentIdx > 0) {
                                    episodesRowState.scrollToItem(currentIdx)
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = stringResource(R.string.tv_detail_episodes_heading),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                LazyRow(
                                    state = episodesRowState,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    items(uiState.episodes, key = { it.id }) { ep ->
                                        TvEpisodeCarouselCard(
                                            episode = ep,
                                            seasonNumber = detail.seasonNumber,
                                            isCurrent = ep.id == detail.id,
                                            onClick = {
                                                when {
                                                    ep.id == detail.id && onPlayClick != null ->
                                                        onPlayClick(
                                                            detail.id,
                                                            formatMediaDisplayTitle(
                                                                detail.title,
                                                                detail.seriesTitle,
                                                                detail.seasonNumber,
                                                                detail.episodeNumber,
                                                            ),
                                                        )
                                                    onEpisodeClick != null -> onEpisodeClick(ep.id)
                                                    onPlayClick != null ->
                                                        onPlayClick(
                                                            ep.id,
                                                            formatMediaDisplayTitle(
                                                                ep.title,
                                                                detail.seriesTitle,
                                                                detail.seasonNumber,
                                                                ep.episodeNumber,
                                                            ),
                                                        )
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val castMembers =
                        when (detail) {
                            is MediaDetail.Movie ->
                                detail.castMembers.filter { !it.character.isNullOrBlank() }
                            is MediaDetail.Series ->
                                detail.castMembers.filter { !it.character.isNullOrBlank() }
                            else -> emptyList()
                        }
                    if (castMembers.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = stringResource(LibraryR.string.detail_cast_heading),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                ) {
                                    items(castMembers) { member ->
                                        TvCastAvatarItem(member = member)
                                    }
                                }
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
                                border = senjyaCardBorder(),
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
                                            SenjyaArtworkImage(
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
                                                            text = "${sec / 60} min",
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
                                    border = senjyaCardBorder(),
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
private fun TvExpandableActionButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = if (isFocused) 14.dp else 0.dp, vertical = 0.dp),
        modifier =
            Modifier
                .height(40.dp)
                .defaultMinSize(minWidth = 40.dp)
                .onFocusChanged { isFocused = it.isFocused },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (isFocused) null else label,
            tint =
                if (active && !isFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    LocalContentColor.current
                },
            modifier = Modifier.size(20.dp),
        )
        AnimatedVisibility(visible = isFocused) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun formatShortLanguage(
    languageCode: String?,
    fallback: String?,
): String? {
    val cleanCode = languageCode?.trim()?.takeIf { it.isNotBlank() }
    if (cleanCode != null) {
        val display =
            Locale
                .forLanguageTag(cleanCode)
                .getDisplayLanguage(Locale.getDefault())
                .takeIf { it.isNotBlank() && !it.equals(cleanCode, ignoreCase = true) }
        if (display != null) {
            return display.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }
    return fallback?.takeIf { it.isNotBlank() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvInlineTrackSelectors(
    streams: MediaStreamSummary,
    trackSelection: PlaybackTrackSelection = PlaybackTrackSelection(),
    onSelectAudioTrack: ((AudioTrackOption) -> Unit)? = null,
    onSelectSubtitleTrack: ((SubtitleTrackOption?) -> Unit)? = null,
) {
    val resources = LocalResources.current
    val offLabel = stringResource(LibraryR.string.detail_subtitles_off)
    val selectedAudio =
        streams.audioTracks.firstOrNull { it.index == trackSelection.audioTrackIndex }
            ?: streams.audioTracks.firstOrNull { it.isDefault }
            ?: streams.audioTracks.firstOrNull()
    val audioDisplay =
        selectedAudio?.let {
            formatShortLanguage(it.language, it.displayLabel().resolve(resources))
        } ?: streams.audio.firstOrNull()
    val subtitleDisplay =
        when {
            trackSelection.subtitlesDisabled -> offLabel
            trackSelection.subtitleTrackId != null ->
                streams.subtitleTracks
                    .firstOrNull { it.id == trackSelection.subtitleTrackId }
                    ?.let { formatShortLanguage(it.language, it.displayLabel().resolve(resources)) }
                    ?: offLabel
            streams.subtitleTracks.isNotEmpty() ->
                streams.subtitleTracks
                    .firstOrNull { it.isDefault }
                    ?.let { formatShortLanguage(it.language, it.displayLabel().resolve(resources)) }
                    ?: offLabel
            else -> streams.subtitles.firstOrNull()
        }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 4.dp),
    ) {
        if (audioDisplay != null) {
            val canSelectAudio = streams.audioTracks.size > 1 && onSelectAudioTrack != null
            TvTrackPillDropdown(
                text = stringResource(R.string.tv_detail_audio_prefix, audioDisplay),
                options =
                    if (canSelectAudio) {
                        streams.audioTracks.map { it to it.displayLabel().resolve(resources) }
                    } else {
                        emptyList()
                    },
                onOptionSelected = { track -> onSelectAudioTrack?.invoke(track) },
            )
        }
        if (subtitleDisplay != null) {
            val canSelectSub = streams.subtitleTracks.size > 1 && onSelectSubtitleTrack != null
            val options: List<Pair<SubtitleTrackOption?, String>> =
                if (canSelectSub) {
                    listOf(null to offLabel) + streams.subtitleTracks.map { it to it.displayLabel().resolve(resources) }
                } else {
                    emptyList()
                }
            TvTrackPillDropdown(
                text = stringResource(R.string.tv_detail_subtitles_prefix, subtitleDisplay),
                options = options,
                onOptionSelected = { track -> onSelectSubtitleTrack?.invoke(track) },
            )
        }
    }
}

@Composable
private fun <T> TvTrackPillDropdown(
    text: String,
    options: List<Pair<T, String>>,
    onOptionSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val interactive = options.isNotEmpty()
    Box {
        if (interactive) {
            OutlinedButton(
                onClick = { expanded = true },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(40.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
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
                            expanded = false
                            onOptionSelected(value)
                        },
                    )
                }
            }
        } else {
            Surface(
                shape = CircleShape,
                border =
                    Border(
                        BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        ),
                    ),
                colors =
                    SurfaceDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                    ),
                modifier = Modifier.height(40.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = text,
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

private fun formatCompactDuration(seconds: Int): String {
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}

@Composable
private fun TvEpisodeCarouselCard(
    episode: EpisodeInfo,
    seasonNumber: Int?,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val epProgress =
        episode.runtimeSeconds
            ?.takeIf { it > 0 && episode.positionMs > 0L }
            ?.let { (episode.positionMs.toFloat() / (it * 1000f)).coerceIn(0f, 1f) }
    val subtitle =
        listOfNotNull(
            formatEpisodeCode(seasonNumber, episode.episodeNumber),
            episode.runtimeSeconds?.takeIf { it > 0 }?.let(::formatCompactDuration),
        ).joinToString(" · ")
    StandardCardContainer(
        modifier = Modifier.width(220.dp),
        imageCard = { interactionSource ->
            androidx.tv.material3.Card(
                onClick = onClick,
                interactionSource = interactionSource,
                scale = CardDefaults.scale(focusedScale = 1.04f),
                border =
                    if (isCurrent) {
                        CardDefaults.border(
                            border = Border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))),
                            focusedBorder = Border(BorderStroke(3.dp, MaterialTheme.colorScheme.primary)),
                        )
                    } else {
                        senjyaCardBorder()
                    },
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                ) {
                    SenjyaArtworkImage(
                        imageUrl = episode.stillUrl,
                        contentDescription = episode.title,
                        itemType = MediaItemType.EPISODE,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (episode.watched) {
                        Box(
                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(13.dp)
                                        .background(MaterialTheme.colorScheme.onPrimary, CircleShape),
                            )
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = stringResource(LibraryR.string.detail_mark_unplayed),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    if (epProgress != null && !episode.watched) {
                        LinearProgressIndicator(
                            progress = { epProgress },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                            modifier = Modifier.fillMaxWidth().height(3.dp).align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        },
        title = {
            Text(
                text = episode.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        },
        subtitle = {
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        },
    )
}

@Composable
private fun TvCastAvatarItem(member: CastMember) {
    val initials =
        remember(member.name) {
            member.name
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercase() }
                .ifBlank { "?" }
        }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.width(96.dp),
    ) {
        Surface(
            shape = CircleShape,
            colors =
                SurfaceDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            border =
                Border(
                    BorderStroke(
                        1.5.dp,
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                    ),
                ),
            modifier = Modifier.size(84.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!member.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = member.avatarUrl,
                        contentDescription = member.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        Text(
            text = member.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        member.character?.takeIf { it.isNotBlank() }?.let { character ->
            Text(
                text = character,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvOverviewText(
    title: String,
    overview: String,
    modifier: Modifier = Modifier,
) {
    var showFullOverview by remember(overview) { mutableStateOf(false) }
    var isOverflowing by remember(overview) { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    val overviewText: @Composable (Modifier) -> Unit = { textModifier ->
        Text(
            text = overview,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (result.hasVisualOverflow) {
                    isOverflowing = true
                }
            },
            modifier = textModifier,
        )
    }
    if (isOverflowing) {
        Surface(
            onClick = { showFullOverview = true },
            shape = ClickableSurfaceDefaults.shape(shape = shape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
            colors =
                ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    focusedContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            border =
                ClickableSurfaceDefaults.border(
                    focusedBorder =
                        Border(
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            shape = shape,
                        ),
                ),
            modifier = modifier,
        ) {
            overviewText(Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
        }
    } else {
        overviewText(modifier)
    }
    if (showFullOverview) {
        Dialog(onDismissRequest = { showFullOverview = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                colors =
                    SurfaceDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                modifier = Modifier.fillMaxWidth().padding(24.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    )
                    Button(
                        onClick = { showFullOverview = false },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.tv_player_dismiss))
                    }
                }
            }
        }
    }
}
