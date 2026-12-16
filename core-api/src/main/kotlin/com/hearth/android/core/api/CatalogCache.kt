package com.hearth.android.core.api

import com.hearth.android.core.model.MediaItemType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Disposable local cache for catalog responses and last-known user session.
 * All entries are scoped by server URL and cleared on logout or server change.
 */
interface CatalogCache {
    suspend fun <T> get(
        key: String,
        serverUrl: String,
        serializer: KSerializer<T>,
    ): T?

    suspend fun <T> put(
        key: String,
        serverUrl: String,
        serializer: KSerializer<T>,
        value: T,
    )

    suspend fun clearAll()
}

object CatalogCacheKeys {
    const val USER_SESSION = "user_session"
    const val LIBRARIES = "libraries"

    fun home(limit: Int): String = "home:limit=$limit"

    fun libraryItemsFirstPage(
        libraryId: String,
        limit: Int,
    ): String = "library_items:$libraryId:limit=$limit"

    fun detail(
        itemId: String,
        type: MediaItemType,
    ): String = "detail:${type.name}:$itemId"
}

/**
 * No-op cache used as default in unit tests that do not exercise caching.
 */
object NoOpCatalogCache : CatalogCache {
    override suspend fun <T> get(
        key: String,
        serverUrl: String,
        serializer: KSerializer<T>,
    ): T? = null

    override suspend fun <T> put(
        key: String,
        serverUrl: String,
        serializer: KSerializer<T>,
        value: T,
    ) = Unit

    override suspend fun clearAll() = Unit
}

@Singleton
class RoomCatalogCache
    @Inject
    constructor(
        private val dao: CatalogCacheDao,
    ) : CatalogCache {
        private val json =
            Json {
                ignoreUnknownKeys = true
            }

        override suspend fun <T> get(
            key: String,
            serverUrl: String,
            serializer: KSerializer<T>,
        ): T? {
            val entry = dao.get(cacheKey = key, serverUrl = serverUrl) ?: return null
            return try {
                json.decodeFromString(serializer, entry.payloadJson)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        override suspend fun <T> put(
            key: String,
            serverUrl: String,
            serializer: KSerializer<T>,
            value: T,
        ) {
            val payload = json.encodeToString(serializer, value)
            dao.upsert(
                CacheEntryEntity(
                    cacheKey = key,
                    serverUrl = serverUrl,
                    payloadJson = payload,
                    updatedAtMs = System.currentTimeMillis(),
                ),
            )
        }

        override suspend fun clearAll() {
            dao.clearAll()
        }
    }
