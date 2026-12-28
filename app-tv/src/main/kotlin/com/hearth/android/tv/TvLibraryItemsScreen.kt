package com.hearth.android.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import com.hearth.android.core.ui.focus.CenterRowBringIntoViewSpec
import com.hearth.android.feature.library.LibraryItemsUiState
import com.hearth.android.feature.library.R as LibraryR

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
fun TvLibraryItemsScreen(
    uiState: LibraryItemsUiState,
    onBackClick: () -> Unit,
    onItemClick: (MediaItemSummary) -> Unit,
    onLoadMore: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    lastFocusedItemId: String? = null,
    restoreFocus: Boolean = true,
    onItemFocused: (String) -> Unit = {},
) {
    val shouldRestoreFocus = remember { restoreFocus }
    BackHandler(onBack = onBackClick)

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = uiState.library?.name.orEmpty(),
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        when {
            uiState.isLoading && uiState.items.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }

            uiState.errorMessage != null && uiState.items.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(LibraryR.string.library_items_error_format, uiState.errorMessage.orEmpty()),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(onClick = onRetryClick) {
                            Text(stringResource(LibraryR.string.libraries_retry))
                        }
                    }
                }
            }

            uiState.items.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(LibraryR.string.library_items_empty),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }

            else -> {
                val aspectRatio =
                    if (uiState.library?.type == LibraryType.MUSIC) 1f else 2f / 3f
                val gridState = rememberLazyGridState()
                val targetFocusId = lastFocusedItemId ?: uiState.items.firstOrNull()?.id
                val restoreRequester = remember { FocusRequester() }
                var restored by remember(uiState.library?.id, targetFocusId) { mutableStateOf(false) }
                CompositionLocalProvider(LocalBringIntoViewSpec provides CenterRowBringIntoViewSpec) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 144.dp),
                        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 120.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxSize().focusRestorer(),
                    ) {
                        itemsIndexed(uiState.items, key = { _, item -> item.id }) { index, item ->
                            if (uiState.hasMore && !uiState.isLoadingMore && index >= uiState.items.size - 6) {
                                LaunchedEffect(uiState.items.size) {
                                    onLoadMore()
                                }
                            }
                            val focusModifier =
                                Modifier
                                    .then(
                                        if (shouldRestoreFocus && item.id == targetFocusId) {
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
                                        if (state.isFocused) onItemFocused(item.id)
                                    }
                            StandardCardContainer(
                                modifier = Modifier.fillMaxWidth(),
                                imageCard = { interactionSource ->
                                    val cardDescription = tvCardContentDescription(item)
                                    Card(
                                        onClick = { onItemClick(item) },
                                        interactionSource = interactionSource,
                                        border = hearthCardBorder(),
                                        modifier = focusModifier.semantics { contentDescription = cardDescription },
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio)) {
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
                                        style = MaterialTheme.typography.titleMedium,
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
    }
}
