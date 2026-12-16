package com.hearth.android.core.model

import kotlinx.serialization.Serializable

@Serializable
data class SeasonInfo(
    val id: String,
    val seasonNumber: Int,
    val title: String,
    val episodeCount: Int,
)

@Serializable
data class EpisodeInfo(
    val id: String,
    val episodeNumber: Int,
    val title: String,
    val overview: String? = null,
    val runtimeSeconds: Int? = null,
    val watched: Boolean = false,
    val positionMs: Long = 0L,
)

@Serializable
data class TrackInfo(
    val id: String,
    val trackNumber: Int,
    val title: String,
    val durationSeconds: Int? = null,
)

@Serializable
sealed interface MediaDetail {
    val id: String
    val title: String
    val isFavorite: Boolean

    @Serializable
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
    ) : MediaDetail

    @Serializable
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
    ) : MediaDetail

    @Serializable
    data class Album(
        override val id: String,
        override val title: String,
        val artistName: String? = null,
        val year: Int? = null,
        val genres: List<String> = emptyList(),
        val posterUrl: String? = null,
        val tracks: List<TrackInfo> = emptyList(),
        override val isFavorite: Boolean = false,
    ) : MediaDetail

    @Serializable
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
