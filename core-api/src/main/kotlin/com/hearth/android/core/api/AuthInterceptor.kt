package com.hearth.android.core.api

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
 */
class AuthInterceptor(
    private val tokenStore: TokenStore,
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
        val token = tokenStore.getTokens()?.accessToken ?: return chain.proceed(original)
        val authenticated =
            original
                .newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        return chain.proceed(authenticated)
    }

    private companion object {
        val PUBLIC_AUTH_PATHS =
            setOf(
                "/api/v1/auth/login",
                "/api/v1/auth/refresh",
                "/api/v1/auth/setup",
                "/api/v1/health",
                "/api/v1/version",
            )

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
