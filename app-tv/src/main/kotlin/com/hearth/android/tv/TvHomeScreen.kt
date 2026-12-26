package com.hearth.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.Card
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.Text
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.components.artworkAspectRatio
import com.hearth.android.feature.library.HomeUiState
import com.hearth.android.feature.library.R as LibraryR

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun TvHomeScreen(
    uiState: HomeUiState,
    onItemClick: (MediaItemSummary) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    lastFocusedItemId: String? = null,
    restoreFocus: Boolean = true,
    onItemFocused: (String) -> Unit = {},
) {
    val shouldRestoreFocus = remember { restoreFocus }
    when (uiState) {
        HomeUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }

        HomeUiState.Empty -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = stringResource(LibraryR.string.home_empty), style = MaterialTheme.typography.bodyLarge)
            }
        }

        is HomeUiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = stringResource(LibraryR.string.home_error_format, uiState.message),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Button(onClick = onRetryClick) {
                        Text(stringResource(LibraryR.string.libraries_retry))
                    }
                }
            }
        }

        is HomeUiState.Loaded -> {
            val shelves = uiState.shelves
            val listState = rememberLazyListState()
            val recentlyAddedLibraries =
                remember(shelves.recentlyAddedByLibrary) {
                    shelves.recentlyAddedByLibrary.filter { it.libraryType != LibraryType.BOOK }
                }
            if (shelves.continueWatching.isEmpty() &&
                shelves.nextUp.isEmpty() &&
                recentlyAddedLibraries.isEmpty() &&
                shelves.recentAlbums.isEmpty()
            ) {
                Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text = stringResource(LibraryR.string.home_empty), style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                val horizontalMarginPx = with(LocalDensity.current) { 16.dp.toPx() }
                val horizontalBringIntoViewSpec =
                    remember(horizontalMarginPx) { paddedBringIntoViewSpec(horizontalMarginPx) }
                CompositionLocalProvider(LocalBringIntoViewSpec provides CenterRowBringIntoViewSpec) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = modifier.fillMaxSize(),
                    ) {
                        val refreshErrorMessage = uiState.refreshErrorMessage
                        if (refreshErrorMessage != null) {
                            item(key = "home_refresh_error") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                LibraryR.string.home_refresh_error_format,
                                                refreshErrorMessage,
                                            ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Button(onClick = onRetryClick) {
                                        Text(stringResource(LibraryR.string.libraries_retry))
                                    }
                                }
                            }
                        }
                        if (shelves.continueWatching.isNotEmpty()) {
                            item(key = "continue_watching") {
                                TvHomeShelfRow(
                                    title = stringResource(LibraryR.string.home_continue_watching),
                                    items = shelves.continueWatching,
                                    lastFocusedItemId = if (shouldRestoreFocus) lastFocusedItemId else null,
                                    onItemFocused = onItemFocused,
                                    horizontalBringIntoViewSpec = horizontalBringIntoViewSpec,
                                    onItemClick = onItemClick,
                                )
                            }
                        }
                        if (shelves.nextUp.isNotEmpty()) {
                            item(key = "next_up") {
                                TvHomeShelfRow(
                                    title = stringResource(LibraryR.string.home_next_up),
                                    items = shelves.nextUp,
                                    lastFocusedItemId = if (shouldRestoreFocus) lastFocusedItemId else null,
                                    onItemFocused = onItemFocused,
                                    horizontalBringIntoViewSpec = horizontalBringIntoViewSpec,
                                    onItemClick = onItemClick,
                                )
                            }
                        }
                        if (shelves.recentAlbums.isNotEmpty()) {
                            item(key = "recent_albums") {
                                TvHomeShelfRow(
                                    title = stringResource(LibraryR.string.home_recently_added_albums),
                                    items = shelves.recentAlbums,
                                    lastFocusedItemId = if (shouldRestoreFocus) lastFocusedItemId else null,
                                    onItemFocused = onItemFocused,
                                    horizontalBringIntoViewSpec = horizontalBringIntoViewSpec,
                                    onItemClick = onItemClick,
                                )
                            }
                        }
                        if (recentlyAddedLibraries.isNotEmpty()) {
                            items(
                                items = recentlyAddedLibraries,
                                key = { "recently_added_lib_${it.libraryId}" },
                            ) { shelf ->
                                TvHomeShelfRow(
                                    title =
                                        stringResource(
                                            LibraryR.string.home_recently_added_library,
                                            shelf.libraryName,
                                        ),
                                    items = shelf.items,
                                    lastFocusedItemId = if (shouldRestoreFocus) lastFocusedItemId else null,
                                    onItemFocused = onItemFocused,
                                    horizontalBringIntoViewSpec = horizontalBringIntoViewSpec,
                                    onItemClick = onItemClick,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TvHomeShelfRow(
    title: String,
    items: List<MediaItemSummary>,
    lastFocusedItemId: String?,
    onItemFocused: (String) -> Unit,
    horizontalBringIntoViewSpec: BringIntoViewSpec,
    onItemClick: (MediaItemSummary) -> Unit,
) {
    val rowState = rememberLazyListState()
    val restoreRequester = remember { FocusRequester() }
    var restored by remember(lastFocusedItemId) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        CompositionLocalProvider(LocalBringIntoViewSpec provides horizontalBringIntoViewSpec) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.focusRestorer(),
            ) {
                items(items, key = { it.id }) { item ->
                    val focusModifier =
                        Modifier
                            .then(
                                if (item.id == lastFocusedItemId) {
                                    Modifier
                                        .focusRequester(restoreRequester)
                                        .onGloballyPositioned {
                                            if (!restored) {
                                                restored = true
                                                runCatching { restoreRequester.requestFocus() }
                                            }
                                        }
                                } else {
                                    Modifier
                                },
                            ).onFocusChanged { state ->
                                if (state.isFocused) {
                                    onItemFocused(item.id)
                                }
                            }
                    StandardCardContainer(
                        modifier = Modifier.width(128.dp),
                        imageCard = { interactionSource ->
                            val cardDescription = tvCardContentDescription(item)
                            Card(
                                onClick = { onItemClick(item) },
                                interactionSource = interactionSource,
                                border = hearthCardBorder(),
                                modifier = focusModifier.semantics { contentDescription = cardDescription },
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().aspectRatio(artworkAspectRatio(item.type))) {
                                    HearthArtworkImage(
                                        imageUrl = item.imageUrl,
                                        contentDescription = null,
                                        itemType = item.type,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (item.watched && item.type != MediaItemType.ALBUM && item.type != MediaItemType.TRACK) {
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
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        title = {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 14.dp),
                            )
                        },
                        subtitle = {
                            TvCardSubtitle(item)
                        },
                    )
                }
            }
        }
    }
}
