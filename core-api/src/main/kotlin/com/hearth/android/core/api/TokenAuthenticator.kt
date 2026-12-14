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

        // Lock on a process-wide object, not `this`: callers create a new
        // TokenAuthenticator per service/client, so an instance lock would not
        // serialize refreshes across concurrent requests from different
        // repositories. Two simultaneous refreshes would present the same
        // single-use refresh token twice, which the server treats as reuse
        // and revokes the whole token family.
        synchronized(REFRESH_LOCK) {
            val currentTokens =
                tokenStore.getTokens() ?: run {
                    onSessionExpired()
                    return null
                }

            val requestAuth = response.request.header("Authorization")
            val currentAuth = "Bearer ${currentTokens.accessToken}"
            if (requestAuth != null && requestAuth != currentAuth) {
                return response.request
                    .newBuilder()
                    .header("Authorization", currentAuth)
                    .build()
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

            return response.request
                .newBuilder()
                .header("Authorization", "Bearer ${newTokens.accessToken}")
                .build()
        }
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

    private companion object {
        const val MAX_RETRY_COUNT = 2

        val REFRESH_LOCK = Any()
    }
}
