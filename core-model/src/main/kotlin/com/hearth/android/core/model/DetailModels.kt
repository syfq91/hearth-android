package com.hearth.android.core.model

data class SeasonInfo(
    val id: String,
    val seasonNumber: Int,
    val title: String,
    val episodeCount: Int,
)

data class EpisodeInfo(
    val id: String,
    val episodeNumber: Int,
    val title: String,
    val overview: String? = null,
    val runtimeSeconds: Int? = null,
    val watched: Boolean = false,
    val positionMs: Long = 0L,
)

data class TrackInfo(
    val id: String,
    val trackNumber: Int,
    val title: String,
    val durationSeconds: Int? = null,
    /** Embedded lyrics tag text (may carry LRC timestamps); null when untagged. */
    val lyrics: String? = null,
)

sealed interface MediaDetail {
    val id: String
    val title: String
    val isFavorite: Boolean

    /** The caller's personal 1–10 rating (`watch_state.rating`), when item-backed. */
    val userRating: Int?
        get() = null

    data class Movie(
        override val id: String,
        override val title: String,
        val year: Int? = null,
        val overview: String? = null,
        val rating: Double? = null,
        val contentRating: String? = null,
        val runtimeSeconds: Int? = null,
        val genres: List<String> = emptyList(),
        val posterUrl: String? = null,
        val backdropUrl: String? = null,
        val cast: List<String> = emptyList(),
        override val isFavorite: Boolean = false,
        val watched: Boolean = false,
        val positionMs: Long = 0L,
        override val userRating: Int? = null,
    ) : MediaDetail

    data class Series(
        override val id: String,
        override val title: String,
        val year: Int? = null,
        val overview: String? = null,
        val genres: List<String> = emptyList(),
        val posterUrl: String? = null,
        val backdropUrl: String? = null,
        val seasons: List<SeasonInfo> = emptyList(),
        val cast: List<String> = emptyList(),
        override val isFavorite: Boolean = false,
        val watched: Boolean = false,
        override val userRating: Int? = null,
    ) : MediaDetail

    data class Album(
        override val id: String,
        override val title: String,
        val artistName: String? = null,
        val year: Int? = null,
        val genres: List<String> = emptyList(),
        val posterUrl: String? = null,
        val tracks: List<TrackInfo> = emptyList(),
        override val isFavorite: Boolean = false,
        override val userRating: Int? = null,
    ) : MediaDetail

    data class Book(
        override val id: String,
        override val title: String,
        val authorName: String? = null,
        val seriesName: String? = null,
        val year: Int? = null,
        val overview: String? = null,
        val formats: List<String> = emptyList(),
        val pageCount: Int? = null,
        val publisher: String? = null,
        val coverUrl: String? = null,
        val progressPercent: Double? = null,
        override val isFavorite: Boolean = false,
        val watched: Boolean = false,
    ) : MediaDetail
}
