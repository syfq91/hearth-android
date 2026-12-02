package com.hearth.android.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.SeasonInfo
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.theme.HearthTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetailScreen(
    uiState: ItemDetailUiState,
    onBackClick: () -> Unit,
    onSeasonSelected: (String) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleFavorite: (() -> Unit)? = null,
    onPlayClick: ((itemId: String, title: String) -> Unit)? = null,
    onPlayAlbum: ((albumId: String, startTrackId: String?) -> Unit)? = null,
    onReadBook: ((bookId: String, title: String, formats: List<String>) -> Unit)? = null,
) {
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
            val detail = uiState.detail
            if (detail != null && onToggleFavorite != null && detail !is MediaDetail.Book) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (detail.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription =
                            stringResource(
                                if (detail.isFavorite) R.string.detail_favorite_remove else R.string.detail_favorite_add,
                            ),
                        tint = if (detail.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        when {
            uiState.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            uiState.errorMessage != null -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_error_format, uiState.errorMessage),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetryClick) {
                            Text(stringResource(R.string.libraries_retry))
                        }
                    }
                }
            }

            uiState.detail != null -> {
                val detail = uiState.detail
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item {
                        DetailHeader(
                            detail = detail,
                            onPlayClick =
                                when (detail) {
                                    is MediaDetail.Movie -> onPlayClick?.let { cb -> ({ cb(detail.id, detail.title) }) }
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

                    when (detail) {
                        is MediaDetail.Movie -> {
                            if (detail.genres.isNotEmpty()) {
                                item { GenreChips(detail.genres) }
                            }
                            detail.overview?.let { overview ->
                                item { Text(text = overview, style = MaterialTheme.typography.bodyMedium) }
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
                                } else {
                                    items(uiState.episodes, key = { it.id }) { episode ->
                                        EpisodeRow(
                                            episode = episode,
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
                            items(detail.tracks, key = { it.id }) { track ->
                                Card(
                                    onClick = { onPlayAlbum?.invoke(detail.id, track.id) },
                                    enabled = onPlayAlbum != null,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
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

@Composable
private fun DetailHeader(
    detail: MediaDetail,
    onPlayClick: (() -> Unit)? = null,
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
    val aspect = if (detail is MediaDetail.Album) 1f else 2f / 3f

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HearthArtworkImage(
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
            Text(text = detail.title, style = MaterialTheme.typography.headlineSmall)
            val meta =
                when (detail) {
                    is MediaDetail.Movie ->
                        listOfNotNull(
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
            Button(
                onClick = { onPlayClick?.invoke() },
                enabled = onPlayClick != null,
            ) {
                Icon(
                    imageVector =
                        if (detail is MediaDetail.Book) Icons.AutoMirrored.Filled.MenuBook else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    stringResource(
                        if (detail is MediaDetail.Book) R.string.detail_read_action else R.string.detail_play_action,
                    ),
                )
            }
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
private fun EpisodeRow(
    episode: EpisodeInfo,
    onClick: (() -> Unit)? = null,
) {
    Card(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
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
    }
}

@Preview(showBackground = true)
@Composable
private fun ItemDetailScreenPreview() {
    HearthTheme {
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
