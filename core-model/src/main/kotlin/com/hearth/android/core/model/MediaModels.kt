package com.hearth.android.core.model

import kotlinx.serialization.Serializable

/**
 * Media item kind across Hearth libraries.
 */
@Serializable
enum class MediaItemType {
    MOVIE,
    SERIES,
    EPISODE,
    ALBUM,
    TRACK,
    BOOK,
    PERSON,
    UNKNOWN,
    ;

    companion object {
        fun fromApi(raw: String?): MediaItemType =
            when (raw?.lowercase()) {
                "movie" -> MOVIE
                "series", "show" -> SERIES
                "episode" -> EPISODE
                "album", "music" -> ALBUM
                "track" -> TRACK
                "book" -> BOOK
                "person" -> PERSON
                else -> UNKNOWN
            }
    }
}

/**
 * Lightweight card summary for grids, shelves, and search results.
 */
@Serializable
data class MediaItemSummary(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val type: MediaItemType,
    val year: Int? = null,
    val imageUrl: String? = null,
    val isFavorite: Boolean = false,
    val watched: Boolean = false,
    val progressFraction: Float? = null,
    val runtimeSeconds: Int? = null,
    val albumId: String? = null,
    val libraryId: String? = null,
    val libraryName: String? = null,
)

/**
 * A subfolder inside a book library.
 */
@Serializable
data class LibraryFolderItem(
    val name: String,
    val path: String,
    val itemCount: Int,
    val imageUrl: String? = null,
)

/**
 * Subfolders at one directory level of a book library.
 */
@Serializable
data class LibraryFolderListing(
    val path: String,
    val parent: String? = null,
    val folders: List<LibraryFolderItem> = emptyList(),
)

/**
 * One page of media items from cursor or offset pagination.
 */
@Serializable
data class PagedItems(
    val items: List<MediaItemSummary>,
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val total: Int? = null,
)
