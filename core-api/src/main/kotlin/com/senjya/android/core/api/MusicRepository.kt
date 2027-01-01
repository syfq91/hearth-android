package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.MusicApi
import com.senjya.android.core.api.generated.models.AlbumSummary
import com.senjya.android.core.api.generated.models.ArtistSummary
import com.senjya.android.core.api.generated.models.GenreSummary
import com.senjya.android.core.api.generated.models.TrackDetail
import com.senjya.android.core.api.generated.models.TrackLyricsResponse
import com.senjya.android.core.api.generated.models.TrackSummary
import com.senjya.android.core.model.LyricLine
import com.senjya.android.core.model.MusicAlbum
import com.senjya.android.core.model.MusicArtist
import com.senjya.android.core.model.MusicGenre
import com.senjya.android.core.model.MusicMostPlayed
import com.senjya.android.core.model.MusicPaged
import com.senjya.android.core.model.MusicSearch
import com.senjya.android.core.model.MusicTrack
import com.senjya.android.core.model.ParsedLyrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Resolves albums and tracks into playable [MusicTrack] models with absolute stream URLs.
 */
interface MusicRepository {
    suspend fun getAlbum(albumId: String): Result<MusicAlbum>

    suspend fun getTrack(trackId: String): Result<MusicTrack>

    /** Recently added albums, summaries only (no tracks). */
    suspend fun getRecentlyAddedAlbums(limit: Int = 20): Result<List<MusicAlbum>>

    /** Most-played albums (summaries) and tracks, for discovery surfaces. */
    suspend fun getMostPlayed(limit: Int = 20): Result<MusicMostPlayed>

    /** Paged album summaries, optionally filtered by artist or genre. */
    suspend fun getAlbums(
        limit: Int = 50,
        offset: Int = 0,
        artistId: String? = null,
        genre: String? = null,
    ): Result<MusicPaged<MusicAlbum>>

    /** Paged artist summaries. */
    suspend fun getArtists(
        limit: Int = 50,
        offset: Int = 0,
    ): Result<MusicPaged<MusicArtist>>

    /** Paged playable tracks, optionally filtered by artist or genre. */
    suspend fun getTracks(
        limit: Int = 50,
        offset: Int = 0,
        artistId: String? = null,
        genre: String? = null,
    ): Result<MusicPaged<MusicTrack>>

    /** Paged genre summaries with album and track counts. */
    suspend fun getGenres(
        limit: Int = 50,
        offset: Int = 0,
    ): Result<MusicPaged<MusicGenre>>

    /** Music-only search (albums + tracks) for voice/search surfaces. */
    suspend fun searchMusic(
        query: String,
        limit: Int = 20,
    ): Result<MusicSearch>

    /**
     * Lyrics for a track from `GET /api/v1/tracks/{id}/lyrics` (same-stem
     * `.lrc` sidecar preferred over embedded tags by the server). A 404 —
     * including servers without the endpoint — yields `success(null)`.
     */
    suspend fun getLyrics(trackId: String): Result<ParsedLyrics?>
}

