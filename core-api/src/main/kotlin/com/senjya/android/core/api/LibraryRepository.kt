package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.LibrariesApi
import com.senjya.android.core.model.Library
import com.senjya.android.core.model.LibraryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches user-accessible Senjya libraries.
 */
interface LibraryRepository {
    suspend fun getCachedLibraries(): List<Library>? = null

    suspend fun getLibraries(): Result<List<Library>>
}

@Singleton
class SenjyaLibraryRepository
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
        private val catalogCache: CatalogCache,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : LibraryRepository {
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
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(LibrariesApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.listLibrariesApiV1LibrariesGet()
                    if (!response.isSuccessful) {
                        return@withContext SenjyaNetworkErrorMapper.httpResult(
                            response.code(),
                            R.string.error_http_detail_format,
                            response.code(),
                            response.message(),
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
                    SenjyaNetworkErrorMapper.failure(e)
                }
            }
    }
