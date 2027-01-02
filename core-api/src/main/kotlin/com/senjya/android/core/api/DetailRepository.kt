package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.BooksApi
import com.senjya.android.core.api.generated.apis.ItemsApi
import com.senjya.android.core.api.generated.apis.MusicApi
import com.senjya.android.core.api.generated.apis.PlaybackApi
import com.senjya.android.core.api.generated.apis.ShowsApi
import com.senjya.android.core.api.generated.models.BookProgressRequest
import com.senjya.android.core.api.generated.models.FavoriteRequest
import com.senjya.android.core.api.generated.models.MediaFileResponse
import com.senjya.android.core.api.generated.models.ProbeStream
import com.senjya.android.core.api.generated.models.SeriesDetail
import com.senjya.android.core.api.generated.models.WatchedRequest
import com.senjya.android.core.model.AudioTrackOption
import com.senjya.android.core.model.CastMember
import com.senjya.android.core.model.EpisodeInfo
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.MediaStreamSummary
import com.senjya.android.core.model.SeasonInfo
import com.senjya.android.core.model.SubtitleTrackOption
import com.senjya.android.core.model.TrackInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import java.io.IOException
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches full detail metadata for movies, TV series, seasons, albums, and books/comics.
 */
interface DetailRepository {
    suspend fun getCachedDetail(
        itemId: String,
        type: MediaItemType,
    ): MediaDetail? = null

    suspend fun getDetail(
        itemId: String,
        type: MediaItemType,
    ): Result<MediaDetail>

    suspend fun getSeasonEpisodes(seasonId: String): Result<List<EpisodeInfo>>

    suspend fun setFavorite(
        itemId: String,
        favorite: Boolean,
    ): Result<Boolean>

    suspend fun setWatched(
        itemId: String,
        watched: Boolean,
    ): Result<Boolean> = Result.success(watched)

    suspend fun setBookRead(
        bookId: String,
        read: Boolean,
    ): Result<Boolean> = Result.success(read)
}

