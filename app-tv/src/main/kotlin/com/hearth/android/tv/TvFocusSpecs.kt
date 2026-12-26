package com.hearth.android.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.CardBorder
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.TabColors
import androidx.tv.material3.TabDefaults
import androidx.tv.material3.Text
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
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
            ?.let { formatCardDuration(it) }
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
            ?.let { formatCardDuration(it) }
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

private fun formatCardDuration(seconds: Int): String {
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}
