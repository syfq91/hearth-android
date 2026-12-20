package com.hearth.android.core.model

import kotlinx.serialization.Serializable

@Serializable
data class LibraryRecentlyAddedShelf(
    val libraryId: String,
    val libraryName: String,
    val libraryType: LibraryType,
    val items: List<MediaItemSummary> = emptyList(),
)

@Serializable
data class HomeShelves(
    val continueWatching: List<MediaItemSummary> = emptyList(),
    val continueReading: List<MediaItemSummary> = emptyList(),
    val nextUp: List<MediaItemSummary> = emptyList(),
    val favorites: List<MediaItemSummary> = emptyList(),
    val recentAlbums: List<MediaItemSummary> = emptyList(),
    val recentlyAddedByLibrary: List<LibraryRecentlyAddedShelf> = emptyList(),
) {
    val isEmpty: Boolean
        get() =
            continueWatching.isEmpty() &&
                continueReading.isEmpty() &&
                nextUp.isEmpty() &&
                favorites.isEmpty() &&
                recentAlbums.isEmpty() &&
                recentlyAddedByLibrary.isEmpty()
}
