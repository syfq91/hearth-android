package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.BooksApi
import com.hearth.android.core.api.generated.apis.ItemsApi
import com.hearth.android.core.api.generated.models.AlbumSummary
import com.hearth.android.core.api.generated.models.BookListItem
import com.hearth.android.core.api.generated.models.ItemSummary
import com.hearth.android.core.api.generated.models.LibraryFolder
import com.hearth.android.core.api.generated.models.NextUpEpisode
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryFolderItem
import com.hearth.android.core.model.LibraryFolderListing
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.PagedItems
import com.hearth.android.core.model.formatEpisodeCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches paged items for any Hearth library type (movies, shows, music, books/comics).
 */
interface LibraryItemsRepository {
    suspend fun getCachedFirstPage(
        library: Library,
        limit: Int = 40,
    ): PagedItems? = null

    suspend fun getItemsPage(
        library: Library,
        cursor: String? = null,
        offset: Int = 0,
        limit: Int = 40,
    ): Result<PagedItems>

    suspend fun getFolders(
        library: Library,
        path: String? = null,
    ): Result<LibraryFolderListing> = Result.success(LibraryFolderListing(path = path.orEmpty()))

    suspend fun getFolderItemsPage(
        library: Library,
        folder: String?,
        cursor: String? = null,
        limit: Int = 40,
    ): Result<PagedItems> = getItemsPage(library = library, cursor = cursor, limit = limit)
}

@Singleton
class HearthLibraryItemsRepository
    @Inject
    constructor(
        private val serviceFactory: HearthServiceFactory,
        private val catalogCache: CatalogCache = NoOpCatalogCache,
    ) : LibraryItemsRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun getCachedFirstPage(
            library: Library,
            limit: Int,
        ): PagedItems? =
            withContext(ioDispatcher) {
                val baseUrl = serviceFactory.activeBaseUrl() ?: return@withContext null
                catalogCache.get(
                    key = CatalogCacheKeys.libraryItemsFirstPage(library.id, limit),
                    serverUrl = baseUrl,
                    serializer = PagedItems.serializer(),
                )
            }

        override suspend fun getItemsPage(
            library: Library,
            cursor: String?,
            offset: Int,
            limit: Int,
        ): Result<PagedItems> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))

                    val resultPage =
                        if (library.type == LibraryType.BOOK) {
                            val booksApi =
                                serviceFactory.createAuthenticatedService(BooksApi::class.java)
                                    ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                            val response =
                                booksApi.listBooksApiV1BooksGet(
                                    libraryId = library.id,
                                    limit = limit,
                                    offset = offset,
                                )
                            if (!response.isSuccessful) {
                                return@withContext HearthNetworkErrorMapper.httpResult(
                                    response.code(),
                                    "HTTP ${response.code()}: ${response.message()}",
                                )
                            }
                            val body = response.body()
                            val books = body?.items.orEmpty()
                            val total = body?.total ?: books.size
                            PagedItems(
                                items = books.map { it.toMediaItemSummary(baseUrl) },
                                nextCursor = null,
                                hasMore = (offset + books.size) < total,
                                total = total,
                            )
                        } else {
                            val itemsApi =
                                serviceFactory.createAuthenticatedService(ItemsApi::class.java)
                                    ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                            val response =
                                itemsApi.listLibraryItemsApiV1LibrariesLibraryIdItemsGet(
                                    libraryId = library.id,
                                    sort = null,
                                    limit = limit,
                                    cursor = cursor,
                                )
                            if (!response.isSuccessful) {
                                return@withContext HearthNetworkErrorMapper.httpResult(
                                    response.code(),
                                    "HTTP ${response.code()}: ${response.message()}",
                                )
                            }
                            val body = response.body()
                            val items = body?.items.orEmpty()
                            PagedItems(
                                items = items.map { it.toMediaItemSummary(baseUrl) },
                                nextCursor = body?.nextCursor,
                                hasMore = body?.hasMore == true,
                                total = body?.total,
                            )
                        }
                    if (cursor == null && offset == 0) {
                        catalogCache.put(
                            key = CatalogCacheKeys.libraryItemsFirstPage(library.id, limit),
                            serverUrl = baseUrl,
                            serializer = PagedItems.serializer(),
                            value = resultPage,
                        )
                    }
                    Result.success(resultPage)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getFolders(
            library: Library,
            path: String?,
        ): Result<LibraryFolderListing> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val itemsApi =
                        serviceFactory.createAuthenticatedService(ItemsApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response =
                        itemsApi.listLibraryFoldersApiV1LibrariesLibraryIdFoldersGet(
                            libraryId = library.id,
                            path = path?.takeIf { it.isNotEmpty() },
                        )
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(
                            response.code(),
                            "HTTP ${response.code()}: ${response.message()}",
                        )
                    }
                    val body = response.body()
                    Result.success(
                        LibraryFolderListing(
                            path = body?.path.orEmpty(),
                            parent = body?.parent,
                            folders = body?.folders.orEmpty().map { it.toLibraryFolderItem(baseUrl) },
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }

        override suspend fun getFolderItemsPage(
            library: Library,
            folder: String?,
            cursor: String?,
            limit: Int,
        ): Result<PagedItems> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val itemsApi =
                        serviceFactory.createAuthenticatedService(ItemsApi::class.java)
                            ?: return@withContext Result.failure(IllegalStateException("No server configured."))
                    val response =
                        itemsApi.listLibraryItemsApiV1LibrariesLibraryIdItemsGet(
                            libraryId = library.id,
                            sort = null,
                            limit = limit,
                            cursor = cursor,
                            folder = folder?.takeIf { it.isNotEmpty() },
                        )
                    if (!response.isSuccessful) {
                        return@withContext HearthNetworkErrorMapper.httpResult(
                            response.code(),
                            "HTTP ${response.code()}: ${response.message()}",
                        )
                    }
                    val body = response.body()
                    val items = body?.items.orEmpty()
                    Result.success(
                        PagedItems(
                            items = items.map { it.toMediaItemSummary(baseUrl) },
                            nextCursor = body?.nextCursor,
                            hasMore = body?.hasMore == true,
                            total = body?.total,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    HearthNetworkErrorMapper.failure(e)
                }
            }
    }

