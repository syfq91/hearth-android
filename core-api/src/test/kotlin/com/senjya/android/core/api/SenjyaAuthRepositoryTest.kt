package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.AuthApi
import com.senjya.android.core.model.AuthState
import com.senjya.android.core.model.AuthTokens
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class SenjyaAuthRepositoryTest {
    @Test
    fun `session expiry event clears tokens and transitions to Unauthenticated`() =
        runBlocking {
            val bus = SessionExpiryBus()
            val tokenStore =
                InMemoryTokenStore(
                    AuthTokens(accessToken = "access", refreshToken = "refresh", expiresAtEpochMs = 0L),
                )
            val repo =
                SenjyaAuthRepository(
                    serverConfigStore = InMemoryServerConfigStore(ServerConfig("https://example.com", false)),
                    tokenStore = tokenStore,
                    baseOkHttpClient = OkHttpClient(),
                    sessionExpiryBus = bus,
                    catalogCache = NoOpCatalogCache,
                    ioDispatcher = Dispatchers.IO,
                )

            // Collector subscribes asynchronously on IO; re-notify until it lands.
            withTimeout(5_000) {
                while (repo.authState.value != AuthState.Unauthenticated) {
                    bus.notifyExpired()
                    delay(25)
                }
            }
            assertNull(tokenStore.getTokens())
        }

    @Test
    fun `blank credentials return ValidationError`() =
        runTest {
            val repo =
                SenjyaAuthRepository(
                    serverConfigStore = InMemoryServerConfigStore(ServerConfig("https://example.com", false)),
                    tokenStore = InMemoryTokenStore(),
                    baseOkHttpClient = OkHttpClient(),
                    catalogCache = NoOpCatalogCache,
                    ioDispatcher = Dispatchers.IO,
                )
            val result = repo.login("  ", "")
            assertTrue(result is LoginResult.ValidationError)
        }

    @Test
    fun `logout clears local session immediately even when server is slow and revokes with snapshotted token`() =
        runBlocking {
            val server = MockWebServer()
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBodyDelay(2, TimeUnit.SECONDS),
            )
            server.start()
            try {
                val baseUrl = server.url("/").toString().trimEnd('/')
                val tokenStore =
                    InMemoryTokenStore(
                        AuthTokens(
                            accessToken = "snapshotted-access",
                            refreshToken = "snapshotted-refresh",
                            // Already expired so a proactive refresh client would block/fail.
                            expiresAtEpochMs = 1L,
                        ),
                    )
                val repo =
                    SenjyaAuthRepository(
                        serverConfigStore = InMemoryServerConfigStore(ServerConfig(baseUrl, allowCleartext = true)),
                        tokenStore = tokenStore,
                        baseOkHttpClient = OkHttpClient(),
                        catalogCache = NoOpCatalogCache,
                        ioDispatcher = Dispatchers.IO,
                    )

                val startMs = System.currentTimeMillis()
                repo.logout()
                val elapsedMs = System.currentTimeMillis() - startMs

                assertNull(tokenStore.getTokens())
                assertEquals(AuthState.Unauthenticated, repo.authState.value)
                assertTrue("Expected instant local logout, took ${elapsedMs}ms", elapsedMs < 1_000L)

                repo.awaitPendingLogout()
                val recorded = server.takeRequest(5, TimeUnit.SECONDS)
                assertNotNull(recorded)
                assertEquals("/api/v1/auth/logout", recorded?.path)
                assertEquals("Bearer snapshotted-access", recorded?.getHeader("Authorization"))
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `live server login, restore, auto-refresh on expired access token, and logout`() =
        runTest {
            val url = System.getProperty("senjya.test.url")?.takeIf { it.isNotBlank() }
            val user = System.getProperty("senjya.test.user")?.takeIf { it.isNotBlank() }
            val password = System.getProperty("senjya.test.password")?.takeIf { it.isNotBlank() }
            assumeTrue(
                "Set -Dsenjya.test.url, -Dsenjya.test.user, -Dsenjya.test.password to run live auth test",
                url != null && user != null && password != null,
            )
            if (url == null || user == null || password == null) return@runTest

            val serverConfigStore =
                InMemoryServerConfigStore(
                    ServerConfig(
                        baseUrl = url.trimEnd('/'),
                        allowCleartext = url.startsWith("http://", ignoreCase = true),
                    ),
                )
            val tokenStore = InMemoryTokenStore()
            val client = OkHttpClient()

            val repo =
                SenjyaAuthRepository(serverConfigStore, tokenStore, client, catalogCache = NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            // 1. Login with valid credentials
            val loginResult = repo.login(user, password)
            assertTrue("Expected LoginResult.Success, got $loginResult", loginResult is LoginResult.Success)
            val initialTokens = tokenStore.getTokens()
            assertNotNull(initialTokens)
            assertTrue(repo.authState.value is AuthState.Authenticated)

            // 2. Simulate app restart with a fresh repository sharing the persisted stores
            val restartedRepo =
                SenjyaAuthRepository(serverConfigStore, tokenStore, client, catalogCache = NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            restartedRepo.restoreSession()
            assertTrue(restartedRepo.authState.value is AuthState.Authenticated)

            // 3. Simulate expired access token -> TokenAuthenticator must refresh automatically
            tokenStore.saveTokens(
                AuthTokens(
                    accessToken = "expired-access-token",
                    refreshToken = initialTokens!!.refreshToken,
                    expiresAtEpochMs = 0L,
                ),
            )
            restartedRepo.restoreSession()
            assertTrue(restartedRepo.authState.value is AuthState.Authenticated)
            val rotatedTokens = tokenStore.getTokens()
            assertNotNull(rotatedTokens)
            assertNotEquals("expired-access-token", rotatedTokens?.accessToken)
            assertNotEquals(initialTokens.refreshToken, rotatedTokens?.refreshToken)

            // 4. Logout clears tokens and transitions to Unauthenticated
            val refreshBeforeLogout = rotatedTokens!!.refreshToken
            restartedRepo.logout()
            assertNull(tokenStore.getTokens())
            assertEquals(AuthState.Unauthenticated, restartedRepo.authState.value)
            restartedRepo.awaitPendingLogout()

            // 5. Logout must also revoke the refresh-token family server-side:
            // presenting the pre-logout refresh token can no longer mint tokens.
            val refreshApi =
                SenjyaServiceFactory(
                    serverConfigStore = serverConfigStore,
                    tokenStore = tokenStore,
                    baseOkHttpClient = client,
                    sessionExpiryBus = SessionExpiryBus(),
                ).createUnauthenticatedService(url.trimEnd('/'), AuthApi::class.java)
            val reuse =
                refreshApi.refreshApiV1AuthRefreshPost(
                    com.senjya.android.core.api.generated.models
                        .RefreshRequest(refreshBeforeLogout),
                )
            assertEquals(401, reuse.code())
        }

    @Test
    fun `live server invalid credentials return InvalidCredentials`() =
        runTest {
            val url = System.getProperty("senjya.test.url")?.takeIf { it.isNotBlank() }
            assumeTrue("Set -Dsenjya.test.url to run live auth test", url != null)
            if (url == null) return@runTest

            val serverConfigStore =
                InMemoryServerConfigStore(
                    ServerConfig(
                        baseUrl = url.trimEnd('/'),
                        allowCleartext = url.startsWith("http://", ignoreCase = true),
                    ),
                )
            val tokenStore = InMemoryTokenStore()
            val repo =
                SenjyaAuthRepository(
                    serverConfigStore,
                    tokenStore,
                    OkHttpClient(),
                    catalogCache = NoOpCatalogCache,
                    ioDispatcher = Dispatchers.IO,
                )

            val result = repo.login("testuser", "wrong-password-123")
            assertEquals(LoginResult.InvalidCredentials, result)
            assertNull(tokenStore.getTokens())
        }
}
