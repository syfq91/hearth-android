package com.hearth.android.core.api

import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthLibraryRepositoryTest {
    @Test
    fun `unconfigured server returns failure`() =
        runTest {
            val factory =
                HearthServiceFactory(
                    serverConfigStore = InMemoryServerConfigStore(null),
                    tokenStore = InMemoryTokenStore(),
                    baseOkHttpClient = OkHttpClient(),
                    sessionExpiryBus = SessionExpiryBus(),
                )
            val repo = HearthLibraryRepository(factory)
            val result = repo.getLibraries()
            assertTrue(result.isFailure)
        }

    @Test
    fun `live server returns libraries for authenticated user`() =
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
            assertTrue("Login failed: $loginResult", loginResult is com.hearth.android.core.model.LoginResult.Success)

            val factory = HearthServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val repo = HearthLibraryRepository(factory)
            val librariesResult = repo.getLibraries()
            assertTrue("Expected success, got $librariesResult", librariesResult.isSuccess)
            val libraries = librariesResult.getOrThrow()
            assertTrue("Expected non-empty libraries", libraries.isNotEmpty())

            authRepo.logout()
        }
}
