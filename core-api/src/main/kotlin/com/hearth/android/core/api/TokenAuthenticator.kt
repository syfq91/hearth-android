package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.AuthApi
import com.hearth.android.core.api.generated.models.RefreshRequest
import com.hearth.android.core.model.AuthTokens
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

/**
 * Handles 401 Unauthorized responses by rotating the single-use refresh token.
 * Refresh calls are serialized to prevent concurrent reuse of a rotated token.
 */
class TokenAuthenticator(
    private val tokenStore: TokenStore,
    private val refreshApiProvider: () -> AuthApi?,
    private val onSessionExpired: () -> Unit,
) : Authenticator {
    override fun authenticate(
        route: Route?,
        response: Response,
    ): Request? {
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
        ): AuthTokens? {
            val lockStart = System.currentTimeMillis()
            return synchronized(REFRESH_LOCK) {
                val lockWait = System.currentTimeMillis() - lockStart
                val currentTokens =
                    tokenStore.getTokens() ?: run {
                        DiagLog.log("auth", "refresh no_tokens wait=${lockWait}ms")
                        onSessionExpired()
                        return null
                    }

                if (currentTokens.accessToken != expectedAccessToken) {
                    DiagLog.log("auth", "refresh reused wait=${lockWait}ms")
                    return currentTokens
                }

                val authApi =
                    refreshApiProvider() ?: run {
                        tokenStore.clear()
                        onSessionExpired()
                        return null
                    }

                val callStart = System.currentTimeMillis()
                DiagLog.log("auth", "refresh start wait=${lockWait}ms")
                val refreshed =
                    try {
                        runBlocking {
                            authApi.refreshApiV1AuthRefreshPost(
                                RefreshRequest(refreshToken = currentTokens.refreshToken),
                            )
                        }
                    } catch (e: Exception) {
                        DiagLog.log("auth", "refresh err=${e.javaClass.simpleName} wait=${lockWait}ms call=${System.currentTimeMillis() - callStart}ms")
                        // Transient network failure (offline, timeout, DNS): keep
                        // stored tokens so the user is not forced to log in again.
                        return null
                    }

                DiagLog.log("auth", "refresh code=${refreshed.code()} wait=${lockWait}ms call=${System.currentTimeMillis() - callStart}ms")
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
}
