package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.AuthApi
import com.senjya.android.core.api.generated.models.RefreshRequest
import com.senjya.android.core.model.AuthTokens
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * Handles 401 Unauthorized responses by rotating the single-use refresh token.
 * Refresh calls are serialized to prevent concurrent reuse of a rotated token.
 *
 * Only configured Senjya server origins are refreshed/retried so credentials
 * are never sent to third-party hosts after a redirect or external URL.
 */
class TokenAuthenticator(
    private val tokenStore: TokenStore,
    private val refreshApiProvider: () -> AuthApi?,
    private val onSessionExpired: () -> Unit,
    private val serverConfigProvider: () -> ServerConfig?,
) : Authenticator {
    override fun authenticate(
        route: Route?,
        response: Response,
    ): Request? {
        if (!response.request.url.isConfiguredServer(serverConfigProvider())) {
            return null
        }

        if (responseCount(response) >= MAX_RETRY_COUNT) {
            // Retried request rejected again: refreshed credentials are dead too.
            tokenStore.clear()
            onSessionExpired()
            return null
        }

        val currentTokens = tokenStore.getTokens()
        val requestAuth = response.request.header("Authorization")
        val failedAccessToken =
            requestAuth
                ?.removePrefix("Bearer ")
                ?.takeIf { requestAuth.startsWith("Bearer ") }
                ?: currentTokens?.accessToken

        if (failedAccessToken == null) {
            onSessionExpired()
            return null
        }

        val updatedTokens =
            refreshTokens(
                tokenStore = tokenStore,
                expectedAccessToken = failedAccessToken,
                refreshApiProvider = refreshApiProvider,
                onSessionExpired = onSessionExpired,
            ) ?: return null

        return response.request
            .newBuilder()
            .header("Authorization", "Bearer ${updatedTokens.accessToken}")
            .build()
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    internal companion object {
        const val MAX_RETRY_COUNT = 2

        private val REFRESH_LOCK = Any()

        /**
         * Refreshes the single-use refresh token while holding the process-wide
         * lock so concurrent 401 retries and proactive refreshes never present
         * the same refresh token twice.
         */
        fun refreshTokens(
            tokenStore: TokenStore,
            expectedAccessToken: String,
            refreshApiProvider: () -> AuthApi?,
            onSessionExpired: () -> Unit,
        ): AuthTokens? =
            synchronized(REFRESH_LOCK) {
                val currentTokens =
                    tokenStore.getTokens() ?: run {
                        onSessionExpired()
                        return null
                    }

                if (currentTokens.accessToken != expectedAccessToken) {
                    return currentTokens
                }

                val authApi =
                    refreshApiProvider() ?: run {
                        tokenStore.clear()
                        onSessionExpired()
                        return null
                    }

                val refreshed =
                    try {
                        runBlocking {
                            authApi.refreshApiV1AuthRefreshPost(
                                RefreshRequest(refreshToken = currentTokens.refreshToken),
                            )
                        }
                    } catch (_: Exception) {
                        // Transient network failure (offline, timeout, DNS): keep
                        // stored tokens so the user is not forced to log in again.
                        return null
                    }

                if (!refreshed.isSuccessful) {
                    if (refreshed.code() == 401 || refreshed.code() == 403) {
                        tokenStore.clear()
                        onSessionExpired()
                    }
                    return null
                }

                val body = refreshed.body()
                if (body == null) {
                    tokenStore.clear()
                    onSessionExpired()
                    return null
                }

                val newTokens =
                    AuthTokens(
                        accessToken = body.accessToken,
                        refreshToken = body.refreshToken,
                        expiresAtEpochMs = System.currentTimeMillis() + (body.expiresIn * 1000L),
                        persistent = currentTokens.persistent,
                    )
                tokenStore.saveTokens(newTokens)
                newTokens
            }
    }
}
