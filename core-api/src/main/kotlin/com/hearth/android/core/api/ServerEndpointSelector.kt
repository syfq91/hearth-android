package com.hearth.android.core.api

import com.hearth.android.core.model.ServerConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Chooses the active server endpoint. Prefers the configured local address when
 * it answers a health check and falls back to the primary address otherwise.
 */
class ServerEndpointSelector(
    private val serverConfigStore: ServerConfigStore,
    private val probeLocal: (ServerConfig) -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
) {
    private data class CachedSelection(
        val baseUrl: String,
        val localBaseUrl: String?,
        val allowCleartext: Boolean,
        val selectedBaseUrl: String,
        val checkedAtMs: Long,
    )

    private val lock = Any()

    @Volatile
    private var cached: CachedSelection? = null

    fun activeBaseUrl(): String? {
        val config = serverConfigStore.get() ?: return null
        val localBaseUrl = config.localBaseUrl?.takeIf { it.isNotBlank() } ?: return config.baseUrl
        val now = clock()
        cached
            ?.takeIf { it.matches(config) && now - it.checkedAtMs in 0 until cacheTtlMs }
            ?.let { return it.selectedBaseUrl }

        synchronized(lock) {
            val latest = serverConfigStore.get() ?: return null
            val latestLocal = latest.localBaseUrl?.takeIf { it.isNotBlank() } ?: return latest.baseUrl
            val lockedNow = clock()
            cached
                ?.takeIf { it.matches(latest) && lockedNow - it.checkedAtMs in 0 until cacheTtlMs }
                ?.let { return it.selectedBaseUrl }

            val localReachable = runCatching { probeLocal(latest) }.getOrDefault(false)
            val selected = if (localReachable) latestLocal else latest.baseUrl
            cached =
                CachedSelection(
                    baseUrl = latest.baseUrl,
                    localBaseUrl = latestLocal,
                    allowCleartext = latest.allowCleartext,
                    selectedBaseUrl = selected,
                    checkedAtMs = lockedNow,
                )
            return selected
        }
    }

    fun invalidate() {
        cached = null
    }

    private fun CachedSelection.matches(config: ServerConfig): Boolean =
        baseUrl == config.baseUrl &&
            localBaseUrl == config.localBaseUrl?.takeIf { it.isNotBlank() } &&
            allowCleartext == config.allowCleartext

    companion object {
        const val DEFAULT_CACHE_TTL_MS = 15_000L
    }
}

/**
 * Probes the configured local endpoint with a short timeout so slow or
 * unreachable LAN addresses do not stall requests for long.
 */
internal fun probeLocalEndpoint(
    baseOkHttpClient: OkHttpClient,
    config: ServerConfig,
): Boolean {
    val localBaseUrl = config.localBaseUrl?.takeIf { it.isNotBlank() } ?: return false
    val probeClient =
        baseOkHttpClient
            .newBuilder()
            .connectTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(PROBE_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .addInterceptor(CleartextPolicyInterceptor { config })
            .build()
    val request =
        Request
            .Builder()
            .url("${localBaseUrl.trimEnd('/')}/api/v1/health")
            .get()
            .build()
    return try {
        probeClient.newCall(request).execute().use { it.isSuccessful }
    } catch (_: IOException) {
        false
    }
}

private const val PROBE_TIMEOUT_SECONDS = 1L
private const val PROBE_CALL_TIMEOUT_MS = 1_500L
