package com.hearth.android.core.api

import com.hearth.android.core.model.EpisodeInfo
import com.hearth.android.core.model.HomeShelves
import com.hearth.android.core.model.Library
import com.hearth.android.core.model.LibraryRecentlyAddedShelf
import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemSummary
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.PagedItems
import com.hearth.android.core.model.SeasonInfo
import com.hearth.android.core.model.TrackInfo
import com.hearth.android.core.model.UserSession
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogCacheTest {
    private val dao = FakeCatalogCacheDao()
    private val cache = RoomCatalogCache(dao)
    private val serverA = "https://hearth-a.local"
    private val serverB = "https://hearth-b.local"

    @Test
    fun `round-trips HomeShelves`() =
        runTest {
            val expected =
                HomeShelves(
                    continueWatching = listOf(MediaItemSummary("1", "Frieren", type = MediaItemType.SERIES)),
                    recentlyAddedByLibrary =
                        listOf(
                            LibraryRecentlyAddedShelf(
                                libraryId = "lib-1",
                                libraryName = "Anime",
                                libraryType = LibraryType.TV,
                                items = listOf(MediaItemSummary("2", "Dungeon Meshi", type = MediaItemType.SERIES)),
                            ),
                        ),
                )
            cache.put(CatalogCacheKeys.home(20), serverA, HomeShelves.serializer(), expected)
            val actual = cache.get(CatalogCacheKeys.home(20), serverA, HomeShelves.serializer())
            assertEquals(expected, actual)
        }

    @Test
    fun `round-trips Library list and PagedItems`() =
        runTest {
            val libraries = listOf(Library("lib-1", "Movies", LibraryType.MOVIE))
            cache.put(CatalogCacheKeys.LIBRARIES, serverA, ListSerializer(Library.serializer()), libraries)
            assertEquals(libraries, cache.get(CatalogCacheKeys.LIBRARIES, serverA, ListSerializer(Library.serializer())))

            val page =
                PagedItems(
                    items = listOf(MediaItemSummary("m-1", "Inception", type = MediaItemType.MOVIE)),
                    nextCursor = "cursor-2",
                    hasMore = true,
                    total = 100,
                )
            cache.put(CatalogCacheKeys.libraryItemsFirstPage("lib-1", 40), serverA, PagedItems.serializer(), page)
            assertEquals(page, cache.get(CatalogCacheKeys.libraryItemsFirstPage("lib-1", 40), serverA, PagedItems.serializer()))
        }

    @Test
    fun `round-trips all MediaDetail subtypes and UserSession`() =
        runTest {
            val details =
                listOf(
                    MediaDetail.Movie(id = "m1", title = "Movie", year = 2024, isFavorite = true),
                    MediaDetail.Series(
                        id = "s1",
                        title = "Series",
                        seasons = listOf(SeasonInfo("se1", 1, "Season 1", 12)),
                    ),
                    MediaDetail.Album(
                        id = "a1",
                        title = "Album",
                        tracks = listOf(TrackInfo("t1", 1, "Track 1", 180)),
                    ),
                    MediaDetail.Book(id = "b1", title = "Book", formats = listOf("epub"), progressPercent = 42.5),
                )
            details.forEach { detail ->
                val type =
                    when (detail) {
                        is MediaDetail.Movie -> MediaItemType.MOVIE
                        is MediaDetail.Series -> MediaItemType.SERIES
                        is MediaDetail.Album -> MediaItemType.ALBUM
                        is MediaDetail.Book -> MediaItemType.BOOK
                    }
                val key = CatalogCacheKeys.detail(detail.id, type)
                cache.put(key, serverA, MediaDetail.serializer(), detail)
                assertEquals(detail, cache.get(key, serverA, MediaDetail.serializer()))
            }

            val session = UserSession("u1", "alice", "admin")
            cache.put(CatalogCacheKeys.USER_SESSION, serverA, UserSession.serializer(), session)
            assertEquals(session, cache.get(CatalogCacheKeys.USER_SESSION, serverA, UserSession.serializer()))
            assertEquals(EpisodeInfo("e1", 1, "Pilot"), EpisodeInfo("e1", 1, "Pilot"))
        }

    @Test
    fun `returns null for different serverUrl, corrupt json, and after clearAll`() =
        runTest {
            val session = UserSession("u1", "alice", "user")
            cache.put(CatalogCacheKeys.USER_SESSION, serverA, UserSession.serializer(), session)
            assertNull(cache.get(CatalogCacheKeys.USER_SESSION, serverB, UserSession.serializer()))

            dao.upsert(CacheEntryEntity("bad", serverA, "{not valid json", 0L))
            assertNull(cache.get("bad", serverA, UserSession.serializer()))

            cache.clearAll()
            assertNull(cache.get(CatalogCacheKeys.USER_SESSION, serverA, UserSession.serializer()))
        }

    private class FakeCatalogCacheDao : CatalogCacheDao {
        private val entries = mutableMapOf<String, CacheEntryEntity>()

        override suspend fun get(
            cacheKey: String,
            serverUrl: String,
        ): CacheEntryEntity? = entries[cacheKey]?.takeIf { it.serverUrl == serverUrl }

        override suspend fun upsert(entity: CacheEntryEntity) {
            entries[entity.cacheKey] = entity
        }

        override suspend fun clearAll() {
            entries.clear()
        }
    }
}
