package com.hearth.android.core.model

data class LibraryRecentlyAddedShelf(
    val libraryId: String,
    val libraryName: String,
    val libraryType: LibraryType,
    val items: List<MediaItemSummary> = emptyList(),
)

data class HomeShelves(
    val continueWatching: List<MediaItemSummary> = emptyList(),
    val continueReading: List<MediaItemSummary> = emptyList(),
    val favorites: List<MediaItemSummary> = emptyList(),
    val recentlyAdded: List<MediaItemSummary> = emptyList(),
    val recentlyAddedByLibrary: List<LibraryRecentlyAddedShelf> = emptyList(),
) {
    val isEmpty: Boolean
        get() =
            continueWatching.isEmpty() &&
                continueReading.isEmpty() &&
                favorites.isEmpty() &&
                recentlyAdded.isEmpty() &&
                recentlyAddedByLibrary.isEmpty()
}