@Singleton
class SenjyaMusicRepository
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
        private val capabilitiesProvider: DevicePlaybackCapabilitiesProvider,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : MusicRepository {
        constructor(
            serviceFactory: SenjyaServiceFactory,
            ioDispatcher: CoroutineDispatcher,
        ) : this(
            serviceFactory,
            DevicePlaybackCapabilitiesProvider.withoutContext(),
            ioDispatcher,
        )

        override suspend fun getAlbum(albumId: String): Result<MusicAlbum> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.getAlbumDetailApiV1AlbumsAlbumIdGet(albumId)
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val album = response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    val artworkUrl =
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, album.poster?.url)
                            ?: ImageUrlResolver.fromImageId(baseUrl, album.poster?.id)
                    Result.success(
                        MusicAlbum(
                            id = album.id,
                            title = album.title,
                            artistName = album.artistName,
                            artworkUrl = artworkUrl,
                            tracks =
                                album.discs
                                    .orEmpty()
                                    .flatMap { it.tracks }
                                    .map { it.toMusicTrack(baseUrl, artworkUrl) },
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getTrack(trackId: String): Result<MusicTrack> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.getTrackDetailApiV1TracksTrackIdGet(trackId)
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val track = response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    val trackArtwork =
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, track.poster?.url)
                            ?: ImageUrlResolver.fromImageId(baseUrl, track.poster?.id)
                    val albumArtwork =
                        trackArtwork
                            ?: track.albumId?.let { id ->
                                val albumRes = api.getAlbumDetailApiV1AlbumsAlbumIdGet(id)
                                if (albumRes.isSuccessful) {
                                    albumRes.body()?.poster?.let { poster ->
                                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster.url)
                                            ?: ImageUrlResolver.fromImageId(baseUrl, poster.id)
                                    }
                                } else {
                                    null
                                }
                            }
                    Result.success(track.toMusicTrack(baseUrl, albumArtwork))
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getRecentlyAddedAlbums(limit: Int): Result<List<MusicAlbum>> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.recentlyAddedAlbumsApiV1MusicRecentlyAddedGet(limit = limit)
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val albums = response.body().orEmpty()
                    Result.success(albums.map { it.toMusicAlbumSummary(baseUrl) })
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getMostPlayed(limit: Int): Result<MusicMostPlayed> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.mostPlayedMusicApiV1MusicMostPlayedGet(limit = limit)
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val body =
                        response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    Result.success(
                        MusicMostPlayed(
                            albums = body.albums.map { it.toMusicAlbumSummary(baseUrl) },
                            tracks = body.tracks.map { it.toMusicTrack(baseUrl, artworkUrl = null) },
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun searchMusic(
            query: String,
            limit: Int,
        ): Result<MusicSearch> =
            withContext(ioDispatcher) {
                try {
                    val trimmed = query.trim()
                    if (trimmed.isEmpty()) return@withContext Result.success(MusicSearch())
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.searchMusicApiV1MusicSearchGet(query = trimmed, q = null, limit = limit)
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val body =
                        response.body() ?: return@withContext Result.success(MusicSearch())
                    Result.success(
                        MusicSearch(
                            albums = body.albums.map { it.toMusicAlbumSummary(baseUrl) },
                            tracks = body.tracks.map { it.toMusicTrack(baseUrl, artworkUrl = null) },
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getAlbums(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<MusicPaged<MusicAlbum>> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.listAlbumsApiV1AlbumsGet(
                            artistId = artistId,
                            genre = genre,
                            query = null,
                            sort = null,
                            order = null,
                            limit = limit,
                            offset = offset,
                        )
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val body =
                        response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    Result.success(
                        MusicPaged(
                            items = body.items.map { it.toMusicAlbumSummary(baseUrl) },
                            totalCount = body.total,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getArtists(
            limit: Int,
            offset: Int,
        ): Result<MusicPaged<MusicArtist>> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.listArtistsApiV1ArtistsGet(
                            query = null,
                            sort = null,
                            order = null,
                            limit = limit,
                            offset = offset,
                        )
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val body =
                        response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    Result.success(
                        MusicPaged(
                            items = body.items.map { it.toMusicArtist(baseUrl) },
                            totalCount = body.total,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getTracks(
            limit: Int,
            offset: Int,
            artistId: String?,
            genre: String?,
        ): Result<MusicPaged<MusicTrack>> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.listTracksApiV1TracksGet(
                            albumId = null,
                            artistId = artistId,
                            genre = genre,
                            query = null,
                            limit = limit,
                            offset = offset,
                        )
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val body =
                        response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    Result.success(
                        MusicPaged(
                            items = body.items.map { it.toMusicTrack(baseUrl, artworkUrl = null) },
                            totalCount = body.total,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getGenres(
            limit: Int,
            offset: Int,
        ): Result<MusicPaged<MusicGenre>> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.listGenresApiV1GenresGet(
                            query = null,
                            limit = limit,
                            offset = offset,
                        )
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val body =
                        response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    Result.success(
                        MusicPaged(
                            items = body.items.map { it.toMusicGenre(baseUrl) },
                            totalCount = body.total,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        private fun ArtistSummary.toMusicArtist(baseUrl: String): MusicArtist =
            MusicArtist(
                id = id,
                name = name,
                artworkUrl =
                    ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                        ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id),
                albumCount = albumCount ?: 0,
                trackCount = trackCount ?: 0,
            )

        private fun GenreSummary.toMusicGenre(baseUrl: String): MusicGenre =
            MusicGenre(
                name = name,
                artworkUrl =
                    ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                        ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id),
                albumCount = albumCount ?: 0,
                trackCount = trackCount ?: 0,
            )

        private fun AlbumSummary.toMusicAlbumSummary(baseUrl: String): MusicAlbum {
            val artworkUrl =
                ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                    ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id)
            return MusicAlbum(
                id = id,
                title = title,
                artistName = artistName,
                artworkUrl = artworkUrl,
                tracks = emptyList(),
            )
        }

        override suspend fun getLyrics(trackId: String): Result<ParsedLyrics?> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.getTrackLyricsApiV1TracksTrackIdLyricsGet(trackId)
                    if (response.code() == 404) {
                        return@withContext Result.success(null)
                    }
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val body = response.body() ?: return@withContext Result.success(null)
                    Result.success(body.toParsedLyrics())
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        private fun TrackSummary.toMusicTrack(
            baseUrl: String,
            artworkUrl: String?,
        ): MusicTrack {
            val resolvedArtwork =
                ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                    ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id)
                    ?: artworkUrl
            return buildMusicTrack(
                id = id,
                title = title,
                albumId = albumId,
                albumTitle = albumTitle,
                artistId = artistId,
                artistName = artistName,
                discNumber = discNumber,
                trackNumber = trackNumber,
                durationSeconds = durationSeconds,
                streamUrl = streamUrl,
                codec = codec,
                channels = channels,
                sampleRate = sampleRate,
                baseUrl = baseUrl,
                artworkUrl = resolvedArtwork,
                isFavorite = watchState?.favorite == true,
            )
        }

        private fun TrackDetail.toMusicTrack(
            baseUrl: String,
            artworkUrl: String?,
        ): MusicTrack {
            val resolvedArtwork =
                ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                    ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id)
                    ?: artworkUrl
            return buildMusicTrack(
                id = id,
                title = title,
                albumId = albumId,
                albumTitle = albumTitle,
                artistId = artistId,
                artistName = artistName,
                discNumber = discNumber,
                trackNumber = trackNumber,
                durationSeconds = durationSeconds,
                streamUrl = streamUrl,
                codec = codec,
                channels = channels,
                sampleRate = sampleRate,
                baseUrl = baseUrl,
                artworkUrl = resolvedArtwork,
                isFavorite = watchState?.favorite == true,
            )
        }

        private fun buildMusicTrack(
            id: String,
            title: String,
            albumId: String?,
            albumTitle: String?,
            artistId: String?,
            artistName: String?,
            discNumber: Int?,
            trackNumber: Int?,
            durationSeconds: BigDecimal?,
            streamUrl: String,
            codec: String?,
            channels: Int?,
            sampleRate: Int?,
            baseUrl: String,
            artworkUrl: String?,
            isFavorite: Boolean,
        ): MusicTrack {
            val audio = capabilitiesProvider.capabilities.audio
            val transcodeUrl =
                transcodeAudioUrl(baseUrl, id, preferredAudioTranscodeFormat(audio.audioCodecs))
            val normalizedCodec = normalizeTrackAudioCodec(codec)
            val codecUnsupported =
                normalizedCodec != null && normalizedCodec !in audio.audioCodecs
            val exceedsDeviceCaps =
                codecUnsupported ||
                    (channels != null && channels > audio.maxChannels) ||
                    (sampleRate != null && sampleRate > audio.maxSampleRate)
            return MusicTrack(
                id = id,
                title = title,
                albumId = albumId,
                albumTitle = albumTitle,
                artistId = artistId,
                artistName = artistName,
                discNumber = discNumber,
                trackNumber = trackNumber,
                durationMs = durationSeconds?.toDouble()?.times(1000.0)?.toLong() ?: 0L,
                streamUrl = if (exceedsDeviceCaps) transcodeUrl else resolveStreamUrl(baseUrl, streamUrl),
                artworkUrl = artworkUrl,
                isFavorite = isFavorite,
                transcodeStreamUrl = transcodeUrl,
                channels = channels,
            )
        }
    }

/**
 * Maps the server's parsed lyrics response to the display model. Synced
 * responses keep only timestamped lines (untimestamped interleave lines are
 * dropped); unsynced responses become plain text lines.
 */
internal fun TrackLyricsResponse.toParsedLyrics(): ParsedLyrics? {
    if (lines.isEmpty()) return null
    return if (synced) {
        val syncedLines =
            lines
                .mapNotNull { line ->
                    val seconds = line.timeSeconds ?: return@mapNotNull null
                    LyricLine(startMs = (seconds.toDouble() * 1000.0).roundToLong().coerceAtLeast(0L), text = line.text)
                }.sortedBy { it.startMs }
        if (syncedLines.isEmpty()) null else ParsedLyrics.Synced(syncedLines)
    } else {
        val plain = lines.map { it.text }
        if (plain.all { it.isBlank() }) null else ParsedLyrics.Plain(plain)
    }
}

/**
 * Normalizes a server-reported track codec or container fallback to the
 * capability names used by [DevicePlaybackCapabilities]. Returns `null` when
 * the value is blank or does not map cleanly to a known audio codec.
 */
internal fun normalizeTrackAudioCodec(codec: String?): String? =
    when (codec?.trim()?.lowercase()) {
        null, "" -> null
        "mp4a", "aac" -> "aac"
        "opus" -> "opus"
        "flac" -> "flac"
        "mp3", "mp3float" -> "mp3"
        "vorbis", "ogg" -> "vorbis"
        "ac3" -> "ac3"
        "eac3", "ec-3" -> "eac3"
        else -> codec.trim().lowercase()
    }

/** Server-transcoded variant of a track, in a format the device can decode. */
internal fun transcodeAudioUrl(
    baseUrl: String,
    trackId: String,
    format: String,
): String = "${baseUrl.trimEnd('/')}/api/v1/stream/audio/$trackId/transcode?format=$format&bitrate=192"
