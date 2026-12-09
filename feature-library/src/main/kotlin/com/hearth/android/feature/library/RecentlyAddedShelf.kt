package com.hearth.android.feature.library

import androidx.annotation.StringRes
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType

/**
 * A shelf of recently added items grouped under a single [MediaItemType].
 */
data class RecentlyAddedShelf(
    val type: MediaItemType,
    @StringRes val titleRes: Int,
    val items: List<MediaItemSummary>,
)

private val recentlyAddedTypeOrder =
    listOf(
        MediaItemType.MOVIE,
        MediaItemType.SERIES,
        MediaItemType.EPISODE,
        MediaItemType.ALBUM,
        MediaItemType.TRACK,
        MediaItemType.BOOK,
        MediaItemType.PERSON,
        MediaItemType.UNKNOWN,
    )

/**
 * Splits [items] into separate [RecentlyAddedShelf] rows by [MediaItemType] in a stable display order.
 */
fun groupRecentlyAddedByType(items: List<MediaItemSummary>): List<RecentlyAddedShelf> {
    if (items.isEmpty()) return emptyList()
    val grouped = items.groupBy { it.type }
    return recentlyAddedTypeOrder.mapNotNull { type ->
        val groupItems = grouped[type].orEmpty()
        if (groupItems.isEmpty()) {
            null
        } else {
            RecentlyAddedShelf(
                type = type,
                titleRes = recentlyAddedTitleRes(type),
                items = groupItems,
            )
        }
    }
}

@StringRes
private fun recentlyAddedTitleRes(type: MediaItemType): Int =
    when (type) {
        MediaItemType.MOVIE -> R.string.home_recently_added_movies
        MediaItemType.SERIES -> R.string.home_recently_added_series
        MediaItemType.EPISODE -> R.string.home_recently_added_episodes
        MediaItemType.ALBUM -> R.string.home_recently_added_albums
        MediaItemType.TRACK -> R.string.home_recently_added_tracks
        MediaItemType.BOOK -> R.string.home_recently_added_books
        MediaItemType.PERSON, MediaItemType.UNKNOWN -> R.string.home_recently_added
    }
