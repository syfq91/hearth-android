package com.senjya.android.core.api

import com.senjya.android.core.model.ServerConnectionResult
import com.senjya.android.core.model.UrlValidationError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.IOException

class SenjyaServerConnectionRepositoryTest {
    private val store = InMemoryServerConfigStore()
    private val repository = SenjyaServerConnectionRepository(store, OkHttpClient(), NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

    @Test
    fun `invalid address returns InvalidUrl without saving`() =
        runTest {
            val result = repository.connect("   ", allowCleartext = false)
            assertEquals(ServerConnectionResult.InvalidUrl(UrlValidationError.EMPTY), result)
            assertNull(store.get())
        }

    @Test
    fun `http address without opt-in returns CleartextNotAllowed`() =
        runTest {
            val result = repository.connect("http://192.168.0.100:8009", allowCleartext = false)
            assertEquals(ServerConnectionResult.CleartextNotAllowed, result)
            assertNull(store.get())
        }

    @Test
    fun `unreachable address returns Unreachable`() =
        runTest {
            val result = repository.connect("http://127.0.0.1:1", allowCleartext = true)
            assertTrue("Expected Unreachable, got $result", result is ServerConnectionResult.Unreachable)
            assertNull(store.get())
        }

    @Test
    fun `bare host tries https first then falls back to http when cleartext is allowed`() =
        runTest {
            val attemptedUrls = mutableListOf<String>()
            val client =
                fakeProbeClient(attemptedUrls) { url ->
                    if (url.startsWith("https://")) {
                        throw IOException("TLS handshake failed")
                    }
                    null
                }
            val repo = SenjyaServerConnectionRepository(store, client, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            val result = repo.connect("192.168.0.100:8009", allowCleartext = true)

            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            val success = result as ServerConnectionResult.Success
            assertEquals("http://192.168.0.100:8009", success.info.baseUrl)
            assertEquals("http://192.168.0.100:8009", store.get()?.baseUrl)
            assertEquals(
                listOf(
                    "https://192.168.0.100:8009/api/v1/health",
                    "http://192.168.0.100:8009/api/v1/health",
                    "http://192.168.0.100:8009/api/v1/version",
                ),
                attemptedUrls,
            )
        }

    @Test
    fun `explicit https does not fall back to http`() =
        runTest {
            val attemptedUrls = mutableListOf<String>()
            val client =
                fakeProbeClient(attemptedUrls) { url ->
                    if (url.startsWith("https://")) {
                        throw IOException("TLS handshake failed")
                    }
                    null
                }
            val repo = SenjyaServerConnectionRepository(store, client, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            val result = repo.connect("https://192.168.0.100:8009", allowCleartext = true)

            assertTrue("Expected Unreachable, got $result", result is ServerConnectionResult.Unreachable)
            assertNull(store.get())
            assertEquals(listOf("https://192.168.0.100:8009/api/v1/health"), attemptedUrls)
        }

    @Test
    fun `bare host stops at https when https succeeds`() =
        runTest {
            val attemptedUrls = mutableListOf<String>()
            val client = fakeProbeClient(attemptedUrls) { null }
            val repo = SenjyaServerConnectionRepository(store, client, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            val result = repo.connect("senjya.example.com", allowCleartext = true)

            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            assertEquals("https://senjya.example.com", store.get()?.baseUrl)
            assertEquals(
                listOf(
                    "https://senjya.example.com/api/v1/health",
                    "https://senjya.example.com/api/v1/version",
                ),
                attemptedUrls,
            )
        }

    private fun fakeProbeClient(
        attemptedUrls: MutableList<String>,
        override: (String) -> Response?,
    ): OkHttpClient =
        OkHttpClient
            .Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val url = request.url.toString()
                attemptedUrls += url
                override(url)?.let { return@addInterceptor it }

                val bodyJson =
                    when {
                        url.endsWith("/api/v1/health") ->
                            """
                            {
                              "status": "ok",
                              "version": "1.2.3",
                              "database": {"status": "ok"},
                              "ffmpeg": {"status": "ok", "path": "/usr/bin/ffmpeg"},
                              "vaapi": {"status": "unavailable", "device": "/dev/dri/renderD128"}
                            }
                            """.trimIndent()
                        url.endsWith("/api/v1/version") ->
                            """{"name":"Senjya","version":"1.2.3","api_version":"1.0","python_version":"3.12"}"""
                        else -> "{}"
                    }
                Response
                    .Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(bodyJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }.build()

    @Test
    fun `invalid local address returns InvalidLocalUrl without saving`() =
        runTest {
            val result =
                repository.connect(
                    rawUrl = "https://senjya.example.com",
                    allowCleartext = true,
                    localRawUrl = "ftp://192.168.0.100",
                )
            assertEquals(
                ServerConnectionResult.InvalidLocalUrl(UrlValidationError.UNSUPPORTED_SCHEME),
                result,
            )
            assertNull(store.get())
        }

    @Test
    fun `local http address without opt-in returns CleartextNotAllowed`() =
        runTest {
            val result =
                repository.connect(
                    rawUrl = "https://senjya.example.com",
                    allowCleartext = false,
                    localRawUrl = "http://192.168.0.100:8009",
                )
            assertEquals(ServerConnectionResult.CleartextNotAllowed, result)
            assertNull(store.get())
        }

    @Test
    fun `connect saves primary and local addresses and probes both`() =
        runTest {
            val attemptedUrls = java.util.Collections.synchronizedList(mutableListOf<String>())
            val client = fakeProbeClient(attemptedUrls) { null }
            val repo = SenjyaServerConnectionRepository(store, client, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            val result =
                repo.connect(
                    rawUrl = "senjya.example.com",
                    allowCleartext = true,
                    localRawUrl = "http://192.168.0.100:8009",
                )

            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            assertEquals("https://senjya.example.com", store.get()?.baseUrl)
            assertEquals("http://192.168.0.100:8009", store.get()?.localBaseUrl)
            assertEquals(
                setOf(
                    "https://senjya.example.com/api/v1/health",
                    "https://senjya.example.com/api/v1/version",
                    "http://192.168.0.100:8009/api/v1/health",
                    "http://192.168.0.100:8009/api/v1/version",
                ),
                attemptedUrls.toSet(),
            )
        }

    @Test
    fun `connect succeeds through local address when primary is unreachable`() =
        runTest {
            val attemptedUrls = java.util.Collections.synchronizedList(mutableListOf<String>())
            val client =
                fakeProbeClient(attemptedUrls) { url ->
                    if (url.startsWith("https://senjya.example.com")) {
                        throw IOException("domain unreachable")
                    }
                    null
                }
            val repo = SenjyaServerConnectionRepository(store, client, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            val result =
                repo.connect(
                    rawUrl = "https://senjya.example.com",
                    allowCleartext = true,
                    localRawUrl = "http://192.168.0.100:8009",
                )

            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            assertEquals("https://senjya.example.com", store.get()?.baseUrl)
            assertEquals("http://192.168.0.100:8009", store.get()?.localBaseUrl)
        }

    @Test
    fun `connect still succeeds through primary when local address is unreachable`() =
        runTest {
            val attemptedUrls = java.util.Collections.synchronizedList(mutableListOf<String>())
            val client =
                fakeProbeClient(attemptedUrls) { url ->
                    if (url.startsWith("http://192.168.0.100")) {
                        throw IOException("local unreachable")
                    }
                    null
                }
            val repo = SenjyaServerConnectionRepository(store, client, NoOpCatalogCache, ioDispatcher = Dispatchers.IO)

            val result =
                repo.connect(
                    rawUrl = "https://senjya.example.com",
                    allowCleartext = true,
                    localRawUrl = "http://192.168.0.100:8009",
                )

            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            assertEquals("https://senjya.example.com", store.get()?.baseUrl)
            assertEquals("http://192.168.0.100:8009", store.get()?.localBaseUrl)
        }

    @Test
    fun `connect invalidates endpoint selector and refreshes new local endpoint`() =
        runTest {
            val probedLocal = mutableListOf<String?>()
            val selector =
                ServerEndpointSelector(
                    serverConfigStore = store,
                    probeLocal = { config ->
                        probedLocal += config.localBaseUrl
                        true
                    },
                    backgroundExecutor = Runnable::run,
                )
            val attemptedUrls = java.util.Collections.synchronizedList(mutableListOf<String>())
            val client = fakeProbeClient(attemptedUrls) { null }
            val repo = SenjyaServerConnectionRepository(store, client, NoOpCatalogCache, selector, ioDispatcher = Dispatchers.IO)

            store.save(
                com.senjya.android.core.model.ServerConfig(
                    baseUrl = "https://senjya.example.com",
                    allowCleartext = true,
                    localBaseUrl = "http://192.168.0.100:8000",
                ),
            )
            assertEquals("http://192.168.0.100:8000", selector.activeBaseUrl())

            val result =
                repo.connect(
                    rawUrl = "https://senjya.example.com",
                    allowCleartext = true,
                    localRawUrl = "http://192.168.0.100:8009",
                )

            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            assertEquals("http://192.168.0.100:8009", selector.activeBaseUrl())
            assertEquals(listOf("http://192.168.0.100:8000", "http://192.168.0.100:8009"), probedLocal)
        }

    @Test
    fun `live server connects and persists config`() =
        runTest {
            val rawUrl =
                System.getProperty("senjya.test.url")
                    ?: System.getenv("SENJYA_TEST_URL")
            val testUrl = rawUrl?.takeIf { it.isNotBlank() }
            assumeTrue("Set -Dsenjya.test.url to run live connection test", testUrl != null)
            if (testUrl == null) return@runTest

            val isHttp = testUrl.startsWith("http://", ignoreCase = true)
            val result = repository.connect(testUrl, allowCleartext = isHttp)
            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            val saved = store.get()
            assertEquals(testUrl.trimEnd('/'), saved?.baseUrl)
            assertEquals(isHttp, saved?.allowCleartext)
        }
}