@Singleton
class SenjyaDetailRepository
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
        private val catalogCache: CatalogCache,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : DetailRepository {
        override suspend fun getCachedDetail(
            itemId: String,
            type: MediaItemType,
        ): MediaDetail? =
            withContext(ioDispatcher) {
                val baseUrl = serviceFactory.activeBaseUrl() ?: return@withContext null
                catalogCache.get(
                    key = CatalogCacheKeys.detail(itemId, type),
                    serverUrl = baseUrl,
                    serializer = MediaDetail.serializer(),
                )
            }

        override suspend fun getDetail(
            itemId: String,
            type: MediaItemType,
        ): Result<MediaDetail> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))

                    val result =
                        when (type) {
                            MediaItemType.SERIES -> fetchSeries(itemId, baseUrl)
                            MediaItemType.ALBUM -> fetchAlbum(itemId, baseUrl)
                            MediaItemType.BOOK -> fetchBook(itemId, baseUrl)
                            else -> fetchItem(itemId, baseUrl)
                        }
                    result.onSuccess { detail ->
                        catalogCache.put(
                            key = CatalogCacheKeys.detail(itemId, type),
                            serverUrl = baseUrl,
                            serializer = MediaDetail.serializer(),
                            value = detail,
                        )
                    }
                    result
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getSeasonEpisodes(seasonId: String): Result<List<EpisodeInfo>> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl = serviceFactory.activeBaseUrl()
                    val api =
                        serviceFactory.createAuthenticatedService(ShowsApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.getSeasonDetailApiV1SeasonsSeasonIdGet(seasonId)
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val episodes =
                        response.body()?.episodes.orEmpty().map { ep ->
                            EpisodeInfo(
                                id = ep.id,
                                episodeNumber = ep.episodeNumber ?: 0,
                                title = ep.title,
                                overview = ep.overview,
                                stillUrl =
                                    baseUrl?.let { base ->
                                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(base, ep.still?.url)
                                            ?: ImageUrlResolver.fromImageId(base, ep.still?.id)
                                    },
                                runtimeSeconds = ep.runtimeSeconds,
                                watched = ep.watchState.watched == true,
                                isFavorite = ep.watchState.favorite == true,
                                positionMs = (ep.watchState.positionMs ?: 0).toLong().coerceAtLeast(0L),
                                mediaStreams =
                                    (ep.files?.firstOrNull { it.missing != true } ?: ep.files?.firstOrNull())
                                        ?.toMediaStreamSummary()
                                        ?: MediaStreamSummary(),
                            )
                        }
                    Result.success(episodes)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun setFavorite(
            itemId: String,
            favorite: Boolean,
        ): Result<Boolean> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(PlaybackApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.setFavoriteApiV1ItemsItemIdFavoritePost(
                            itemId = itemId,
                            favoriteRequest = FavoriteRequest(favorite = favorite),
                        )
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    Result.success(response.body()?.favorite == true)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun setWatched(
            itemId: String,
            watched: Boolean,
        ): Result<Boolean> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(PlaybackApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.setWatchedApiV1ItemsItemIdWatchedPost(
                            itemId = itemId,
                            watchedRequest = WatchedRequest(watched = watched),
                        )
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    Result.success(response.body()?.watched ?: watched)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun setBookRead(
            bookId: String,
            read: Boolean,
        ): Result<Boolean> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(BooksApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response =
                        api.recordReadingProgressApiV1BooksBookIdProgressPut(
                            bookId = bookId,
                            bookProgressRequest =
                                BookProgressRequest(
                                    locator = "",
                                    percentage = BigDecimal.valueOf(if (read) 100.0 else 0.0),
                                    completed = read,
                                ),
                        )
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    Result.success(response.body()?.completed ?: read)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        private suspend fun fetchItem(
            itemId: String,
            baseUrl: String,
        ): Result<MediaDetail> {
            val api =
                serviceFactory.createAuthenticatedService(ItemsApi::class.java)
                    ?: return Result.failure(UserFacingException(R.string.error_no_server_configured))
            val response = api.getItemApiV1ItemsItemIdGet(itemId)
            if (!response.isSuccessful) {
                return SenjyaNetworkErrorMapper.httpResult(response.code())
            }
            val item = response.body() ?: return Result.failure(IOException("Empty response"))
            return Result.success(
                MediaDetail.Movie(
                    id = item.id,
                    title = item.title,
                    year = item.year,
                    overview = item.overview,
                    rating = item.rating?.toDouble(),
                    contentRating = item.contentRating,
                    runtimeSeconds = item.runtimeSeconds,
                    genres = item.genres.orEmpty(),
                    posterUrl =
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, item.poster?.url)
                            ?: ImageUrlResolver.fromImageId(baseUrl, item.poster?.id),
                    backdropUrl =
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, item.backdrop?.url, width = 1920)
                            ?: ImageUrlResolver.fromImageId(baseUrl, item.backdrop?.id, width = 1920),
                    cast =
                        item.people
                            .orEmpty()
                            .take(8)
                            .map { it.name },
                    castMembers =
                        item.people
                            .orEmpty()
                            .sortedBy { it.ordering ?: Int.MAX_VALUE }
                            .map {
                                CastMember(
                                    id = it.id,
                                    name = it.name,
                                    role = it.role.takeIf { r -> r.isNotBlank() },
                                    character = it.character?.takeIf { c -> c.isNotBlank() },
                                    avatarUrl =
                                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, it.image?.url, width = 185)
                                            ?: ImageUrlResolver.fromImageId(baseUrl, it.image?.id, width = 185),
                                )
                            },
                    isFavorite = item.watchState.favorite == true,
                    watched = item.watchState.watched == true,
                    positionMs = (item.watchState.positionMs ?: 0).toLong().coerceAtLeast(0L),
                    seriesId = item.seriesId,
                    seriesTitle = item.seriesTitle,
                    seasonNumber = item.seasonNumber,
                    episodeNumber = item.episodeNumber,
                    libraryId = item.libraryId,
                    mediaStreams =
                        (item.files?.firstOrNull { it.missing != true } ?: item.files?.firstOrNull())
                            ?.toMediaStreamSummary()
                            ?: MediaStreamSummary(),
                ),
            )
        }

        private fun MediaFileResponse.toMediaStreamSummary(): MediaStreamSummary {
            val allStreams = streams.orEmpty()
            val videoStreams = allStreams.filter { it.codecType.equals("video", ignoreCase = true) }
            val audioStreams = allStreams.filter { it.codecType.equals("audio", ignoreCase = true) }
            val embeddedSubtitleStreams = allStreams.filter { it.codecType.equals("subtitle", ignoreCase = true) }
            val video = videoStreams.mapNotNull { it.toVideoSummary() }
            val audio = audioStreams.mapNotNull { it.toAudioSummary() }
            val embeddedSubs = embeddedSubtitleStreams.mapNotNull { it.toSubtitleSummary() }
            val externalSubs =
                subtitles.orEmpty().map { sub ->
                    listOfNotNull(
                        sub.name.takeIf { it.isNotBlank() },
                        sub.language?.takeIf { it.isNotBlank() && !sub.name.contains(it, ignoreCase = true) },
                        sub.format.takeIf { it.isNotBlank() }?.uppercase(),
                        "External",
                    ).joinToString(" • ")
                }
            val audioTracks =
                audioStreams.map { stream ->
                    AudioTrackOption(
                        index = stream.index,
                        codec = stream.codecName?.takeIf { it.isNotBlank() } ?: "unknown",
                        language = stream.language?.takeIf { it.isNotBlank() },
                        title = stream.title?.takeIf { it.isNotBlank() },
                        channels = stream.channels,
                        isDefault = stream.isDefault == true,
                    )
                }
            val embeddedSubtitleTracks =
                embeddedSubtitleStreams.map { stream ->
                    SubtitleTrackOption(
                        id = "emb:${stream.index}",
                        streamIndex = stream.index,
                        label =
                            stream.title?.takeIf { it.isNotBlank() }
                                ?: stream.language?.takeIf { it.isNotBlank() }
                                ?: "Subtitle ${stream.index}",
                        language = stream.language?.takeIf { it.isNotBlank() },
                        format = stream.codecName?.takeIf { it.isNotBlank() } ?: "vtt",
                        isExternal = false,
                        isDefault = stream.isDefault == true,
                    )
                }
            val sidecarSubtitleTracks =
                subtitles.orEmpty().map { sub ->
                    SubtitleTrackOption(
                        id = sub.id,
                        streamIndex = null,
                        label = sub.name.ifBlank { sub.language ?: sub.format.uppercase() },
                        language = sub.language?.takeIf { it.isNotBlank() },
                        format = sub.format,
                        isExternal = true,
                    )
                }
            val videoBadges =
                videoStreams
                    .firstOrNull()
                    ?.let { stream ->
                        listOfNotNull(
                            formatResolutionBadge(stream.width, stream.height),
                            stream.codecName?.takeIf { it.isNotBlank() }?.uppercase(),
                            stream.hdrFormat?.takeIf { it.isNotBlank() } ?: if (stream.isHdr == true) "HDR" else null,
                        )
                    }.orEmpty()
            return MediaStreamSummary(
                video = video,
                audio = audio,
                subtitles = embeddedSubs + externalSubs,
                audioTracks = audioTracks,
                subtitleTracks = embeddedSubtitleTracks + sidecarSubtitleTracks,
                videoBadges = videoBadges,
            )
        }

        private fun ProbeStream.toVideoSummary(): String? =
            listOfNotNull(
                codecName?.takeIf { it.isNotBlank() }?.uppercase(),
                if (width != null && height != null) "${width}x$height" else null,
                hdrFormat?.takeIf { it.isNotBlank() } ?: if (isHdr == true) "HDR" else null,
                bitRate?.takeIf { it > 0 }?.let { formatBitRate(it) },
            ).joinToString(" • ").takeIf { it.isNotBlank() }

        private fun ProbeStream.toAudioSummary(): String? =
            listOfNotNull(
                title?.takeIf { it.isNotBlank() } ?: language?.takeIf { it.isNotBlank() },
                codecName?.takeIf { it.isNotBlank() }?.uppercase(),
                channelLayout?.takeIf { it.isNotBlank() } ?: channels?.takeIf { it > 0 }?.let { "${it}ch" },
                if (isDefault == true) "Default" else null,
                if (isForced == true) "Forced" else null,
            ).joinToString(" • ").takeIf { it.isNotBlank() }

        private fun ProbeStream.toSubtitleSummary(): String? =
            listOfNotNull(
                title?.takeIf { it.isNotBlank() } ?: language?.takeIf { it.isNotBlank() },
                codecName?.takeIf { it.isNotBlank() }?.uppercase(),
                if (isDefault == true) "Default" else null,
                if (isForced == true) "Forced" else null,
            ).joinToString(" • ").takeIf { it.isNotBlank() }

        private fun formatResolutionBadge(
            width: Int?,
            height: Int?,
        ): String? =
            when {
                width != null && width >= 3800 || height != null && height >= 2000 -> "4K"
                height != null && height >= 1000 || width != null && width >= 1900 -> "1080p"
                height != null && height >= 700 || width != null && width >= 1200 -> "720p"
                height != null && height > 0 -> "${height}p"
                else -> null
            }

        private fun formatBitRate(bps: Int): String =
            if (bps >= 1_000_000) {
                String.format(java.util.Locale.ROOT, "%.1f Mbps", bps / 1_000_000.0)
            } else {
                "${bps / 1_000} kbps"
            }

        private suspend fun fetchSeries(
            seriesId: String,
            baseUrl: String,
        ): Result<MediaDetail> {
            val api =
                serviceFactory.createAuthenticatedService(TvSeriesDetailApi::class.java)
                    ?: return Result.failure(UserFacingException(R.string.error_no_server_configured))
            val response = api.getSeriesDetail(seriesId)
            if (!response.isSuccessful) {
                return SenjyaNetworkErrorMapper.httpResult(response.code())
            }
            val series = response.body() ?: return Result.failure(IOException("Empty response"))
            val seasons =
                series.seasons.orEmpty().map { s ->
                    SeasonInfo(
                        id = s.id,
                        seasonNumber = s.seasonNumber,
                        title = s.title,
                        episodeCount = s.episodeCount ?: 0,
                        posterUrl =
                            ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, s.poster?.url)
                                ?: ImageUrlResolver.fromImageId(baseUrl, s.poster?.id),
                    )
                }
            return Result.success(
                MediaDetail.Series(
                    id = series.id,
                    title = series.title,
                    year = series.year,
                    overview = series.overview,
                    genres = series.genres.orEmpty(),
                    posterUrl =
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, series.poster?.url)
                            ?: ImageUrlResolver.fromImageId(baseUrl, series.poster?.id),
                    backdropUrl =
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, series.backdrop?.url, width = 1920)
                            ?: ImageUrlResolver.fromImageId(baseUrl, series.backdrop?.id, width = 1920),
                    seasons = seasons,
                    cast =
                        series.people
                            .orEmpty()
                            .take(8)
                            .map { it.name },
                    castMembers =
                        series.people
                            .orEmpty()
                            .sortedBy { it.ordering ?: Int.MAX_VALUE }
                            .map {
                                CastMember(
                                    id = it.id,
                                    name = it.name,
                                    role = it.role.takeIf { r -> r.isNotBlank() },
                                    character = it.character?.takeIf { c -> c.isNotBlank() },
                                    avatarUrl =
                                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, it.image?.url, width = 185)
                                            ?: ImageUrlResolver.fromImageId(baseUrl, it.image?.id, width = 185),
                                )
                            },
                    isFavorite = series.watchState.favorite == true,
                    watched = series.watchState.watched == true,
                    libraryId = series.libraryId,
                ),
            )
        }

        private interface TvSeriesDetailApi {
            @GET("api/v1/series/{series_id}")
            suspend fun getSeriesDetail(
                @Path("series_id") seriesId: String,
            ): Response<SeriesDetail>
        }

        private suspend fun fetchAlbum(
            albumId: String,
            baseUrl: String,
        ): Result<MediaDetail> {
            val api =
                serviceFactory.createAuthenticatedService(MusicApi::class.java)
                    ?: return Result.failure(UserFacingException(R.string.error_no_server_configured))
            val response = api.getAlbumDetailApiV1AlbumsAlbumIdGet(albumId)
            if (!response.isSuccessful) {
                return SenjyaNetworkErrorMapper.httpResult(response.code())
            }
            val album = response.body() ?: return Result.failure(IOException("Empty response"))
            val tracks =
                album.discs.orEmpty().flatMap { disc ->
                    disc.tracks.orEmpty().map { track ->
                        TrackInfo(
                            id = track.id,
                            trackNumber = track.trackNumber ?: 0,
                            title = track.title,
                            durationSeconds = track.durationSeconds?.toInt(),
                            discNumber = disc.discNumber,
                        )
                    }
                }
            return Result.success(
                MediaDetail.Album(
                    id = album.id,
                    title = album.title,
                    artistName = album.artistName,
                    year = album.year,
                    genres = album.genres.orEmpty(),
                    posterUrl =
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, album.poster?.url)
                            ?: ImageUrlResolver.fromImageId(baseUrl, album.poster?.id),
                    tracks = tracks,
                    isFavorite = album.watchState?.favorite == true,
                ),
            )
        }

        private suspend fun fetchBook(
            bookId: String,
            baseUrl: String,
        ): Result<MediaDetail> {
            val api =
                serviceFactory.createAuthenticatedService(BooksApi::class.java)
                    ?: return Result.failure(UserFacingException(R.string.error_no_server_configured))
            val response = api.getBookDetailApiV1BooksBookIdGet(bookId)
            if (!response.isSuccessful) {
                return SenjyaNetworkErrorMapper.httpResult(response.code())
            }
            val book = response.body() ?: return Result.failure(IOException("Empty response"))
            return Result.success(
                MediaDetail.Book(
                    id = book.id,
                    title = book.title,
                    authorName = book.author?.name,
                    seriesName = book.series?.name,
                    year = book.year,
                    overview = book.overview,
                    formats = book.formats.orEmpty(),
                    pageCount = book.pageCount,
                    publisher = book.publisher,
                    coverUrl = ImageUrlResolver.fromImageId(baseUrl, book.coverImageId),
                    progressPercent = book.progress?.percentage?.toDouble(),
                    isFavorite = false,
                    watched = book.progress?.completed == true,
                    libraryId = book.libraryId,
                ),
            )
        }
    }
