package com.hearth.android.core.api

import com.hearth.android.core.model.AuthTokens
import com.hearth.android.core.model.ServerConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInterceptorTest {
    private val tokens =
        InMemoryTokenStore().apply {
            saveTokens(
                AuthTokens(
                    accessToken = "secret-token",
                    refreshToken = "refresh-token",
                    expiresAtEpochMs = Long.MAX_VALUE,
                    persistent = true,
                ),
            )
        }

    private fun client(config: ServerConfig?): OkHttpClient =
        OkHttpClient
            .Builder()
            .addInterceptor(AuthInterceptor(tokens) { config })
            .build()

    @Test
    fun `token is attached to the configured server origin`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200))
        server.start()
        try {
            val config =
                ServerConfig(
                    baseUrl = server.url("/").toString().trimEnd('/'),
                    allowCleartext = true,
                )
            val request = Request.Builder().url(server.url("/api/v1/libraries")).build()
            client(config).newCall(request).execute().use { response ->
                assertEquals(200, response.code)
            }
            val recorded = server.takeRequest()
            assertEquals("Bearer secret-token", recorded.getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `token is not attached to a foreign host`() {
        val configured = MockWebServer()
        val foreign = MockWebServer()
        configured.start()
        foreign.enqueue(MockResponse().setResponseCode(200))
        foreign.start()
        try {
            val config =
                ServerConfig(
                    baseUrl = configured.url("/").toString().trimEnd('/'),
                    allowCleartext = true,
                )
            val request = Request.Builder().url(foreign.url("/api/v1/images/abc")).build()
            client(config).newCall(request).execute().use { response ->
                assertEquals(200, response.code)
            }
            val recorded = foreign.takeRequest()
            assertNull(recorded.getHeader("Authorization"))
        } finally {
            configured.shutdown()
            foreign.shutdown()
        }
    }

    @Test
    fun `token is not attached when no server is configured`() {
        val foreign = MockWebServer()
        foreign.enqueue(MockResponse().setResponseCode(200))
        foreign.start()
        try {
            val request = Request.Builder().url(foreign.url("/api/v1/libraries")).build()
            client(null).newCall(request).execute().use { response ->
                assertEquals(200, response.code)
            }
            val recorded = foreign.takeRequest()
            assertNull(recorded.getHeader("Authorization"))
        } finally {
            foreign.shutdown()
        }
    }

    @Test
    fun `proactive refresh runs before request when token is expiring soon`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200))
        server.start()
        try {
            val expiringStore =
                InMemoryTokenStore(
                    AuthTokens(
                        accessToken = "old-token",
                        refreshToken = "old-refresh",
                        expiresAtEpochMs = 100_000L,
                        persistent = true,
                    ),
                )
            var refreshCalls = 0
            val config =
                ServerConfig(
                    baseUrl = server.url("/").toString().trimEnd('/'),
                    allowCleartext = true,
                )
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor(
                        AuthInterceptor(
                            tokenStore = expiringStore,
                            proactiveRefresh = {
                                refreshCalls += 1
                                AuthTokens(
                                    accessToken = "new-token",
                                    refreshToken = "new-refresh",
                                    expiresAtEpochMs = 999_000L,
                                    persistent = true,
                                ).also { expiringStore.saveTokens(it) }
                            },
                            clock = { 80_000L },
                            refreshLeadTimeMs = 30_000L,
                            serverConfigProvider = { config },
                        ),
                    ).build()

            client.newCall(Request.Builder().url(server.url("/api/v1/home")).build()).execute().close()

            assertEquals(1, refreshCalls)
            assertEquals("Bearer new-token", server.takeRequest().getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `proactive refresh is skipped when token is still fresh`() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200))
        server.start()
        try {
            val freshStore =
                InMemoryTokenStore(
                    AuthTokens(
                        accessToken = "fresh-token",
                        refreshToken = "refresh",
                        expiresAtEpochMs = 200_000L,
                        persistent = true,
                    ),
                )
            var refreshCalls = 0
            val config =
                ServerConfig(
                    baseUrl = server.url("/").toString().trimEnd('/'),
                    allowCleartext = true,
                )
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor(
                        AuthInterceptor(
                            tokenStore = freshStore,
                            proactiveRefresh = {
                                refreshCalls += 1
                                null
                            },
                            clock = { 80_000L },
                            refreshLeadTimeMs = 30_000L,
                            serverConfigProvider = { config },
                        ),
                    ).build()

            client.newCall(Request.Builder().url(server.url("/api/v1/home")).build()).execute().close()

            assertEquals(0, refreshCalls)
            assertEquals("Bearer fresh-token", server.takeRequest().getHeader("Authorization"))
        } finally {
            server.shutdown()
        }
    }
}
