package com.senjya.android.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.ui.R

/**
 * Poster aspect ratio for [type]: music covers are square, other artwork is 2:3 portrait.
 */
fun artworkAspectRatio(type: MediaItemType): Float = if (type == MediaItemType.ALBUM || type == MediaItemType.TRACK) 1f else 2f / 3f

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
    val drawableRes =
        when (itemType) {
            MediaItemType.MOVIE, MediaItemType.SERIES, MediaItemType.UNKNOWN -> R.drawable.placeholder_poster
            MediaItemType.EPISODE -> R.drawable.placeholder_thumbnail
            MediaItemType.PERSON -> R.drawable.placeholder_avatar
            MediaItemType.ALBUM, MediaItemType.TRACK, MediaItemType.BOOK -> null
        }
    if (drawableRes != null && showIcon) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        )
        return
    }
    val icon =
        when (itemType) {
            MediaItemType.ALBUM, MediaItemType.TRACK -> Icons.Filled.Album
            MediaItemType.BOOK -> Icons.AutoMirrored.Filled.MenuBook
            else -> null
        }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (showIcon && icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}
