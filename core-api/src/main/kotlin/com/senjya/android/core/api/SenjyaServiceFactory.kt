package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.AuthApi
import com.senjya.android.core.api.generated.infrastructure.ApiClient
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Broadcasts session expiry events when token refresh fails.
 */
@Singleton
class SessionExpiryBus
    @Inject
    constructor() {
        private val _expired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val expired: SharedFlow<Unit> = _expired.asSharedFlow()

        fun notifyExpired() {
            _expired.tryEmit(Unit)
        }
    }

/**
 * Creates authenticated and unauthenticated Retrofit services configured with
 * Senjya's cleartext policy, bearer auth, and serialized token refresh.
 */
@Singleton
class SenjyaServiceFactory
    @Inject
    constructor(
        private val serverConfigStore: ServerConfigStore,
        private val tokenStore: TokenStore,
        private val baseOkHttpClient: OkHttpClient,
        private val sessionExpiryBus: SessionExpiryBus,
        endpointSelector: ServerEndpointSelector,
    ) {
        constructor(
            serverConfigStore: ServerConfigStore,
            tokenStore: TokenStore,
            baseOkHttpClient: OkHttpClient,
            sessionExpiryBus: SessionExpiryBus,
        ) : this(
            serverConfigStore = serverConfigStore,
            tokenStore = tokenStore,
            baseOkHttpClient = baseOkHttpClient,
            sessionExpiryBus = sessionExpiryBus,
            endpointSelector =
                ServerEndpointSelector(
                    serverConfigStore = serverConfigStore,
                    probeLocal = { config -> probeLocalEndpoint(baseOkHttpClient, config) },
                ),
        )

        private val endpointRoutingInterceptor =
            EndpointRoutingInterceptor(
                serverConfigStore = serverConfigStore,
                endpointSelector = endpointSelector,
            )
        private val authenticatedServices = HashMap<Pair<String, Class<*>>, Any>()
        private val unauthenticatedDispatcher = Dispatcher()

        fun activeBaseUrl(): String? = serverConfigStore.get()?.baseUrl

        fun createAuthenticatedOkHttpClient(): OkHttpClient {
            val refreshApiProvider: () -> AuthApi? = {
                activeBaseUrl()?.let { createUnauthenticatedService(it, AuthApi::class.java) }
            }
            val onSessionExpired: () -> Unit = {
                sessionExpiryBus.notifyExpired()
            }
            val authenticator =
                TokenAuthenticator(
                    tokenStore = tokenStore,
                    refreshApiProvider = refreshApiProvider,
                    onSessionExpired = onSessionExpired,
                    serverConfigProvider = { serverConfigStore.get() },
                )
            val authInterceptor =
                AuthInterceptor(
                    tokenStore = tokenStore,
                    proactiveRefresh = { expiring ->
                        TokenAuthenticator.refreshTokens(
                            tokenStore = tokenStore,
                            expectedAccessToken = expiring.accessToken,
                            refreshApiProvider = refreshApiProvider,
                            onSessionExpired = onSessionExpired,
                        )
                    },
                    serverConfigProvider = { serverConfigStore.get() },
                )
            return baseOkHttpClient
                .newBuilder()
                .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .callTimeout(API_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .addInterceptor(endpointRoutingInterceptor)
                .addInterceptor(CleartextPolicyInterceptor { serverConfigStore.get() })
                .addInterceptor(authInterceptor)
                .authenticator(authenticator)
                .build()
        }

        fun <S> createAuthenticatedService(serviceClass: Class<S>): S? {
            val baseUrl = activeBaseUrl() ?: return null
            val key = baseUrl to serviceClass
            synchronized(authenticatedServices) {
                authenticatedServices[key]?.let { return serviceClass.cast(it) }
            }
            val clientBuilder =
                createAuthenticatedOkHttpClient()
                    .newBuilder()
                    .callTimeout(API_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            val service =
                ApiClient(
                    baseUrl = baseUrl,
                    okHttpClientBuilder = clientBuilder,
                ).createService(serviceClass)
            synchronized(authenticatedServices) {
                authenticatedServices[key] = service as Any
            }
            return service
        }

        fun <S> createUnauthenticatedService(
            baseUrl: String,
            serviceClass: Class<S>,
        ): S {
            val clientBuilder =
                baseOkHttpClient
                    .newBuilder()
                    .dispatcher(unauthenticatedDispatcher)
                    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .callTimeout(API_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(endpointRoutingInterceptor)
                    .addInterceptor(CleartextPolicyInterceptor { serverConfigStore.get() })
            return ApiClient(
                baseUrl = baseUrl,
                okHttpClientBuilder = clientBuilder,
            ).createService(serviceClass)
        }

        private companion object {
            const val CONNECT_TIMEOUT_SECONDS = 5L
            const val READ_TIMEOUT_SECONDS = 15L
            const val API_CALL_TIMEOUT_SECONDS = 25L
        }
    }
