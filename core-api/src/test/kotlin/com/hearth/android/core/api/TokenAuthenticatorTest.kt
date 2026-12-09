package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.AuthApi
import com.hearth.android.core.api.generated.models.TokenPair
import com.hearth.android.core.model.AuthTokens
import okhttp3.Protocol
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import okhttp3.Response as OkHttpResponse
import retrofit2.Response as RetrofitResponse

class TokenAuthenticatorTest {
    @Test
    fun `concurrent 401s from different authenticator instances refresh only once`() {
        val tokenStore =
            InMemoryTokenStore(
                AuthTokens(accessToken = "old-access", refreshToken = "old-refresh", expiresAtEpochMs = 0L),
            )
        val refreshCalls = AtomicInteger(0)
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)

        val fakeAuthApi =
            Proxy.newProxyInstance(
                AuthApi::class.java.classLoader,
                arrayOf(AuthApi::class.java),
            ) { _, method, _ ->
                if (method.name.contains("Refresh", ignoreCase = true)) {
                    refreshCalls.incrementAndGet()
                    val nowInFlight = inFlight.incrementAndGet()
                    maxInFlight.accumulateAndGet(nowInFlight) { a, b -> maxOf(a, b) }
                    try {
                        Thread.sleep(100)
                        RetrofitResponse.success(
                            TokenPair(
                                accessToken = "new-access",
                                expiresIn = 900,
                                refreshExpiresIn = 2_592_000,
                                refreshToken = "new-refresh",
                            ),
                        )
                    } finally {
                        inFlight.decrementAndGet()
                    }
                } else {
                    null
                }
            } as AuthApi

        // Separate authenticator instances, as created per service/client.
        val authenticators =
            List(2) {
                TokenAuthenticator(
                    tokenStore = tokenStore,
                    refreshApiProvider = { fakeAuthApi },
                    onSessionExpired = {},
                )
            }

        fun unauthorized(): OkHttpResponse {
            val request =
                Request
                    .Builder()
                    .url("https://example.com/api/v1/items")
                    .header("Authorization", "Bearer old-access")
                    .build()
            return OkHttpResponse
                .Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .build()
        }

        val results = CopyOnWriteArrayList<String?>()
        val pool = Executors.newFixedThreadPool(2)
        val futures =
            authenticators.map { authenticator ->
                pool.submit<String?> { authenticator.authenticate(null, unauthorized())?.header("Authorization") }
            }
        futures.forEach { results.add(it.get(10, TimeUnit.SECONDS)) }
        pool.shutdown()

        assertEquals(1, refreshCalls.get())
        assertEquals(1, maxInFlight.get())
        assertTrue(results.all { it == "Bearer new-access" })
        assertEquals("new-refresh", tokenStore.getTokens()?.refreshToken)
    }
}
