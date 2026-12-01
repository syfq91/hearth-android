package com.hearth.android.core.model

data class HomeShelves(
    val continueWatching: List<MediaItemSummary> = emptyList(),
    val continueReading: List<MediaItemSummary> = emptyList(),
    val favorites: List<MediaItemSummary> = emptyList(),
    val recentlyAdded: List<MediaItemSummary> = emptyList(),
) {
    val isEmpty: Boolean
        get() =
            continueWatching.isEmpty() &&
                continueReading.isEmpty() &&
                favorites.isEmpty() &&
                recentlyAdded.isEmpty()
}
