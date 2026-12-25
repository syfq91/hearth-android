package com.hearth.android.core.api

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException

/**
 * Rewrites requests aimed at a configured server endpoint so they reach the
 * currently selected endpoint (local address when reachable, primary otherwise).
 * External hosts and absolute URLs outside the configured server are untouched.
 */
class EndpointRoutingInterceptor(
    private val serverConfigStore: ServerConfigStore,
    private val endpointSelector: ServerEndpointSelector,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val config = serverConfigStore.get() ?: return chain.proceed(request)
        val localBaseUrl = config.localBaseUrl?.takeIf { it.isNotBlank() } ?: return chain.proceed(request)
        val primaryUrl = config.baseUrl.toHttpUrlOrNull() ?: return chain.proceed(request)
        val localUrl = localBaseUrl.toHttpUrlOrNull() ?: return chain.proceed(request)
        if (!request.url.matchesServerEndpoint(primaryUrl, localUrl)) {
            return chain.proceed(request)
        }

        val activeBaseUrl = endpointSelector.activeBaseUrl() ?: return chain.proceed(request)
        val activeUrl = activeBaseUrl.toHttpUrlOrNull() ?: return chain.proceed(request)
        val targetUrl =
            if (request.url.matchesServerEndpoint(activeUrl, activeUrl)) {
                request.url
            } else {
                request.url.withOriginOf(activeUrl)
            }
        val targetRequest = request.newBuilder().url(targetUrl).build()
        val usingLocal = targetUrl.matchesServerEndpoint(localUrl, localUrl)
        val targetLabel = if (usingLocal) "local" else "primary"
        val startMs = System.currentTimeMillis()
        val path = request.url.encodedPath
        DiagLog.log("http", "start ${request.method} $path -> $targetLabel (${targetUrl.scheme}://${targetUrl.host}:${targetUrl.port})")
        return try {
            val response = chain.proceed(targetRequest)
            DiagLog.log("http", "${request.method} $path -> $targetLabel code=${response.code} ${System.currentTimeMillis() - startMs}ms")
            response
        } catch (e: IOException) {
            DiagLog.log("http", "${request.method} $path -> $targetLabel err=${e.javaClass.simpleName}:${e.message} ${System.currentTimeMillis() - startMs}ms")
            if (!usingLocal) throw e
            endpointSelector.invalidate()
            val safeToRetry =
                request.method == "GET" ||
                    request.method == "HEAD" ||
                    request.url.encodedPath == LOGOUT_PATH ||
                    e is ConnectException ||
                    e is UnknownHostException
            if (!safeToRetry) throw e
            val fallbackStart = System.currentTimeMillis()
            val fallbackRequest = request.newBuilder().url(request.url.withOriginOf(primaryUrl)).build()
            try {
                val fb = chain.proceed(fallbackRequest)
                DiagLog.log("http", "${request.method} $path -> fallback_primary code=${fb.code} ${System.currentTimeMillis() - fallbackStart}ms")
                fb
            } catch (fe: IOException) {
                DiagLog.log("http", "${request.method} $path -> fallback_primary err=${fe.javaClass.simpleName} ${System.currentTimeMillis() - fallbackStart}ms")
                throw fe
            }
        } catch (t: Throwable) {
            DiagLog.log("http", "${request.method} $path -> $targetLabel throwable=${t.javaClass.simpleName}:${t.message} ${System.currentTimeMillis() - startMs}ms")
            throw t
        }
    }

    private companion object {
        const val LOGOUT_PATH = "/api/v1/auth/logout"
    }
}

private fun HttpUrl.matchesServerEndpoint(
    first: HttpUrl,
    second: HttpUrl,
): Boolean = matchesOrigin(first) || matchesOrigin(second)

private fun HttpUrl.matchesOrigin(endpoint: HttpUrl): Boolean =
    scheme.equals(endpoint.scheme, ignoreCase = true) &&
        host.equals(endpoint.host, ignoreCase = true) &&
        port == endpoint.port

private fun HttpUrl.withOriginOf(endpoint: HttpUrl): HttpUrl =
    newBuilder()
        .scheme(endpoint.scheme)
        .host(endpoint.host)
        .port(endpoint.port)
        .build()
