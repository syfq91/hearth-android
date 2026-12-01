package com.hearth.android.core.api

import com.hearth.android.core.model.LibraryType
import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthPlaybackRepositoryTest {
    @Test
    fun `live server returns playback stream for movie item`() =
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
            val movieLib = libraries.firstOrNull { it.type == LibraryType.MOVIE }
            if (movieLib != null) {
                val item = HearthLibraryItemsRepository(factory).getItemsPage(movieLib, limit = 1).getOrThrow().items.firstOrNull()
                if (item != null) {
                    val stream = HearthPlaybackRepository(factory).getDirectPlayStream(item.id).getOrThrow()
                    assertTrue("Expected non-blank stream URL", stream.url.isNotBlank())
                }
            }

            authRepo.logout()
        }
}
