package com.senjya.android.core.api

import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class SenjyaLibraryRepositoryTest {
    @Test
    fun `unconfigured server returns failure`() =
        runTest {
            val factory =
                SenjyaServiceFactory(
                    serverConfigStore = InMemoryServerConfigStore(null),
                    tokenStore = InMemoryTokenStore(),
                    baseOkHttpClient = OkHttpClient(),
                    sessionExpiryBus = SessionExpiryBus(),
                )
            val repo = SenjyaLibraryRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            val result = repo.getLibraries()
            assertTrue(result.isFailure)
        }

    @Test
    fun `live server returns libraries for authenticated user`() =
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
            assertTrue("Login failed: $loginResult", loginResult is com.senjya.android.core.model.LoginResult.Success)

            val factory = SenjyaServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val repo = SenjyaLibraryRepository(factory, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            val librariesResult = repo.getLibraries()
            assertTrue("Expected success, got $librariesResult", librariesResult.isSuccess)
            val libraries = librariesResult.getOrThrow()
            assertTrue("Expected non-empty libraries", libraries.isNotEmpty())

            authRepo.logout()
        }
}
