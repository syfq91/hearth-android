package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.PlaybackApi
import com.hearth.android.core.api.generated.models.PlaybackInfoRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class DirectPlayStream(
    val url: String,
    val title: String? = null,
)

/**
 * Resolves playback streams and syncs playback progress with the Hearth server.
 */
interface PlaybackRepository {
    suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream>
}

@Singleton
class HearthPlaybackRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
    ) : PlaybackRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getDirectPlayStream(itemId: String): Result<DirectPlayStream> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(PlaybackApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))

                    val response =
                        api.playbackInfoApiV1ItemsItemIdPlaybackInfoPost(
                            itemId = itemId,
                            playbackInfoRequest = PlaybackInfoRequest(),
                        )
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IOException("HTTP ${response.code()}"))
                    }
                    val body = response.body() ?: return@withContext Result.failure(IOException("Empty playback-info"))
                    val rawPath =
                        body.url ?: body.hlsUrl
                            ?: return@withContext Result.failure(IOException("No stream URL returned"))
                    val resolvedUrl = resolveStreamUrl(baseUrl, rawPath)
                    Result.success(DirectPlayStream(url = resolvedUrl))
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    Result.failure(e)
                }
            }
    }

internal fun resolveStreamUrl(
    baseUrl: String,
    urlOrPath: String,
): String {
    if (urlOrPath.startsWith("http://", ignoreCase = true) ||
        urlOrPath.startsWith("https://", ignoreCase = true)
    ) {
        return urlOrPath
    }
    val cleanBase = baseUrl.trimEnd('/')
    val cleanPath = if (urlOrPath.startsWith("/")) urlOrPath else "/$urlOrPath"
    return "$cleanBase$cleanPath"
}
