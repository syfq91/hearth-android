package com.hearth.android.core.model

data class PersonResult(
    val id: String,
    val name: String,
    val role: String? = null,
    val imageUrl: String? = null,
)

data class SearchResults(
    val movies: List<MediaItemSummary> = emptyList(),
    val series: List<MediaItemSummary> = emptyList(),
    val episodes: List<MediaItemSummary> = emptyList(),
    val albums: List<MediaItemSummary> = emptyList(),
    val tracks: List<MediaItemSummary> = emptyList(),
    val books: List<MediaItemSummary> = emptyList(),
    val people: List<PersonResult> = emptyList(),
) {
    val isEmpty: Boolean
        get() =
            movies.isEmpty() &&
                series.isEmpty() &&
                episodes.isEmpty() &&
                albums.isEmpty() &&
                tracks.isEmpty() &&
                books.isEmpty() &&
                people.isEmpty()
}
