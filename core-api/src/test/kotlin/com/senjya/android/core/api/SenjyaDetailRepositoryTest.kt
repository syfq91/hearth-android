package com.senjya.android.core.api

import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.MediaDetail
import com.senjya.android.core.model.MediaItemType
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SenjyaDetailRepositoryTest {
    @Test
    fun `live server returns details for movie, series, album, and book`() =
        runTest {
            val url = System.getProperty("senjya.test.url")?.takeIf { it.isNotBlank() }
            val user = System.getProperty("senjya.test.user")?.takeIf { it.isNotBlank() }
            val password = System.getProperty("senjya.test.password")?.takeIf { it.isNotBlank() }
            assumeTrue(
                "Set -Dsenjya.test.url, -Dsenjya.test.user, -Dsenjya.test.password",
                url != null && user != null && password != null,
            )
            if (url == null || user == null || password == null) return@runTest

            val serverStore =
                InMemoryServerConfigStore(
                    ServerConfig(
                        baseUrl = url.trimEnd('/'),
                        allowCleartext = url.startsWith("http://", ignoreCase = true),
                    ),
                )
            val tokenStore = InMemoryTokenStore()
            val client = OkHttpClient()
            val authRepo =
                SenjyaAuthRepository(serverStore, tokenStore, client, catalogCache = NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            assertTrue(authRepo.login(user, password) is LoginResult.Success)

            val factory = SenjyaServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val libraries = SenjyaLibraryRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO).getLibraries().getOrThrow()
            val itemsRepo = SenjyaLibraryItemsRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            val detailRepo = SenjyaDetailRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            libraries.firstOrNull { it.type == LibraryType.MOVIE }?.let { lib ->
                val item =
                    itemsRepo
                        .getItemsPage(lib, limit = 1)
                        .getOrThrow()
                        .items
                        .firstOrNull()
                if (item != null) {
                    val detail = detailRepo.getDetail(item.id, item.type).getOrThrow()
                    assertTrue(detail is MediaDetail.Movie)

                    val originalFav = detail.isFavorite
                    val toggled = detailRepo.setFavorite(detail.id, !originalFav).getOrThrow()
                    assertTrue(toggled == !originalFav)
                    val refreshed = detailRepo.getDetail(item.id, item.type).getOrThrow()
                    assertTrue(refreshed.isFavorite == !originalFav)

                    // Restore original favorite state
                    detailRepo.setFavorite(detail.id, originalFav).getOrThrow()
                }
            }

            libraries.firstOrNull { it.type == LibraryType.TV }?.let { lib ->
                val item =
                    itemsRepo
                        .getItemsPage(lib, limit = 1)
                        .getOrThrow()
                        .items
                        .firstOrNull()
                if (item != null) {
                    val detail = detailRepo.getDetail(item.id, MediaItemType.SERIES).getOrThrow()
                    assertTrue(detail is MediaDetail.Series)
                    val firstSeason = (detail as MediaDetail.Series).seasons.firstOrNull()
                    if (firstSeason != null) {
                        val episodes = detailRepo.getSeasonEpisodes(firstSeason.id).getOrThrow()
                        assertTrue(episodes.isNotEmpty())
                    }
                }
            }

            libraries.firstOrNull { it.type == LibraryType.MUSIC }?.let { lib ->
                val item =
                    itemsRepo
                        .getItemsPage(lib, limit = 1)
                        .getOrThrow()
                        .items
                        .firstOrNull()
                if (item != null) {
                    val detail = detailRepo.getDetail(item.id, item.type).getOrThrow()
                    assertTrue(detail is MediaDetail.Album || detail is MediaDetail.Movie)
                }
            }

            libraries.firstOrNull { it.type == LibraryType.BOOK }?.let { lib ->
                val item =
                    itemsRepo
                        .getItemsPage(lib, limit = 1)
                        .getOrThrow()
                        .items
                        .firstOrNull()
                if (item != null) {
                    val detail = detailRepo.getDetail(item.id, MediaItemType.BOOK).getOrThrow()
                    assertTrue(detail is MediaDetail.Book)
                }
            }

            authRepo.logout()
        }
}
