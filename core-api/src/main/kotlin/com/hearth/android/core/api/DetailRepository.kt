package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.BooksApi
import com.hearth.android.core.api.generated.apis.ItemsApi
import com.hearth.android.core.api.generated.apis.MusicApi
import com.hearth.android.core.api.generated.apis.PlaybackApi
import com.hearth.android.core.api.generated.apis.ShowsApi
import com.hearth.android.core.api.generated.models.BookProgressRequest
import com.hearth.android.core.api.generated.models.FavoriteRequest
import com.hearth.android.core.api.generated.models.RatingRequest
import com.hearth.android.core.api.generated.models.SeriesDetail
import com.hearth.android.core.api.generated.models.WatchedRequest
import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.SeasonInfo
import com.hearth.android.core.model.TrackInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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

    /** Sets (`rating` 1–10) or clears (`null`) the caller's personal rating. */
    suspend fun setUserRating(
        itemId: String,
        rating: Int?,
    ): Result<Int?> = Result.success(rating)
}

@Singleton
class HearthDetailRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
    ) : DetailRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getDetail(
            itemId: String,
            type: MediaItemType,
        ): Result<MediaDetail> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))

                    when (type) {
                        MediaItemType.SERIES -> fetchSeries(itemId, baseUrl)
                        MediaItemType.ALBUM -> fetchAlbum(itemId, baseUrl)
                        MediaItemType.BOOK -> fetchBook(itemId, baseUrl)
                        else -> fetchItem(itemId, baseUrl)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getSeasonEpisodes(seasonId: String): Result<List<EpisodeInfo>> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(ShowsApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response = api.getSeasonDetailApiV1SeasonsSeasonIdGet(seasonId)
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(response.code())
                    }
                    val episodes =
                        response.body()?.episodes.orEmpty().map { ep ->
                            EpisodeInfo(
                                id = ep.id,
                                episodeNumber = ep.episodeNumber ?: 0,
                                title = ep.title,
                                overview = ep.overview,
                                runtimeSeconds = ep.runtimeSeconds,
                                watched = ep.watchState.watched == true,
                                positionMs = (ep.watchState.positionMs ?: 0).toLong().coerceAtLeast(0L),
                            )
                        }
                    Result.success(episodes)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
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
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response =
                        api.setFavoriteApiV1ItemsItemIdFavoritePost(
                            itemId = itemId,
                            favoriteRequest = FavoriteRequest(favorite = favorite),
                        )
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(response.code())
                    }
                    Result.success(response.body()?.favorite == true)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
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
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response =
                        api.setWatchedApiV1ItemsItemIdWatchedPost(
                            itemId = itemId,
                            watchedRequest = WatchedRequest(watched = watched),
                        )
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(response.code())
                    }
                    Result.success(response.body()?.watched ?: watched)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun setUserRating(
            itemId: String,
            rating: Int?,
        ): Result<Int?> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(PlaybackApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response =
                        api.setRatingApiV1ItemsItemIdRatingPut(
                            itemId = itemId,
                            ratingRequest = RatingRequest(rating = rating?.coerceIn(1, 10)),
                        )
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IOException("Set rating failed (HTTP ${response.code()})."),
                        )
                    }
                    Result.success(response.body()?.rating)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    Result.failure(e)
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
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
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
                        return@withContext HearthNetworkErrorMapper.httpResult(response.code())
                    }
                    Result.success(response.body()?.completed ?: read)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }

        private suspend fun fetchItem(
            itemId: String,
            baseUrl: String,
        ): Result<MediaDetail> {
            val api =
                serviceFactory.createAuthenticatedService(ItemsApi::class.java)
                    ?: return Result.failure(IllegalStateException("No server configured."))
            val response = api.getItemApiV1ItemsItemIdGet(itemId)
            if (!response.isSuccessful) {
                return HearthNetworkErrorMapper.httpResult(response.code())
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
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, item.backdrop?.url, width = 800)
                            ?: ImageUrlResolver.fromImageId(baseUrl, item.backdrop?.id, width = 800),
                    cast =
                        item.people
                            .orEmpty()
                            .take(8)
                            .map { it.name },
                    isFavorite = item.watchState.favorite == true,
                    watched = item.watchState.watched == true,
                    positionMs = (item.watchState.positionMs ?: 0).toLong().coerceAtLeast(0L),
                    userRating = item.watchState.rating,
                ),
            )
        }

        private suspend fun fetchSeries(
            seriesId: String,
            baseUrl: String,
        ): Result<MediaDetail> {
            val api =
                serviceFactory.createAuthenticatedService(TvSeriesDetailApi::class.java)
                    ?: return Result.failure(IllegalStateException("No server configured."))
            val response = api.getSeriesDetail(seriesId)
            if (!response.isSuccessful) {
                return HearthNetworkErrorMapper.httpResult(response.code())
            }
            val series = response.body() ?: return Result.failure(IOException("Empty response"))
            val seasons =
                series.seasons.orEmpty().map { s ->
                    SeasonInfo(
                        id = s.id,
                        seasonNumber = s.seasonNumber,
                        title = s.title,
                        episodeCount = s.episodeCount ?: 0,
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
                        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, series.backdrop?.url, width = 800)
                            ?: ImageUrlResolver.fromImageId(baseUrl, series.backdrop?.id, width = 800),
                    seasons = seasons,
                    cast =
                        series.people
                            .orEmpty()
                            .take(8)
                            .map { it.name },
                    isFavorite = series.watchState.favorite == true,
                    watched = series.watchState.watched == true,
                    userRating = series.watchState.rating,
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
                    ?: return Result.failure(IllegalStateException("No server configured."))
            val response = api.getAlbumDetailApiV1AlbumsAlbumIdGet(albumId)
            if (!response.isSuccessful) {
                return HearthNetworkErrorMapper.httpResult(response.code())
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
                            lyrics = track.lyrics,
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
                    userRating = album.watchState?.rating,
                ),
            )
        }

        private suspend fun fetchBook(
            bookId: String,
            baseUrl: String,
        ): Result<MediaDetail> {
            val api =
                serviceFactory.createAuthenticatedService(BooksApi::class.java)
                    ?: return Result.failure(IllegalStateException("No server configured."))
            val response = api.getBookDetailApiV1BooksBookIdGet(bookId)
            if (!response.isSuccessful) {
                return HearthNetworkErrorMapper.httpResult(response.code())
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
                ),
            )
        }
    }
