package com.senjya.android.core.model

import kotlinx.serialization.Serializable
import java.util.Locale

fun formatEpisodeCode(
    seasonNumber: Int?,
    episodeNumber: Int?,
): String? =
    when {
        seasonNumber != null && episodeNumber != null ->
            String.format(Locale.ROOT, "S%02dE%02d", seasonNumber, episodeNumber)
        episodeNumber != null -> String.format(Locale.ROOT, "E%02d", episodeNumber)
        else -> null
    }

fun formatMediaDisplayTitle(
    title: String,
    seriesTitle: String? = null,
    seasonNumber: Int? = null,
    episodeNumber: Int? = null,
): String {
    val cleanSeries = seriesTitle?.takeIf { it.isNotBlank() } ?: return title
    val code = formatEpisodeCode(seasonNumber, episodeNumber)
    return if (code != null) "$cleanSeries - $code $title" else "$cleanSeries - $title"
}

@Serializable
data class SeasonInfo(
    val id: String,
    val seasonNumber: Int,
    val title: String,
    val episodeCount: Int,
    val posterUrl: String? = null,
)

@Serializable
data class EpisodeInfo(
    val id: String,
    val episodeNumber: Int,
    val title: String,
    val overview: String? = null,
    val stillUrl: String? = null,
    val runtimeSeconds: Int? = null,
    val watched: Boolean = false,
    val isFavorite: Boolean = false,
    val positionMs: Long = 0L,
    val mediaStreams: MediaStreamSummary = MediaStreamSummary(),
)

@Serializable
data class TrackInfo(
    val id: String,
    val trackNumber: Int,
    val title: String,
    val durationSeconds: Int? = null,
    val discNumber: Int? = null,
)

@Serializable
data class CastMember(
    val id: String? = null,
    val name: String,
    val role: String? = null,
    val character: String? = null,
    val avatarUrl: String? = null,
)

@Serializable
data class MediaStreamSummary(
    val video: List<String> = emptyList(),
    val audio: List<String> = emptyList(),
    val subtitles: List<String> = emptyList(),
    val audioTracks: List<AudioTrackOption> = emptyList(),
    val subtitleTracks: List<SubtitleTrackOption> = emptyList(),
    val videoBadges: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = video.isEmpty() && audio.isEmpty() && subtitles.isEmpty()
}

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
        val castMembers: List<CastMember> = emptyList(),
        override val isFavorite: Boolean = false,
        val watched: Boolean = false,
        val positionMs: Long = 0L,
        val seriesId: String? = null,
        val seriesTitle: String? = null,
        val seasonNumber: Int? = null,
        val episodeNumber: Int? = null,
        val libraryId: String? = null,
        val mediaStreams: MediaStreamSummary = MediaStreamSummary(),
    ) : MediaDetail {
        val episodeCode: String?
            get() = formatEpisodeCode(seasonNumber, episodeNumber)
    }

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
        val castMembers: List<CastMember> = emptyList(),
        override val isFavorite: Boolean = false,
        val watched: Boolean = false,
        val libraryId: String? = null,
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
        val libraryId: String? = null,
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
        val readingDirection: String? = null,
        val publisher: String? = null,
        val coverUrl: String? = null,
        val progressPercent: Double? = null,
        override val isFavorite: Boolean = false,
        val watched: Boolean = false,
        val libraryId: String? = null,
    ) : MediaDetail
}
