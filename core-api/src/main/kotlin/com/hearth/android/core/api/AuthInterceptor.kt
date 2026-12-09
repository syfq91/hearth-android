package com.hearth.android.core.api

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches the current Bearer access token to authenticated Hearth API requests.
 */
class AuthInterceptor(
    private val tokenStore: TokenStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath
        if (path in PUBLIC_AUTH_PATHS || original.header("Authorization") != null) {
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
    }
}
