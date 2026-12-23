package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.AuthApi
import com.hearth.android.core.api.generated.infrastructure.ApiClient
import com.hearth.android.core.api.generated.models.Credentials
import com.hearth.android.core.api.generated.models.RefreshRequest
import com.hearth.android.core.model.AuthState
import com.hearth.android.core.model.AuthTokens
import com.hearth.android.core.model.LoginResult
import com.hearth.android.core.model.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages Hearth authentication, encrypted token lifecycle, and session restoration.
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
class HearthAuthRepository
    @Inject
    constructor(
        private val serverConfigStore: ServerConfigStore,
        private val tokenStore: TokenStore,
        private val baseOkHttpClient: OkHttpClient,
        private val sessionExpiryBus: SessionExpiryBus,
        private val catalogCache: CatalogCache,
        endpointSelector: ServerEndpointSelector,
    ) : AuthRepository {
        constructor(
            serverConfigStore: ServerConfigStore,
            tokenStore: TokenStore,
            baseOkHttpClient: OkHttpClient,
            sessionExpiryBus: SessionExpiryBus = SessionExpiryBus(),
            catalogCache: CatalogCache = NoOpCatalogCache,
        ) : this(
            serverConfigStore = serverConfigStore,
            tokenStore = tokenStore,
            baseOkHttpClient = baseOkHttpClient,
            sessionExpiryBus = sessionExpiryBus,
            catalogCache = catalogCache,
            endpointSelector =
                ServerEndpointSelector(
                    serverConfigStore = serverConfigStore,
                    probeLocal = { config -> probeLocalEndpoint(baseOkHttpClient, config) },
                ),
        )

        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        private val endpointRoutingInterceptor =
            EndpointRoutingInterceptor(
                serverConfigStore = serverConfigStore,
                endpointSelector = endpointSelector,
            )

        private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
        override val authState: StateFlow<AuthState> = _authState.asStateFlow()

        init {
            // Singleton lives for the process lifetime. Expiry events from
            // feature clients (via HearthServiceFactory's authenticator) land
            // here so authState flips and the UI returns to the login screen.
            CoroutineScope(SupervisorJob() + ioDispatcher).launch {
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
                                userId = body.id,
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
                            userId = userBody.id,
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
            val refreshToken = tokenStore.getTokens()?.refreshToken

            withContext(ioDispatcher) {
                if (serverConfig != null && refreshToken != null) {
                    try {
                        // Logout requires a Bearer access token (CurrentUser) in
                        // addition to the refresh-token body; the unauthenticated
                        // client gets a 401 and the token family is never revoked.
                        val api = createAuthenticatedAuthApi(serverConfig.baseUrl)
                        api.logoutApiV1AuthLogoutPost(RefreshRequest(refreshToken = refreshToken))
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: IOException) {
                        // Local logout must still clear stored tokens even if server is unreachable.
                    }
                }
                tokenStore.clear()
                catalogCache.clearAll()
                _authState.value = AuthState.Unauthenticated
            }
        }

        private fun createUnauthenticatedAuthApi(baseUrl: String): AuthApi {
            val clientBuilder =
                baseOkHttpClient
                    .newBuilder()
                    .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(endpointRoutingInterceptor)
                    .addInterceptor(CleartextPolicyInterceptor { serverConfigStore.get() })
            return ApiClient(
                baseUrl = baseUrl,
                okHttpClientBuilder = clientBuilder,
            ).createService(AuthApi::class.java)
        }

        private fun createAuthenticatedAuthApi(baseUrl: String): AuthApi {
            val authenticator =
                TokenAuthenticator(
                    tokenStore = tokenStore,
                    refreshApiProvider = {
                        serverConfigStore.get()?.let { createUnauthenticatedAuthApi(it.baseUrl) }
                    },
                    onSessionExpired = {
                        sessionExpiryBus.notifyExpired()
                    },
                )
            val clientBuilder =
                baseOkHttpClient
                    .newBuilder()
                    .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .addInterceptor(endpointRoutingInterceptor)
                    .addInterceptor(CleartextPolicyInterceptor { serverConfigStore.get() })
                    .addInterceptor(AuthInterceptor(tokenStore) { serverConfigStore.get() })
                    .authenticator(authenticator)
            return ApiClient(
                baseUrl = baseUrl,
                okHttpClientBuilder = clientBuilder,
            ).createService(AuthApi::class.java)
        }

        private companion object {
            const val TIMEOUT_SECONDS = 10L
            const val HTTP_UNAUTHORIZED = 401
            const val HTTP_FORBIDDEN = 403
        }
    }
