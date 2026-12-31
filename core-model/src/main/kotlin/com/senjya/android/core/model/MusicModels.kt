package com.senjya.android.core.model

/**
 * A playable audio track resolved from a Senjya album, playlist, or search result.
 */
data class MusicTrack(
    val id: String,
    val title: String,
    val albumId: String? = null,
    val albumTitle: String? = null,
    val artistId: String? = null,
    val artistName: String? = null,
    val discNumber: Int? = null,
    val trackNumber: Int? = null,
    val durationMs: Long = 0L,
    val streamUrl: String,
    val artworkUrl: String? = null,
    val isFavorite: Boolean = false,
    /**
     * Server-transcoded variant of this track (see
     * `GET /api/v1/stream/audio/{id}/transcode`), requested in a format this
     * device can decode. Used when the original stream cannot be decoded or
     * exceeds the device's channel/sample-rate capabilities; null when no
     * transcoded variant is available (e.g. downloaded files).
     */
    val transcodeStreamUrl: String? = null,
    val channels: Int? = null,
    /**
     * Lyrics snapshot captured at download time (raw LRC or plain text),
     * for offline playback. Streamed tracks leave this null; their lyrics
     * are fetched from the server lyrics endpoint on demand. Parse with
     * [LyricsParser] for display.
     */
    val lyrics: String? = null,
)

/**
 * An album with its resolved, playable tracks in disc and track order.
 */
data class MusicAlbum(
    val id: String,
    val title: String,
    val artistName: String? = null,
    val artworkUrl: String? = null,
    val tracks: List<MusicTrack> = emptyList(),
)

enum class MusicRepeatMode {
    OFF,
    ALL,
    ONE,
}

/**
 * Immutable snapshot of the music queue's structural order.
 *
 * Playback advance, shuffle ordering and repeat wrapping are owned by Media3; this model only
 * holds the user-visible order and the pure add/remove/reorder operations applied to it.
 */
data class MusicQueue(
    val items: List<MusicTrack> = emptyList(),
) {
    val isEmpty: Boolean get() = items.isEmpty()

    fun addNext(
        currentIndex: Int,
        track: MusicTrack,
    ): MusicQueue {
        if (items.isEmpty()) return MusicQueue(listOf(track))
        val insertAt = (currentIndex + 1).coerceIn(0, items.size)
        return MusicQueue(items.toMutableList().apply { add(insertAt, track) })
    }

    fun addToEnd(tracks: List<MusicTrack>): MusicQueue {
        if (tracks.isEmpty()) return this
        return MusicQueue(items + tracks)
    }

    fun removeAt(index: Int): MusicQueue {
        if (index !in items.indices) return this
        return MusicQueue(items.toMutableList().apply { removeAt(index) })
    }

    fun move(
        from: Int,
        to: Int,
    ): MusicQueue {
        if (from !in items.indices || to !in items.indices || from == to) return this
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(from)
        mutable.add(to, moved)
        return MusicQueue(mutable)
    }

    companion object {
        fun ofAlbum(album: MusicAlbum): MusicQueue = MusicQueue(album.tracks)

        fun startIndexFor(
            album: MusicAlbum,
            trackId: String?,
        ): Int {
            if (trackId == null) return 0
            return album.tracks.indexOfFirst { it.id == trackId }.takeIf { it >= 0 } ?: 0
        }
    }
}

/**
 * Most-played albums and tracks (`GET /api/v1/music/most-played`), used by
 * the Android Auto Recent node. Album entries carry no tracks; resolve a
 * full album with `MusicRepository.getAlbum` when expanding one.
 */
data class MusicMostPlayed(
    val albums: List<MusicAlbum> = emptyList(),
    val tracks: List<MusicTrack> = emptyList(),
)

/**
 * Music-only search results (`GET /api/v1/music/search`) for Android Auto
 * voice/search. Album entries carry no tracks (see [MusicMostPlayed]).
 */
data class MusicSearch(
    val albums: List<MusicAlbum> = emptyList(),
    val tracks: List<MusicTrack> = emptyList(),
)

/** One page of music browse results with the server-reported total count. */
data class MusicPaged<T>(
    val items: List<T>,
    val totalCount: Int,
)

/** An artist summary for the music browse Artists tab. */
data class MusicArtist(
    val id: String,
    val name: String,
    val artworkUrl: String? = null,
    val albumCount: Int = 0,
    val trackCount: Int = 0,
)

/** A genre summary for the music browse Genres tab. */
data class MusicGenre(
    val name: String,
    val artworkUrl: String? = null,
    val albumCount: Int = 0,
    val trackCount: Int = 0,
)

/** A user playlist summary (no items). */
data class MusicPlaylist(
    val id: String,
    val name: String,
    val itemCount: Int = 0,
)

/**
 * A playlist with its music tracks resolved in playlist order.
 * Non-music playlist items are dropped during mapping.
 */
data class MusicPlaylistDetail(
    val id: String,
    val name: String,
    val tracks: List<MusicTrack> = emptyList(),
)

/**
 * Stable lazy-list keys for queue rows. Track ids are not unique when the same
 * track is queued twice, so every occurrence of an id gets an ordinal suffix
 * (`id#0`, `id#1`, ...) that does not depend on the row's current position.
 */
fun List<MusicTrack>.queueItemKeys(): List<String> {
    val occurrences = HashMap<String, Int>()
    return map { track ->
        val ordinal = occurrences.getOrDefault(track.id, 0)
        occurrences[track.id] = ordinal + 1
        "${track.id}#$ordinal"
    }
}

/**
 * Observable playback state for the music queue.
 */
data class MusicPlaybackState(
    val queue: MusicQueue = MusicQueue(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.OFF,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    /** True when playback failed because no decoder could handle the stream. */
    val isDecoderError: Boolean = false,
) {
    val currentTrack: MusicTrack? = queue.items.getOrNull(currentIndex)
}
