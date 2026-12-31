package com.senjya.android.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.senjya.android.core.model.MediaItemType

/**
 * Artwork aspect ratio for [type]: music covers are square, episodes are 16:9, other artwork is 2:3 portrait.
 */
fun artworkAspectRatio(type: MediaItemType): Float =
    when (type) {
        MediaItemType.ALBUM, MediaItemType.TRACK -> 1f
        MediaItemType.EPISODE -> 16f / 9f
        else -> 2f / 3f
    }

@Composable
fun SenjyaArtworkImage(
    imageUrl: String?,
    contentDescription: String?,
    itemType: MediaItemType,
    modifier: Modifier = Modifier,
    showPlaceholderIcon: Boolean = true,
) {
    Box(modifier = modifier) {
        ArtworkPlaceholder(
            itemType = itemType,
            showIcon = showPlaceholderIcon,
            modifier = Modifier.fillMaxSize(),
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun ArtworkPlaceholder(
    itemType: MediaItemType,
    showIcon: Boolean,
    modifier: Modifier = Modifier,
) {
    val icon =
        when (itemType) {
            MediaItemType.MOVIE -> Icons.Filled.Movie
            MediaItemType.SERIES, MediaItemType.EPISODE -> Icons.Filled.Tv
            MediaItemType.ALBUM, MediaItemType.TRACK -> Icons.Filled.Album
            MediaItemType.BOOK -> Icons.AutoMirrored.Filled.MenuBook
            MediaItemType.PERSON -> Icons.Filled.Person
            MediaItemType.UNKNOWN -> Icons.Filled.Movie
        }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (showIcon) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}