internal fun LibraryFolder.toLibraryFolderItem(baseUrl: String): LibraryFolderItem =
    LibraryFolderItem(
        name = name,
        path = path,
        itemCount = itemCount,
        imageUrl =
            ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id),
    )

internal fun ItemSummary.toMediaItemSummary(
    baseUrl: String,
    preferSeriesPoster: Boolean = false,
): MediaItemSummary {
    val itemType = MediaItemType.fromApi(type)
    val imageUrl =
        if (preferSeriesPoster) {
            ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, seriesPoster?.url)
                ?: ImageUrlResolver.fromImageId(baseUrl, seriesPoster?.id)
                ?: ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id)
        } else {
            ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
                ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id)
                ?: ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, seriesPoster?.url)
                ?: ImageUrlResolver.fromImageId(baseUrl, seriesPoster?.id)
        }
    val titleText =
        if (itemType == MediaItemType.EPISODE) {
            seriesTitle?.takeIf { it.isNotBlank() } ?: title
        } else {
            title
        }
    val subtitleText =
        when (itemType) {
            MediaItemType.SERIES -> episodeCount?.let { "$it episodes" } ?: year?.toString()
            MediaItemType.EPISODE -> formatEpisodeCode(seasonNumber, episodeNumber) ?: year?.toString()
            MediaItemType.ALBUM, MediaItemType.TRACK -> albumArtist ?: year?.toString()
            else -> year?.toString()
        }
    val runtime = runtimeSeconds
    val pos = watchState.positionMs
    val progress =
        if (runtime != null && runtime > 0 && pos != null && pos > 0) {
            (pos.toFloat() / (runtime * 1000f)).coerceIn(0f, 1f)
        } else {
            null
        }
    return MediaItemSummary(
        id = id,
        title = titleText,
        subtitle = subtitleText,
        type = itemType,
        year = year,
        imageUrl = imageUrl,
        isFavorite = watchState.favorite == true,
        watched = watchState.watched == true,
        progressFraction = progress,
        runtimeSeconds = runtime,
        albumId = albumId,
        libraryId = libraryId,
    )
}

internal fun NextUpEpisode.toMediaItemSummary(baseUrl: String): MediaItemSummary {
    val imageUrl =
        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, seriesPoster?.url)
            ?: ImageUrlResolver.fromImageId(baseUrl, seriesPoster?.id)
            ?: ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, still?.url)
            ?: ImageUrlResolver.fromImageId(baseUrl, still?.id)
    val runtime = runtimeSeconds
    val pos = watchState.positionMs
    val progress =
        if (runtime != null && runtime > 0 && pos != null && pos > 0) {
            (pos.toFloat() / (runtime * 1000f)).coerceIn(0f, 1f)
        } else {
            null
        }
    return MediaItemSummary(
        id = id,
        title = seriesTitle.takeIf { it.isNotBlank() } ?: title,
        subtitle = formatEpisodeCode(seasonNumber, episodeNumber),
        type = MediaItemType.EPISODE,
        imageUrl = imageUrl,
        isFavorite = watchState.favorite == true,
        watched = watchState.watched == true,
        progressFraction = progress,
        runtimeSeconds = runtime,
        libraryId = libraryId,
    )
}

internal fun AlbumSummary.toMediaItemSummary(baseUrl: String): MediaItemSummary {
    val imageUrl =
        ImageUrlResolver.fromRelativeOrAbsoluteUrl(baseUrl, poster?.url)
            ?: ImageUrlResolver.fromImageId(baseUrl, poster?.id)
    return MediaItemSummary(
        id = id,
        title = title,
        subtitle = artistName?.takeIf { it.isNotBlank() } ?: year?.toString(),
        type = MediaItemType.ALBUM,
        year = year,
        imageUrl = imageUrl,
        isFavorite = watchState?.favorite == true,
        watched = watchState?.watched == true,
    )
}

internal fun BookListItem.toMediaItemSummary(baseUrl: String): MediaItemSummary {
    val subtitleText = author?.name ?: formats?.joinToString(", ")?.uppercase()?.ifBlank { null }
    val progressFraction =
        progress
            ?.percentage
            ?.toFloat()
            ?.div(100f)
            ?.coerceIn(0f, 1f)
    return MediaItemSummary(
        id = id,
        title = title,
        subtitle = subtitleText,
        type = MediaItemType.BOOK,
        year = year,
        imageUrl = ImageUrlResolver.fromImageId(baseUrl, coverImageId),
        isFavorite = watchState?.favorite == true,
        watched = watchState?.watched == true,
        progressFraction = progressFraction,
        libraryId = libraryId,
    )
}
