package com.hearth.android.core.api

import com.hearth.android.core.model.ServerConfig
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * Blocks cleartext HTTP requests unless the user explicitly enabled cleartext
 * for the configured Hearth server host.
 */
class CleartextPolicyInterceptor(
    private val serverConfigProvider: () -> ServerConfig?,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.url.isHttps) {
            val config = serverConfigProvider()
            val allowedHosts =
                listOfNotNull(
                    config?.baseUrl?.toHttpUrlOrNull()?.host,
                    config?.localBaseUrl?.toHttpUrlOrNull()?.host,
                )
            val isExplicitlyAllowed =
                config?.allowCleartext == true &&
                    allowedHosts.any { it.equals(request.url.host, ignoreCase = true) }
            if (!isExplicitlyAllowed) {
                throw CleartextNotPermittedException(
                    "Cleartext HTTP to ${request.url.host} requires explicit user opt-in.",
                )
            }
        }
        return chain.proceed(request)
    }
}

class CleartextNotPermittedException(
    message: String,
) : IOException(message)
