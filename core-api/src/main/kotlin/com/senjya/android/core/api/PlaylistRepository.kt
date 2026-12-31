package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.PlaylistsApi
import com.senjya.android.core.api.generated.models.TrackSummary
import com.senjya.android.core.model.MusicPlaylist
import com.senjya.android.core.model.MusicPlaylistDetail
import com.senjya.android.core.model.MusicTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * User playlists (`/api/v1/playlists`), mapped to music for playback
 * surfaces such as Android Auto. Non-music playlist items are dropped.
 */
interface PlaylistRepository {
    suspend fun getPlaylists(): Result<List<MusicPlaylist>>

    suspend fun getPlaylist(playlistId: String): Result<MusicPlaylistDetail>
}

@Singleton
class SenjyaPlaylistRepository
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
    ) : PlaylistRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getPlaylists(): Result<List<MusicPlaylist>> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(PlaylistsApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response = api.listPlaylistsApiV1PlaylistsGet()
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val playlists =
                        response
                            .body()
                            .orEmpty()
                            .map {
                                MusicPlaylist(
                                    id = it.id,
                                    name = it.name,
                                    itemCount = it.itemCount ?: 0,
                                )
                            }
                    Result.success(playlists)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getPlaylist(playlistId: String): Result<MusicPlaylistDetail> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(PlaylistsApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response = api.getPlaylistApiV1PlaylistsPlaylistIdGet(playlistId)
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(response.code())
                    }
                    val detail =
                        response.body() ?: return@withContext Result.failure(IOException("Empty response"))
                    val tracks =
                        detail
                            .items
                            .orEmpty()
                            .sortedBy { it.position }
                            .mapNotNull { it.track }
                            .map { it.toMusicTrack(baseUrl) }
                    Result.success(
                        MusicPlaylistDetail(
                            id = detail.id,
                            name = detail.name,
                            tracks = tracks,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }

        private fun TrackSummary.toMusicTrack(baseUrl: String): MusicTrack {
            val artworkUrl =
                ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                    ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id)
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
                streamUrl = resolveStreamUrl(baseUrl, streamUrl),
                artworkUrl = artworkUrl,
            )
        }
    }
