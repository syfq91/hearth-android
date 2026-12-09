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
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches Home screen shelves (continue watching, continue reading, favorites, recently added).
 */
interface HomeRepository {
    suspend fun getHomeShelves(limit: Int = 20): Result<HomeShelves>
}

@Singleton
class HearthHomeRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
    ) : HomeRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getHomeShelves(limit: Int): Result<HomeShelves> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(HomeApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val librariesApi =
                        serviceFactory.createAuthenticatedService(LibrariesApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))

                    coroutineScope {
                        val cwDeferred = async { api.continueWatchingApiV1HomeContinueWatchingGet(limit = limit) }
                        val crDeferred = async { api.continueReadingApiV1HomeContinueReadingGet(limit = limit) }
                        val favDeferred = async { api.favoritesApiV1HomeFavoritesGet(limit = limit) }
                        val recDeferred = async { api.recentlyAddedApiV1HomeRecentlyAddedGet(limit = limit) }
                        val librariesDeferred = async { librariesApi.listLibrariesApiV1LibrariesGet() }

                        val cw = cwDeferred.await()
                        val cr = crDeferred.await()
                        val fav = favDeferred.await()
                        val rec = recDeferred.await()
                        val librariesResp = librariesDeferred.await()

                        val firstError = listOf(cw, cr, fav, rec).firstOrNull { !it.isSuccessful }
                        if (firstError != null && listOf(cw, cr, fav, rec).all { !it.isSuccessful }) {
                            return@coroutineScope HearthNetworkErrorMapper.httpResult(firstError.code())
                        }

                        val libraries = librariesResp.takeIf { it.isSuccessful }?.body().orEmpty()
                        val recentlyAddedByLibrary =
                            libraries
                                .map { library ->
                                    async {
                                        val response =
                                            api.recentlyAddedApiV1HomeRecentlyAddedGet(
                                                libraryId = library.id,
                                                limit = limit,
                                            )
                                        val items =
                                            response
                                                .takeIf { it.isSuccessful }
                                                ?.body()
                                                ?.items
                                                .orEmpty()
                                                .map { it.toMediaItemSummary(baseUrl) }
                                        if (items.isEmpty()) {
                                            null
                                        } else {
                                            LibraryRecentlyAddedShelf(
                                                libraryId = library.id,
                                                libraryName = library.name,
                                                libraryType = LibraryType.fromApi(library.type),
                                                items = items,
                                            )
                                        }
                                    }
                                }.awaitAll()
                                .filterNotNull()

                        Result.success(
                            HomeShelves(
                                continueWatching =
                                    cw
                                        .takeIf { it.isSuccessful }
                                        ?.body()
                                        ?.items
                                        .orEmpty()
                                        .map { it.toMediaItemSummary(baseUrl) },
                                continueReading =
                                    cr
                                        .takeIf { it.isSuccessful }
                                        ?.body()
                                        ?.items
                                        .orEmpty()
                                        .map { it.toMediaItemSummary(baseUrl) },
                                favorites =
                                    fav
                                        .takeIf { it.isSuccessful }
                                        ?.body()
                                        ?.items
                                        .orEmpty()
                                        .map { it.toMediaItemSummary(baseUrl) },
                                recentlyAdded =
                                    rec
                                        .takeIf { it.isSuccessful }
                                        ?.body()
                                        ?.items
                                        .orEmpty()
                                        .map { it.toMediaItemSummary(baseUrl) },
                                recentlyAddedByLibrary = recentlyAddedByLibrary,
                            ),
                        )
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }
    }
