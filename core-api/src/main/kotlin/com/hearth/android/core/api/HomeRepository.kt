package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.HomeApi
import com.hearth.android.core.api.generated.apis.LibrariesApi
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.LibraryRecentlyAddedShelf
import com.hearth.android.core.model.LibraryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches Home screen shelves (continue watching, continue reading, favorites, recently added).
 *
 * Recently added shelves come from the composite `GET /home` overview, matching WebUI:
 * music libraries are excluded server-side from `recent_libraries` and surfaced separately
 * as albums-only `recent_albums` (no individual tracks).
 */
interface HomeRepository {
    suspend fun getCachedHomeShelves(limit: Int = 20): HomeShelves? = null

    suspend fun getHomeShelves(limit: Int = 20): Result<HomeShelves>
}

@Singleton
class HearthHomeRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
        private val catalogCache: CatalogCache = NoOpCatalogCache,
    ) : HomeRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getCachedHomeShelves(limit: Int): HomeShelves? =
            withContext(ioDispatcher) {
                val baseUrl = serviceFactory.activeBaseUrl() ?: return@withContext null
                catalogCache.get(
                    key = CatalogCacheKeys.home(limit),
                    serverUrl = baseUrl,
                    serializer = HomeShelves.serializer(),
                )
            }

        override suspend fun getHomeShelves(limit: Int): Result<HomeShelves> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(HomeApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))

                    coroutineScope {
                        // Favorites are grouped per library on the Favorites screen, so fetch
                        // the full server cap (100) instead of the home shelf limit; otherwise
                        // recently favorited items from one library can starve other libraries.
                        val overviewDeferred = async { api.homeOverviewApiV1HomeGet(limit = limit) }
                        val favDeferred = async { api.favoritesApiV1HomeFavoritesGet(limit = 100) }
                        val librariesDeferred =
                            async {
                                try {
                                    serviceFactory
                                        .createAuthenticatedService(LibrariesApi::class.java)
                                        ?.listLibrariesApiV1LibrariesGet()
                                        ?.takeIf { it.isSuccessful }
                                        ?.body()
                                        .orEmpty()
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (e: IOException) {
                                    emptyList()
                                }
                            }

                        val overviewResp = overviewDeferred.await()
                        val favResp = favDeferred.await()
                        val libraryNamesById = librariesDeferred.await().associate { it.id to it.name }

                        if (!overviewResp.isSuccessful) {
                            return@coroutineScope HearthNetworkErrorMapper.httpResult(overviewResp.code())
                        }
                        val overview =
                            overviewResp.body()
                                ?: return@coroutineScope Result.failure(IllegalStateException("Empty home response."))

                        val shelves =
                            HomeShelves(
                                continueWatching =
                                    overview.continueWatching.items.map {
                                        it.toMediaItemSummary(baseUrl, preferSeriesPoster = true)
                                    },
                                continueReading =
                                    overview.continueReading.items.map { it.toMediaItemSummary(baseUrl) },
                                nextUp =
                                    overview.nextUp.items.map { it.toMediaItemSummary(baseUrl) },
                                favorites =
                                    favResp
                                        .takeIf { it.isSuccessful }
                                        ?.body()
                                        ?.items
                                        .orEmpty()
                                        .map { item ->
                                            item.toMediaItemSummary(baseUrl).let { summary ->
                                                summary.copy(
                                                    libraryName = libraryNamesById[summary.libraryId],
                                                )
                                            }
                                        },
                                recentAlbums =
                                    overview.recentAlbums.map { it.toMediaItemSummary(baseUrl) },
                                recentlyAddedByLibrary =
                                    overview.recentLibraries.map { shelf ->
                                        LibraryRecentlyAddedShelf(
                                            libraryId = shelf.library.id,
                                            libraryName = shelf.library.name,
                                            libraryType = LibraryType.fromApi(shelf.library.type),
                                            items = shelf.shelf.items.map { it.toMediaItemSummary(baseUrl) },
                                        )
                                    },
                            )
                        catalogCache.put(
                            key = CatalogCacheKeys.home(limit),
                            serverUrl = baseUrl,
                            serializer = HomeShelves.serializer(),
                            value = shelves,
                        )
                        Result.success(shelves)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }
    }
