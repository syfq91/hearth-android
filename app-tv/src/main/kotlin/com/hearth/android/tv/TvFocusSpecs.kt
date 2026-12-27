package com.hearth.android.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.CardBorder
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.TabColors
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.Text
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.formatCardDurationSeconds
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
