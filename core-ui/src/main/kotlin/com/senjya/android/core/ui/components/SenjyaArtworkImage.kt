package com.senjya.android.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil3.compose.AsyncImage
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.ui.R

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
    if (!showIcon) {
        Box(modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }
    val drawableRes =
        when (itemType) {
            MediaItemType.MOVIE, MediaItemType.SERIES, MediaItemType.UNKNOWN -> R.drawable.placeholder_poster
            MediaItemType.EPISODE -> R.drawable.placeholder_thumbnail
            MediaItemType.PERSON -> R.drawable.placeholder_avatar
            MediaItemType.ALBUM, MediaItemType.TRACK -> R.drawable.placeholder_album
            MediaItemType.BOOK -> R.drawable.placeholder_book
        }
    Image(
        painter = painterResource(drawableRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
    )
}
