package com.hearth.android.core.model

import kotlinx.serialization.Serializable

/**
 * Media library category supported by Hearth.
 */
@Serializable
enum class LibraryType {
    MOVIE,
    TV,
    MUSIC,
    BOOK,
    UNKNOWN,
    ;

    companion object {
        fun fromApi(raw: String): LibraryType =
            when (raw.lowercase()) {
                "movie", "movies" -> MOVIE
                "tv", "show", "shows", "series" -> TV
                "music", "audio" -> MUSIC
                "book", "books", "comic", "comics" -> BOOK
                else -> UNKNOWN
            }
    }
}

/**
 * A user-accessible Hearth library.
 */
@Serializable
data class Library(
    val id: String,
    val name: String,
    val type: LibraryType,
)
