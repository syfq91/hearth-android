package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.LibrariesApi
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches user-accessible Hearth libraries.
 */
interface LibraryRepository {
    suspend fun getCachedLibraries(): List<Library>? = null

    suspend fun getLibraries(): Result<List<Library>>
}

@Singleton
class HearthLibraryRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
        private val catalogCache: CatalogCache = NoOpCatalogCache,
    ) : LibraryRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getCachedLibraries(): List<Library>? =
            withContext(ioDispatcher) {
                val baseUrl = serviceFactory.activeBaseUrl() ?: return@withContext null
                catalogCache.get(
                    key = CatalogCacheKeys.LIBRARIES,
                    serverUrl = baseUrl,
                    serializer = ListSerializer(Library.serializer()),
                )
            }

        override suspend fun getLibraries(): Result<List<Library>> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(LibrariesApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response = api.listLibrariesApiV1LibrariesGet()
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(
                            response.code(),
                            "HTTP ${response.code()}: ${response.message()}",
                        )
                    }
                    val libraries =
                        response.body().orEmpty().map { summary ->
                            Library(
                                id = summary.id,
                                name = summary.name,
                                type = LibraryType.fromApi(summary.type),
                            )
                        }
                    catalogCache.put(
                        key = CatalogCacheKeys.LIBRARIES,
                        serverUrl = baseUrl,
                        serializer = ListSerializer(Library.serializer()),
                        value = libraries,
                    )
                    Result.success(libraries)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }
    }
