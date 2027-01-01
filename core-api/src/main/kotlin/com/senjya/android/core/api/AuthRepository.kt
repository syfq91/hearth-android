package com.senjya.android.core.api

import androidx.annotation.VisibleForTesting
import com.senjya.android.core.api.generated.apis.AuthApi
import com.senjya.android.core.api.generated.infrastructure.ApiClient
import com.senjya.android.core.api.generated.models.Credentials
import com.senjya.android.core.api.generated.models.RefreshRequest
import com.senjya.android.core.model.AuthState
import com.senjya.android.core.model.AuthTokens
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages Senjya authentication, encrypted token lifecycle, and session restoration.
 */
interface AuthRepository {
    val authState: StateFlow<AuthState>

    suspend fun restoreSession()

    suspend fun login(
        username: String,
        password: String,
        rememberMe: Boolean = true,
    ): LoginResult

    suspend fun logout()
}

@Singleton
class SenjyaAuthRepository
    @Inject
    constructor(
        private val serverConfigStore: ServerConfigStore,
        private val tokenStore: TokenStore,
        private val baseOkHttpClient: OkHttpClient,
        private val sessionExpiryBus: SessionExpiryBus,
        private val catalogCache: CatalogCache,
        endpointSelector: ServerEndpointSelector,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : AuthRepository {
        constructor(
            serverConfigStore: ServerConfigStore,
            tokenStore: TokenStore,
            baseOkHttpClient: OkHttpClient,
            sessionExpiryBus: SessionExpiryBus = SessionExpiryBus(),
            catalogCache: CatalogCache,
            ioDispatcher: CoroutineDispatcher,
        ) : this(
            serverConfigStore = serverConfigStore,
            tokenStore = tokenStore,
            baseOkHttpClient = baseOkHttpClient,
            sessionExpiryBus = sessionExpiryBus,
            catalogCache = catalogCache,
            ioDispatcher = ioDispatcher,
            endpointSelector =
                ServerEndpointSelector(
                    serverConfigStore = serverConfigStore,
                    probeLocal = { config -> probeLocalEndpoint(baseOkHttpClient, config) },
                ),
        )

        private val appScope = CoroutineScope(SupervisorJob() + ioDispatcher)
        private val pendingLogoutJob = AtomicReference<Job?>(null)

        private val endpointRoutingInterceptor =
            EndpointRoutingInterceptor(
                serverConfigStore = serverConfigStore,
                endpointSelector = endpointSelector,
            )

        private val authApiLock = Any()
        private val unauthenticatedDispatcher = Dispatcher()
        private val unauthenticatedApis = HashMap<String, AuthApi>()
        private val authenticatedApis = HashMap<String, AuthApi>()

        private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
        override val authState: StateFlow<AuthState> = _authState.asStateFlow()

        init {
            // Singleton lives for the process lifetime. Expiry events from
            // feature clients (via SenjyaServiceFactory's authenticator) land
            // here so authState flips and the UI returns to the login screen.
            appScope.launch {
                sessionExpiryBus.expired.collect {
                    tokenStore.clear()
                    catalogCache.clearAll()
                    _authState.value = AuthState.Unauthenticated
                }
            }
        }

        override suspend fun restoreSession() {
            val serverConfig = serverConfigStore.get()
            if (serverConfig == null) {
                _authState.value = AuthState.Unauthenticated
                return
            }

            val (tokens, cachedSession) =
                withContext(ioDispatcher) {
                    val storedTokens = tokenStore.getTokens()
                    val session =
                        if (storedTokens != null) {
                            catalogCache.get(
                                key = CatalogCacheKeys.USER_SESSION,
                                serverUrl = serverConfig.baseUrl,
                                serializer = UserSession.serializer(),
                            )
                        } else {
                            null
                        }
                    storedTokens to session
                }
            if (tokens == null) {
                _authState.value = AuthState.Unauthenticated
                return
            }
            if (cachedSession != null) {
                _authState.value = AuthState.Authenticated(cachedSession)
            }

            withContext(ioDispatcher) {
                try {
                    val api = createAuthenticatedAuthApi(serverConfig.baseUrl)
                    val meResponse = api.meApiV1AuthMeGet()
                    val body = meResponse.takeIf { it.isSuccessful }?.body()
                    if (body != null) {
                        val session =
                            UserSession(
                                username = body.username,
                                role = body.role,
                            )
                        catalogCache.put(
                            key = CatalogCacheKeys.USER_SESSION,
                            serverUrl = serverConfig.baseUrl,
                            serializer = UserSession.serializer(),
                            value = session,
                        )
                        _authState.value = AuthState.Authenticated(session)
                    } else if (meResponse.code() == HTTP_UNAUTHORIZED) {
                        tokenStore.clear()
                        catalogCache.clearAll()
                        _authState.value = AuthState.Unauthenticated
                    } else if (cachedSession == null) {
                        _authState.value = AuthState.Unauthenticated
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: IOException) {
                    if (cachedSession == null) {
                        _authState.value = AuthState.Unauthenticated
                    }
                }
            }
        }

        override suspend fun login(
            username: String,
            password: String,
            rememberMe: Boolean,
        ): LoginResult {
            val trimmedUsername = username.trim()
            if (trimmedUsername.isEmpty() || password.isEmpty()) {
                return LoginResult.ValidationError("Username and password are required.")
            }

            val serverConfig =
                serverConfigStore.get()
                    ?: return LoginResult.NetworkError("No server configured.")

            return withContext(ioDispatcher) {
                try {
                    val unauthApi = createUnauthenticatedAuthApi(serverConfig.baseUrl)
                    val loginResponse =
                        unauthApi.loginApiV1AuthLoginPost(
                            Credentials(username = trimmedUsername, password = password),
                        )

                    if (loginResponse.code() == HTTP_UNAUTHORIZED || loginResponse.code() == HTTP_FORBIDDEN) {
                        return@withContext LoginResult.InvalidCredentials
                    }
                    if (!loginResponse.isSuccessful) {
                        return@withContext LoginResult.ServerError(
                            statusCode = loginResponse.code(),
                            message = loginResponse.message().ifBlank { "HTTP ${loginResponse.code()}" },
                        )
                    }

                    val tokenPair =
                        loginResponse.body()
                            ?: return@withContext LoginResult.ServerError(
                                statusCode = loginResponse.code(),
                                message = "Empty token response.",
                            )

                    tokenStore.saveTokens(
                        AuthTokens(
                            accessToken = tokenPair.accessToken,
                            refreshToken = tokenPair.refreshToken,
                            expiresAtEpochMs = System.currentTimeMillis() + (tokenPair.expiresIn * 1000L),
                            persistent = rememberMe,
                        ),
                    )

                    val authApi = createAuthenticatedAuthApi(serverConfig.baseUrl)
                    val meResponse = authApi.meApiV1AuthMeGet()
                    val userBody = meResponse.takeIf { it.isSuccessful }?.body()
                    if (userBody == null) {
                        tokenStore.clear()
                        return@withContext LoginResult.ServerError(
                            statusCode = meResponse.code(),
                            message = "Failed to load user profile.",
                        )
                    }

                    val session =
                        UserSession(
                            username = userBody.username,
                            role = userBody.role,
                        )
                    if (rememberMe) {
                        catalogCache.put(
                            key = CatalogCacheKeys.USER_SESSION,
                            serverUrl = serverConfig.baseUrl,
                            serializer = UserSession.serializer(),
                            value = session,
                        )
                    }
                    _authState.value = AuthState.Authenticated(session)
                    LoginResult.Success(session)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: IOException) {
                    LoginResult.NetworkError(e.localizedMessage ?: "Network error")
                }
            }
        }

        override suspend fun logout() {
            val serverConfig = serverConfigStore.get()
            val tokens = tokenStore.getTokens()

            // Clear local session immediately so Sign Out never stalls while
            // reconnecting or waiting behind TokenAuthenticator.REFRESH_LOCK.
            withContext(ioDispatcher) {
                tokenStore.clear()
                catalogCache.clearAll()
            }
            _authState.value = AuthState.Unauthenticated

            if (serverConfig != null && tokens != null) {
                // Best-effort server-side revocation using snapshotted tokens
                // without proactive refresh or REFRESH_LOCK contention.
                val job =
                    appScope.launch {
                        try {
                            val api =
                                createLogoutAuthApi(
                                    baseUrl = serverConfig.baseUrl,
                                    accessToken = tokens.accessToken,
                                )
                            api.logoutApiV1AuthLogoutPost(RefreshRequest(refreshToken = tokens.refreshToken))
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: IOException) {
                            // Local logout already succeeded even if server is unreachable.
                        }
                    }
                pendingLogoutJob.set(job)
            }
        }

        @VisibleForTesting
        internal suspend fun awaitPendingLogout() {
            pendingLogoutJob.get()?.join()
        }

        private fun createLogoutAuthApi(
            baseUrl: String,
            accessToken: String,
        ): AuthApi {
            val clientBuilder =
                baseOkHttpClient
                    .newBuilder()
                    .dispatcher(unauthenticatedDispatcher)
                    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(LOGOUT_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .callTimeout(LOGOUT_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(endpointRoutingInterceptor)
                    .addInterceptor(CleartextPolicyInterceptor { serverConfigStore.get() })
                    .addInterceptor { chain ->
                        val req =
                            chain
                                .request()
                                .newBuilder()
                                .header("Authorization", "Bearer $accessToken")
                                .build()
                        chain.proceed(req)
                    }
            return ApiClient(
                baseUrl = baseUrl,
                okHttpClientBuilder = clientBuilder,
            ).createService(AuthApi::class.java)
        }

        private fun createUnauthenticatedAuthApi(baseUrl: String): AuthApi {
            synchronized(authApiLock) {
                unauthenticatedApis[baseUrl]?.let { return it }
            }
            val clientBuilder =
                baseOkHttpClient
                    .newBuilder()
                    .dispatcher(unauthenticatedDispatcher)
                    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .callTimeout(UNAUTH_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(endpointRoutingInterceptor)
                    .addInterceptor(CleartextPolicyInterceptor { serverConfigStore.get() })
            val api =
                ApiClient(
                    baseUrl = baseUrl,
                    okHttpClientBuilder = clientBuilder,
                ).createService(AuthApi::class.java)
            synchronized(authApiLock) {
                unauthenticatedApis[baseUrl] = api
            }
            return api
        }

        private fun createAuthenticatedAuthApi(baseUrl: String): AuthApi {
            synchronized(authApiLock) {
                authenticatedApis[baseUrl]?.let { return it }
            }
            val refreshApiProvider: () -> AuthApi? = {
                serverConfigStore.get()?.let { createUnauthenticatedAuthApi(it.baseUrl) }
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
            val clientBuilder =
                baseOkHttpClient
                    .newBuilder()
                    .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .callTimeout(AUTH_CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(endpointRoutingInterceptor)
                    .addInterceptor(CleartextPolicyInterceptor { serverConfigStore.get() })
                    .addInterceptor(authInterceptor)
                    .authenticator(authenticator)
            val api =
                ApiClient(
                    baseUrl = baseUrl,
                    okHttpClientBuilder = clientBuilder,
                ).createService(AuthApi::class.java)
            synchronized(authApiLock) {
                authenticatedApis[baseUrl] = api
            }
            return api
        }

        private companion object {
            const val CONNECT_TIMEOUT_SECONDS = 5L
            const val READ_TIMEOUT_SECONDS = 10L
            const val LOGOUT_READ_TIMEOUT_SECONDS = 5L
            const val LOGOUT_CALL_TIMEOUT_SECONDS = 10L
            const val UNAUTH_CALL_TIMEOUT_SECONDS = 15L
            const val AUTH_CALL_TIMEOUT_SECONDS = 25L
            const val HTTP_UNAUTHORIZED = 401
            const val HTTP_FORBIDDEN = 403
        }
    }
