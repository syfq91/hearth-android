package com.senjya.android.core.api

import com.senjya.android.core.model.LibraryType
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SenjyaLibraryItemsRepositoryTest {
    @Test
    fun `live server pages through media and book libraries`() =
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
            val loginResult = authRepo.login(user, password)
            assertTrue("Login failed: $loginResult", loginResult is LoginResult.Success)

            val factory = SenjyaServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val libraries = SenjyaLibraryRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO).getLibraries().getOrThrow()
            val itemsRepo = SenjyaLibraryItemsRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            val bookLibrary = libraries.firstOrNull { it.type == LibraryType.BOOK }
            if (bookLibrary != null) {
                val page1 = itemsRepo.getItemsPage(bookLibrary, limit = 5).getOrThrow()
                assertTrue("Expected book items in ${bookLibrary.name}", page1.items.isNotEmpty())
                if (page1.hasMore) {
                    val page2 = itemsRepo.getItemsPage(bookLibrary, offset = page1.items.size, limit = 5).getOrThrow()
                    assertTrue(page2.items.isNotEmpty())
                }
            }

            val mediaLibrary = libraries.firstOrNull { it.type != LibraryType.BOOK }
            if (mediaLibrary != null) {
                val page1 = itemsRepo.getItemsPage(mediaLibrary, limit = 5).getOrThrow()
                assertTrue("Expected items in ${mediaLibrary.name}", page1.items.isNotEmpty())
            }

            authRepo.logout()
        }
}
