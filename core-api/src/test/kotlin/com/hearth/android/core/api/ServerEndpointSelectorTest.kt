package com.hearth.android.core.api

import com.hearth.android.core.model.ServerConfig
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class ServerEndpointSelectorTest {
    private val store =
        InMemoryServerConfigStore(
            ServerConfig(
                baseUrl = "https://hearth.example.com",
                allowCleartext = true,
                localBaseUrl = "http://192.168.0.10:8009",
            ),
        )

    @Test
    fun `prefers local endpoint when reachable and caches the result`() {
        var now = 0L
        var probes = 0
        var reachable = true
        val selector =
            ServerEndpointSelector(
                serverConfigStore = store,
                probeLocal = {
                    probes += 1
                    reachable
                },
                clock = { now },
                cacheTtlMs = 1_000L,
            )

        assertEquals("http://192.168.0.10:8009", selector.activeBaseUrl())
        assertEquals("http://192.168.0.10:8009", selector.activeBaseUrl())
        assertEquals(1, probes)

        now = 1_001L
        reachable = false
        assertEquals("https://hearth.example.com", selector.activeBaseUrl())
        assertEquals(2, probes)
    }

    @Test
    fun `falls back to primary when local probe fails or throws`() {
        val selector =
            ServerEndpointSelector(
                serverConfigStore = store,
                probeLocal = { throw IllegalStateException("probe failed") },
            )

        assertEquals("https://hearth.example.com", selector.activeBaseUrl())
    }

    @Test
    fun `without local endpoint returns primary without probing`() {
        var probes = 0
        val selector =
            ServerEndpointSelector(
                serverConfigStore =
                    InMemoryServerConfigStore(
                        ServerConfig("https://hearth.example.com", allowCleartext = false),
                    ),
                probeLocal = {
                    probes += 1
                    true
                },
            )

        assertEquals("https://hearth.example.com", selector.activeBaseUrl())
        assertEquals(0, probes)
    }

    @Test
    fun `invalidate forces probe and config change drops cached selection`() {
        var probes = 0
        var reachable = true
        val selector =
            ServerEndpointSelector(
                serverConfigStore = store,
                probeLocal = {
                    probes += 1
                    reachable
                },
            )

        assertEquals("http://192.168.0.10:8009", selector.activeBaseUrl())
        selector.invalidate()
        reachable = false
        assertEquals("https://hearth.example.com", selector.activeBaseUrl())
        assertEquals(2, probes)

        reachable = true
        store.save(
            store.get()!!.copy(localBaseUrl = "http://192.168.0.11:8009"),
        )
        assertEquals("http://192.168.0.11:8009", selector.activeBaseUrl())
        assertEquals(3, probes)
    }
}

class EndpointRoutingInterceptorTest {
    private val store =
        InMemoryServerConfigStore(
            ServerConfig(
                baseUrl = "https://hearth.example.com",
                allowCleartext = true,
                localBaseUrl = "http://192.168.0.10:8009",
            ),
        )

    @Test
    fun `rewrites configured server requests to reachable local endpoint`() {
        val captured = mutableListOf<String>()
        val client =
            clientWith(
                store = store,
                selector = ServerEndpointSelector(store, { true }),
                captured = captured,
            )

        client
            .newCall(Request.Builder().url("https://hearth.example.com/api/v1/home").build())
            .execute()
            .use { assertEquals(200, it.code) }

        assertEquals(listOf("http://192.168.0.10:8009/api/v1/home"), captured)
    }

    @Test
    fun `leaves external absolute urls untouched`() {
        val captured = mutableListOf<String>()
        val client =
            clientWith(
                store = store,
                selector = ServerEndpointSelector(store, { true }),
                captured = captured,
            )

        client
            .newCall(Request.Builder().url("https://github.com/example/release.apk").build())
            .execute()
            .close()

        assertEquals(listOf("https://github.com/example/release.apk"), captured)
    }

    @Test
    fun `keeps primary endpoint when local probe fails`() {
        val captured = mutableListOf<String>()
        val client =
            clientWith(
                store = store,
                selector = ServerEndpointSelector(store, { false }),
                captured = captured,
            )

        client
            .newCall(Request.Builder().url("https://hearth.example.com/api/v1/home").build())
            .execute()
            .close()

        assertEquals(listOf("https://hearth.example.com/api/v1/home"), captured)
    }

    @Test
    fun `retries idempotent request on primary after local failure`() {
        val captured = mutableListOf<String>()
        var localReachable = true
        var probes = 0
        val selector =
            ServerEndpointSelector(
                serverConfigStore = store,
                probeLocal = {
                    probes += 1
                    localReachable
                },
            )
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor(EndpointRoutingInterceptor(store, selector))
                .addInterceptor { chain ->
                    val request = chain.request()
                    captured += request.url.toString()
                    if (request.url.host == "192.168.0.10") {
                        throw IOException("local endpoint failed")
                    }
                    okResponse(request)
                }.build()

        client
            .newCall(Request.Builder().url("https://hearth.example.com/api/v1/home").build())
            .execute()
            .close()

        assertEquals(
            listOf(
                "http://192.168.0.10:8009/api/v1/home",
                "https://hearth.example.com/api/v1/home",
            ),
            captured,
        )
        // Next selection should probe again instead of staying on the failed local endpoint.
        localReachable = false
        assertEquals("https://hearth.example.com", selector.activeBaseUrl())
        assertEquals(2, probes)
    }

    @Test
    fun `cleartext policy allows both configured endpoints when opted in`() {
        val captured = mutableListOf<String>()
        val client =
            OkHttpClient
                .Builder()
                .addInterceptor(CleartextPolicyInterceptor { store.get() })
                .addInterceptor { chain ->
                    captured += chain.request().url.toString()
                    okResponse(chain.request())
                }.build()

        client
            .newCall(Request.Builder().url("http://192.168.0.10:8009/api/v1/home").build())
            .execute()
            .close()

        assertEquals(listOf("http://192.168.0.10:8009/api/v1/home"), captured)
    }

    private fun clientWith(
        store: ServerConfigStore,
        selector: ServerEndpointSelector,
        captured: MutableList<String>,
    ): OkHttpClient =
        OkHttpClient
            .Builder()
            .addInterceptor(EndpointRoutingInterceptor(store, selector))
            .addInterceptor { chain ->
                captured += chain.request().url.toString()
                okResponse(chain.request())
            }.build()

    private fun okResponse(request: Request): Response =
        Response
            .Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{}".toResponseBody())
            .build()
}
