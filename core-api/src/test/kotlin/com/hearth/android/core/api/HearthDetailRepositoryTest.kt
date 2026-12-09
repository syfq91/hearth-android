package com.hearth.android.core.api

import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MediaItemType
import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthDetailRepositoryTest {
    @Test
    fun `live server returns details for movie, series, album, and book`() =
        runTest {
            val url = System.getProperty("hearth.test.url")?.takeIf { it.isNotBlank() }
            val user = System.getProperty("hearth.test.user")?.takeIf { it.isNotBlank() }
            val password = System.getProperty("hearth.test.password")?.takeIf { it.isNotBlank() }
            assumeTrue(
                "Set -Dhearth.test.url, -Dhearth.test.user, -Dhearth.test.password",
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
            val authRepo = HearthAuthRepository(serverStore, tokenStore, client)
            assertTrue(authRepo.login(user, password) is LoginResult.Success)

            val factory = HearthServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val libraries = HearthLibraryRepository(factory).getLibraries().getOrThrow()
            val itemsRepo = HearthLibraryItemsRepository(factory)
            val detailRepo = HearthDetailRepository(factory)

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

                    // Personal rating round-trip (and restore afterwards)
                    val originalRating = detail.userRating
                    val rated = detailRepo.setUserRating(detail.id, 7).getOrThrow()
                    assertTrue(rated == 7)
                    val ratedDetail = detailRepo.getDetail(item.id, item.type).getOrThrow()
                    assertTrue(ratedDetail.userRating == 7)
                    val cleared = detailRepo.setUserRating(detail.id, originalRating).getOrThrow()
                    assertTrue(cleared == originalRating)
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
