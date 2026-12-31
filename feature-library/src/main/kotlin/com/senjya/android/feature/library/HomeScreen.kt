package com.senjya.android.feature.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.senjya.android.core.model.HomeShelves
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.MediaItemSummary
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.ui.components.SenjyaEmptyState
import com.senjya.android.core.ui.components.SenjyaErrorState
import com.senjya.android.core.ui.components.SenjyaLoadingState
import com.senjya.android.core.ui.components.SenjyaLogo
import com.senjya.android.core.ui.components.SenjyaLogoLayout
import com.senjya.android.core.ui.components.SenjyaMediaItemCard
import com.senjya.android.core.ui.components.SenjyaPageHeader
import com.senjya.android.core.ui.focus.ProvideCenterRowBringIntoView
import com.senjya.android.core.ui.focus.ProvidePaddedHorizontalBringIntoView
import com.senjya.android.core.ui.theme.SenjyaSpacing
import com.senjya.android.core.ui.theme.SenjyaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onItemClick: (MediaItemSummary) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDownloadsClick: (() -> Unit)? = null,
    onFavoritesClick: (() -> Unit)? = null,
    onSearchClick: (() -> Unit)? = null,
    onProfileClick: (() -> Unit)? = null,
    onOpenLibraryClick: ((Library) -> Unit)? = null,
    onOpenMusicLibraryClick: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    var isTopBarVisible by rememberSaveable { mutableStateOf(true) }
    val isAtTop by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
        }
    }
    LaunchedEffect(isAtTop) {
        if (isAtTop) {
            isTopBarVisible = true
        }
    }
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    val isDraggedState = rememberUpdatedState(isDragged)
    val topBarScrollConnection =
        remember(listState) {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    // Only collapse/expand the header for actual touch drags.
                    // BringIntoView focus scrolls (controller/D-pad) also arrive with
                    // NestedScrollSource.UserInput and would otherwise oscillate with the
                    // collapsing header height.
                    if (source != NestedScrollSource.UserInput || !isDraggedState.value) return Offset.Zero
                    if (available.y < -1f && listState.canScrollForward) {
                        isTopBarVisible = false
                    } else if (available.y > 1f) {
                        isTopBarVisible = true
                    }
                    return Offset.Zero
                }
            }
        }

    Column(modifier = modifier.fillMaxSize().nestedScroll(topBarScrollConnection)) {
        AnimatedVisibility(visible = isTopBarVisible) {
            SenjyaPageHeader(
                title = stringResource(R.string.home_title),
                onProfileClick = onProfileClick,
                leadingContent = {
                    SenjyaLogo(
                        layout = SenjyaLogoLayout.HORIZONTAL,
                        markSize = 26.dp,
                        showWordmark = false,
                        modifier = Modifier.padding(end = SenjyaSpacing.Sm),
                    )
                },
                trailingActions =
                    if (onFavoritesClick != null || onSearchClick != null) {
                        {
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
        }

        when (uiState) {
            HomeUiState.Loading -> SenjyaLoadingState()

            HomeUiState.Empty -> SenjyaEmptyState(message = stringResource(R.string.home_empty))

            is HomeUiState.Error -> {
                SenjyaErrorState(
                    message = stringResource(R.string.home_error_format, uiState.message),
                    onRetryClick = onRetryClick,
                    secondaryAction =
                        if (onDownloadsClick != null) {
                            {
                                OutlinedButton(onClick = onDownloadsClick) {
                                    Text(stringResource(R.string.downloads_view_action))
                                }
                            }
                        } else {
                            null
                        },
                )
            }

            is HomeUiState.Loaded -> {
                val shelves = uiState.shelves
                val hasHomeShelves =
                    shelves.continueWatching.isNotEmpty() ||
                        shelves.continueReading.isNotEmpty() ||
                        shelves.nextUp.isNotEmpty() ||
                        shelves.recentAlbums.isNotEmpty() ||
                        shelves.recentlyAddedByLibrary.isNotEmpty()
                if (uiState.refreshErrorMessage != null) {
                    var isRefreshErrorExpanded by rememberSaveable(uiState.refreshErrorMessage) { mutableStateOf(false) }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { isRefreshErrorExpanded = !isRefreshErrorExpanded }
                                .padding(horizontal = SenjyaSpacing.ScreenHorizontal, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_refresh_error_format, uiState.refreshErrorMessage),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isRefreshErrorExpanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = onRetryClick) {
                            Text(stringResource(R.string.libraries_retry))
                        }
                    }
                }
                if (!hasHomeShelves) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.home_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    ProvideCenterRowBringIntoView {
                        val pullToRefreshState = rememberPullToRefreshState()
                        PullToRefreshBox(
                            isRefreshing = uiState.isRefreshing,
                            onRefresh = onRetryClick,
                            state = pullToRefreshState,
                            indicator = {
                                if (!uiState.isRefreshing) {
                                    PullToRefreshDefaults.Indicator(
                                        state = pullToRefreshState,
                                        isRefreshing = false,
                                        modifier = Modifier.align(Alignment.TopCenter),
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                if (shelves.continueWatching.isNotEmpty()) {
                                    item {
                                        HomeShelfRow(
                                            title = stringResource(R.string.home_continue_watching),
                                            items = shelves.continueWatching,
                                            onItemClick = onItemClick,
                                        )
                                    }
                                }
                                if (shelves.continueReading.isNotEmpty()) {
                                    item {
                                        HomeShelfRow(
                                            title = stringResource(R.string.home_continue_reading),
                                            items = shelves.continueReading,
                                            onItemClick = onItemClick,
                                        )
                                    }
                                }
                                if (shelves.nextUp.isNotEmpty()) {
                                    item {
                                        HomeShelfRow(
                                            title = stringResource(R.string.home_next_up),
                                            items = shelves.nextUp,
                                            onItemClick = onItemClick,
                                        )
                                    }
                                }
                                if (shelves.recentAlbums.isNotEmpty()) {
                                    item {
                                        HomeShelfRow(
                                            title = stringResource(R.string.home_recently_added_albums),
                                            items = shelves.recentAlbums,
                                            onItemClick = onItemClick,
                                            onOpenLibraryClick = onOpenMusicLibraryClick,
                                            openLibraryContentDescription =
                                                stringResource(R.string.home_open_music_library),
                                        )
                                    }
                                }
                                if (shelves.recentlyAddedByLibrary.isNotEmpty()) {
                                    items(
                                        items = shelves.recentlyAddedByLibrary,
                                        key = { "recently_added_lib_${it.libraryId}" },
                                    ) { shelf ->
                                        HomeShelfRow(
                                            title = stringResource(R.string.home_recently_added_library, shelf.libraryName),
                                            items = shelf.items,
                                            onItemClick = onItemClick,
                                            onOpenLibraryClick =
                                                onOpenLibraryClick?.let { callback ->
                                                    { callback(Library(shelf.libraryId, shelf.libraryName, shelf.libraryType)) }
                                                },
                                            openLibraryContentDescription =
                                                stringResource(R.string.home_open_library, shelf.libraryName),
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
private fun HomeShelfRow(
    title: String,
    items: List<MediaItemSummary>,
    onItemClick: (MediaItemSummary) -> Unit,
    onOpenLibraryClick: (() -> Unit)? = null,
    openLibraryContentDescription: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SenjyaSpacing.ScreenHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (onOpenLibraryClick != null) {
                IconButton(onClick = onOpenLibraryClick) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = openLibraryContentDescription,
                    )
                }
            }
        }
        ProvidePaddedHorizontalBringIntoView {
            LazyRow(
                contentPadding = PaddingValues(horizontal = SenjyaSpacing.ScreenHorizontal),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    SenjyaMediaItemCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        titleMaxLines = 2,
                        modifier = Modifier.width(136.dp),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    SenjyaTheme {
        Surface {
            HomeScreen(
                uiState =
                    HomeUiState.Loaded(
                        HomeShelves(
                            continueWatching =
                                listOf(
                                    MediaItemSummary("1", "Frieren", "Ep 4", MediaItemType.SERIES, progressFraction = 0.6f),
                                ),
                            continueReading =
                                listOf(
                                    MediaItemSummary("2", "Spice and Wolf", "35%", MediaItemType.BOOK, progressFraction = 0.35f),
                                ),
                            favorites =
                                listOf(
                                    MediaItemSummary("3", "Spirited Away", "2001", MediaItemType.MOVIE, isFavorite = true),
                                ),
                        ),
                    ),
                onItemClick = {},
                onRetryClick = {},
            )
        }
    }
}
