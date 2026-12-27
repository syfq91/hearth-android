package com.hearth.android.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardBorder
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.StandardCardContainer
import androidx.tv.material3.TabColors
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.Text
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.formatCardDurationSeconds
import com.hearth.android.core.ui.components.HearthArtworkImage
import com.hearth.android.core.ui.components.artworkAspectRatio
import com.hearth.android.feature.library.R as LibraryR

@OptIn(ExperimentalFoundationApi::class)
internal val CenterRowBringIntoViewSpec: BringIntoViewSpec =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float,
        ): Float {
            val targetLeadingEdge = (containerSize - size) / 2f
            return offset - targetLeadingEdge
        }
    }

@OptIn(ExperimentalFoundationApi::class)
internal fun paddedBringIntoViewSpec(marginPx: Float): BringIntoViewSpec =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float,
        ): Float {
            val trailingEdge = offset + size
            val safeTrailing = containerSize - marginPx
            return when {
                size >= containerSize - 2f * marginPx -> offset
                offset < marginPx -> offset - marginPx
                trailingEdge > safeTrailing -> trailingEdge - safeTrailing
                else -> 0f
            }
        }
    }

@Composable
internal fun hearthCardBorder(): CardBorder =
    CardDefaults.border(
        focusedBorder = Border(border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)),
    )

@Composable
internal fun hearthTabColors(): TabColors =
    TabDefaults.pillIndicatorTabColors(
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContentColor = MaterialTheme.colorScheme.primary,
        focusedContentColor = MaterialTheme.colorScheme.onPrimary,
        focusedSelectedContentColor = MaterialTheme.colorScheme.onPrimary,
    )

@Composable
internal fun TvCardSubtitle(item: MediaItemSummary) {
    val duration =
        item.runtimeSeconds
            ?.takeIf { it > 0 && (item.type == MediaItemType.MOVIE || item.type == MediaItemType.EPISODE) }
            ?.let { formatCardDurationSeconds(it) }
    val text = listOfNotNull(item.subtitle?.takeIf { it.isNotBlank() }, duration).joinToString(" · ")
    if (text.isNotEmpty()) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun tvCardContentDescription(item: MediaItemSummary): String {
    val duration =
        item.runtimeSeconds
            ?.takeIf { it > 0 && (item.type == MediaItemType.MOVIE || item.type == MediaItemType.EPISODE) }
            ?.let { formatCardDurationSeconds(it) }
    val playedLabel =
        if (item.watched && item.type != MediaItemType.ALBUM && item.type != MediaItemType.TRACK) {
            stringResource(LibraryR.string.detail_mark_unplayed)
        } else {
            null
        }
    return listOfNotNull(
        item.title,
        item.subtitle?.takeIf { it.isNotBlank() },
        duration,
        playedLabel,
    ).joinToString(", ")
}

@Composable
internal fun <T> TvDropdownRow(
    label: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    labelColor: Color = Color.Unspecified,
    labelModifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.SpaceBetween,
    buttonModifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = labelColor,
            modifier = labelModifier,
        )
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = buttonModifier,
            ) {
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
                            expanded = false
                            onOptionSelected(value)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun TvMediaShelfRow(
    title: String,
    items: List<MediaItemSummary>,
    lastFocusedItemId: String?,
    onItemFocused: (String) -> Unit,
    horizontalBringIntoViewSpec: BringIntoViewSpec,
    onItemClick: (MediaItemSummary) -> Unit,
    verticalPadding: Dp = 10.dp,
) {
    val rowState = rememberLazyListState()
    val restoreRequester = remember { FocusRequester() }
    var restored by remember(lastFocusedItemId) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        CompositionLocalProvider(LocalBringIntoViewSpec provides horizontalBringIntoViewSpec) {
            LazyRow(
                state = rowState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = verticalPadding),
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
                                    } else {
                                        val progress = item.progressFraction?.coerceIn(0f, 1f)
                                        if (progress != null &&
                                            progress > 0f &&
                                            item.type != MediaItemType.ALBUM &&
                                            item.type != MediaItemType.TRACK
                                        ) {
                                            LinearProgressIndicator(
                                                progress = { progress },
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                                gapSize = 0.dp,
                                                drawStopIndicator = {},
                                                modifier =
                                                    Modifier
                                                        .align(Alignment.BottomCenter)
                                                        .fillMaxWidth()
                                                        .height(3.dp),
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
