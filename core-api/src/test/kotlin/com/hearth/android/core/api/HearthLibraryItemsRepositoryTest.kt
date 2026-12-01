package com.hearth.android.core.api

import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthLibraryItemsRepositoryTest {
    @Test
    fun `live server pages through media and book libraries`() =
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
            val loginResult = authRepo.login(user, password)
            assertTrue("Login failed: $loginResult", loginResult is LoginResult.Success)

            val factory = HearthServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val libraries = HearthLibraryRepository(factory).getLibraries().getOrThrow()
            val itemsRepo = HearthLibraryItemsRepository(factory)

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
