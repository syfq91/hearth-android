package com.senjya.android.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.DownloadStatus
import com.senjya.android.core.model.DownloadedItem
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.ui.components.SenjyaArtworkImage
import com.senjya.android.core.ui.theme.SenjyaSpacing

@Composable
internal fun MovieHeroHeader(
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
internal fun DetailHeader(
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
