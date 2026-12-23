package com.hearth.android.core.api

import com.hearth.android.core.model.AuthTokens
import com.hearth.android.core.model.ServerConfig
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches the current Bearer access token to authenticated Hearth API requests.
 *
 * The token is only attached to the configured server origins: server-provided
 * absolute URLs (artwork, subtitles, fonts, streams) may point at another host,
 * and credentials must never be sent there.
 *
 * When [proactiveRefresh] is supplied and the stored access token is expired or
 * within [refreshLeadTimeMs] of expiring, it refreshes the token before sending
 * the request to avoid a wasted 401 round-trip.
 */
class AuthInterceptor(
    private val tokenStore: TokenStore,
    private val proactiveRefresh: ((AuthTokens) -> AuthTokens?)? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    private val refreshLeadTimeMs: Long = DEFAULT_REFRESH_LEAD_TIME_MS,
    private val serverConfigProvider: () -> ServerConfig?,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        if (path in PUBLIC_AUTH_PATHS || original.header("Authorization") != null) {
            return chain.proceed(original)
        }
        if (!original.url.isConfiguredServer(serverConfigProvider())) {
            return chain.proceed(original)
        }
        val storedTokens = tokenStore.getTokens() ?: return chain.proceed(original)
        val tokens =
            if (proactiveRefresh != null && storedTokens.isExpiringSoon(clock(), refreshLeadTimeMs)) {
                proactiveRefresh(storedTokens) ?: storedTokens
            } else {
                storedTokens
            }
        val authenticated =
            original
                .newBuilder()
                .header("Authorization", "Bearer ${tokens.accessToken}")
                .build()
        return chain.proceed(authenticated)
    }

    private companion object {
        const val DEFAULT_REFRESH_LEAD_TIME_MS = 30_000L

        val PUBLIC_AUTH_PATHS =
            setOf(
                "/api/v1/auth/login",
                "/api/v1/auth/refresh",
                "/api/v1/auth/setup",
                "/api/v1/health",
                "/api/v1/version",
            )

        fun AuthTokens.isExpiringSoon(
            nowMs: Long,
            leadTimeMs: Long,
        ): Boolean = expiresAtEpochMs > 0L && nowMs + leadTimeMs >= expiresAtEpochMs

        fun HttpUrl.isConfiguredServer(config: ServerConfig?): Boolean {
            if (config == null) return false
            val origins =
                listOfNotNull(
                    config.baseUrl.toHttpUrlOrNull(),
                    config.localBaseUrl?.toHttpUrlOrNull(),
                )
            return origins.any { origin ->
                origin.scheme.equals(scheme, ignoreCase = true) &&
                    origin.host.equals(host, ignoreCase = true) &&
                    origin.port == port
            }
        }
    }
}
