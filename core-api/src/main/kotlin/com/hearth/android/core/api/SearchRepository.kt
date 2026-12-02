package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.SearchApi
import com.hearth.android.core.model.PersonResult
import com.hearth.android.core.model.SearchResults
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Unified search across all accessible Hearth libraries and cast/people.
 */
interface SearchRepository {
    suspend fun search(
        query: String,
        limitPerType: Int = 10,
    ): Result<SearchResults>
}

@Singleton
class HearthSearchRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
    ) : SearchRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun search(
            query: String,
            limitPerType: Int,
        ): Result<SearchResults> {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                return Result.success(SearchResults())
            }
            return withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val api =
                        serviceFactory.createAuthenticatedService(SearchApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))

                    val response =
                        api.searchApiV1SearchGet(
                            q = trimmed,
                            type = null,
                            limitPerType = limitPerType,
                        )
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(response.code())
                    }
                    val body = response.body() ?: return@withContext Result.success(SearchResults())
                    Result.success(
                        SearchResults(
                            movies = body.movies.orEmpty().map { it.toMediaItemSummary(baseUrl) },
                            series = body.series.orEmpty().map { it.toMediaItemSummary(baseUrl) },
                            episodes = body.episodes.orEmpty().map { it.toMediaItemSummary(baseUrl) },
                            albums = body.albums.orEmpty().map { it.toMediaItemSummary(baseUrl) },
                            tracks = body.tracks.orEmpty().map { it.toMediaItemSummary(baseUrl) },
                            books = body.books.orEmpty().map { it.toMediaItemSummary(baseUrl) },
                            people =
                                body.people.orEmpty().map { person ->
                                    PersonResult(
                                        id = person.id,
                                        name = person.name,
                                    )
                                },
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }
        }
    }
