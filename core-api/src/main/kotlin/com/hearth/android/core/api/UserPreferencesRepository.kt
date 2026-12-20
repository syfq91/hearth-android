package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.UsersApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches server-side user playback preferences to seed app defaults.
 */
interface UserPreferencesRepository {
    suspend fun syncServerDefaults(): Result<Unit>
}

class NoOpUserPreferencesRepository : UserPreferencesRepository {
    override suspend fun syncServerDefaults(): Result<Unit> = Result.success(Unit)
}

@Singleton
class HearthUserPreferencesRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
        private val playbackPreferencesStore: PlaybackPreferencesStore,
    ) : UserPreferencesRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun syncServerDefaults(): Result<Unit> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(UsersApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("Not configured"))
                    val response = api.getMyPreferencesApiV1UsersMePreferencesGet()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IOException("HTTP ${response.code()}"))
                    }
                    val body =
                        response.body()
                            ?: return@withContext Result.failure(IOException("Empty preferences response"))
                    playbackPreferencesStore.applyServerDefaults(
                        audioLanguage = body.preferredAudioLanguage,
                        subtitleLanguage = body.preferredSubtitleLanguage,
                        subtitleMode = SubtitleMode.fromWireValue(body.subtitleMode),
                    )
                    Result.success(Unit)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    Result.failure(e)
                }
            }
    }
