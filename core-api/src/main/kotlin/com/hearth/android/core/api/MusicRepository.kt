package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.MusicApi
import com.hearth.android.core.api.generated.models.TrackSummary
import com.hearth.android.core.model.MusicAlbum
import com.hearth.android.core.model.MusicTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves albums and tracks into playable [MusicTrack] models with absolute stream URLs.
 */
interface MusicRepository {
    suspend fun getAlbum(albumId: String): Result<MusicAlbum>

    suspend fun getTrack(trackId: String): Result<MusicTrack>
}

@Singleton
class HearthMusicRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
    ) : MusicRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getAlbum(albumId: String): Result<MusicAlbum> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response = api.getAlbumDetailApiV1AlbumsAlbumIdGet(albumId)
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(response.code())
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
                    HearthNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getTrack(trackId: String): Result<MusicTrack> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(MusicApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response = api.getTrackDetailApiV1TracksTrackIdGet(trackId)
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(response.code())
                    }
                    val track = response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    val albumArtwork =
                        track.albumId?.let { id ->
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
                    Result.success(
                        MusicTrack(
                            id = track.id,
                            title = track.title,
                            albumId = track.albumId,
                            albumTitle = track.albumTitle,
                            artistId = track.artistId,
                            artistName = track.artistName,
                            discNumber = track.discNumber,
                            trackNumber = track.trackNumber,
                            durationMs =
                                track.durationSeconds
                                    ?.toDouble()
                                    ?.times(1000.0)
                                    ?.toLong() ?: 0L,
                            streamUrl = resolveStreamUrl(baseUrl, track.streamUrl),
                            artworkUrl = albumArtwork,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }

        private fun TrackSummary.toMusicTrack(
            baseUrl: String,
            artworkUrl: String?,
        ): MusicTrack =
            MusicTrack(
                id = id,
                title = title,
                albumId = albumId,
                albumTitle = albumTitle,
                artistId = artistId,
                artistName = artistName,
                discNumber = discNumber,
                trackNumber = trackNumber,
                durationMs = durationSeconds?.toDouble()?.times(1000.0)?.toLong() ?: 0L,
                streamUrl = resolveStreamUrl(baseUrl, streamUrl),
                artworkUrl = artworkUrl,
            )
    }
