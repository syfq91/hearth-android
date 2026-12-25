package com.hearth.android.core.api

import com.hearth.android.core.model.ServerConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Chooses the active server endpoint. Prefers the configured local address when
 * it answers a health check and falls back to the primary address otherwise.
 *
 * After an initial selection is cached, expired entries are served immediately
 * (stale-while-revalidate) while a single background probe refreshes the cache,
 * so API calls never stall waiting on an unreachable LAN address. Repeated
 * failures back off exponentially until the next network change or manual
 * invalidation.
 */
class ServerEndpointSelector(
    private val serverConfigStore: ServerConfigStore,
    private val probeLocal: (ServerConfig) -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
    private val cacheTtlMs: Long = DEFAULT_CACHE_TTL_MS,
    private val maxBackoffMs: Long = DEFAULT_MAX_BACKOFF_MS,
    private val canProbeLocal: () -> Boolean = { true },
    private val backgroundExecutor: (Runnable) -> Unit = DEFAULT_BACKGROUND_EXECUTOR,
) {
    private data class CachedSelection(
        val baseUrl: String,
        val localBaseUrl: String?,
        val allowCleartext: Boolean,
        val selectedBaseUrl: String,
        val checkedAtMs: Long,
        val consecutiveFailures: Int,
        val localReachable: Boolean,
    )

    private val lock = Any()
    private val refreshInFlight = AtomicBoolean(false)
    private val _isRefreshing = MutableStateFlow(false)

    /** True while a background local-endpoint health probe is running. */
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    @Volatile
    private var cached: CachedSelection? = null

    fun activeBaseUrl(): String? {
        val config = serverConfigStore.get() ?: return null
        val localBaseUrl = config.localBaseUrl?.takeIf { it.isNotBlank() } ?: return config.baseUrl
        val now = clock()
        val current = cached?.takeIf { it.matches(config) }

        if (current != null) {
            val ttl = effectiveTtlMs(current)
            if (now - current.checkedAtMs !in 0 until ttl) {
                if (canProbeLocal()) {
                    scheduleBackgroundRefresh(force = false)
                }
            }
            return current.selectedBaseUrl
        }

        if (!canProbeLocal()) {
            return config.baseUrl
        }

        synchronized(lock) {
            val latest = serverConfigStore.get() ?: return null
            val latestLocal = latest.localBaseUrl?.takeIf { it.isNotBlank() } ?: return latest.baseUrl
            cached
                ?.takeIf { it.matches(latest) }
                ?.let { return it.selectedBaseUrl }

            return probeAndCache(latest, latestLocal, clock(), previousFailures = 0).selectedBaseUrl
        }
    }

    /**
     * Clears the cached endpoint selection so the next lookup or background
     * refresh re-evaluates local reachability with reset backoff.
     */
    fun invalidate() {
        cached = null
    }

    /**
     * Triggers a non-blocking local health probe to warm or update the cached
     * endpoint selection (for example on network change or foreground resume).
     */
    fun refreshInBackground() {
        val config = serverConfigStore.get() ?: return
        if (config.localBaseUrl.isNullOrBlank()) return
        if (!canProbeLocal()) return
        scheduleBackgroundRefresh(force = true)
    }

    private fun scheduleBackgroundRefresh(force: Boolean) {
        if (!refreshInFlight.compareAndSet(false, true)) return
        _isRefreshing.value = true
        backgroundExecutor(
            Runnable {
                try {
                    val config = serverConfigStore.get() ?: return@Runnable
                    val localBaseUrl = config.localBaseUrl?.takeIf { it.isNotBlank() } ?: return@Runnable
                    if (!canProbeLocal()) return@Runnable
                    val now = clock()
                    val existing = cached?.takeIf { it.matches(config) }
                    if (!force && existing != null && now - existing.checkedAtMs in 0 until effectiveTtlMs(existing)) {
                        return@Runnable
                    }
                    val prevFailures = if (force) 0 else existing?.consecutiveFailures ?: 0
                    probeAndCache(config, localBaseUrl, now, prevFailures)
                } finally {
                    refreshInFlight.set(false)
                    _isRefreshing.value = false
                }
            },
        )
    }

    private fun probeAndCache(
        config: ServerConfig,
        localBaseUrl: String,
        checkedAtMs: Long,
        previousFailures: Int,
    ): CachedSelection {
        val localReachable = runCatching { probeLocal(config) }.getOrDefault(false)
        val selected = if (localReachable) localBaseUrl else config.baseUrl
        val failures = if (localReachable) 0 else previousFailures + 1
        return CachedSelection(
            baseUrl = config.baseUrl,
            localBaseUrl = localBaseUrl,
            allowCleartext = config.allowCleartext,
            selectedBaseUrl = selected,
            checkedAtMs = checkedAtMs,
            consecutiveFailures = failures,
            localReachable = localReachable,
        ).also { cached = it }
    }

    private fun effectiveTtlMs(selection: CachedSelection): Long {
        if (selection.localReachable || selection.consecutiveFailures <= 1) {
            return cacheTtlMs
        }
        val shift = (selection.consecutiveFailures - 1).coerceAtMost(MAX_BACKOFF_SHIFT)
        val backedOff = cacheTtlMs.saturatingMultiply(1L shl shift)
        return backedOff.coerceAtMost(maxBackoffMs)
    }

    private fun Long.saturatingMultiply(factor: Long): Long =
        if (factor > 0 && this > Long.MAX_VALUE / factor) Long.MAX_VALUE else this * factor

    private fun CachedSelection.matches(config: ServerConfig): Boolean =
        baseUrl == config.baseUrl &&
            localBaseUrl == config.localBaseUrl?.takeIf { it.isNotBlank() } &&
            allowCleartext == config.allowCleartext

    companion object {
        const val DEFAULT_CACHE_TTL_MS = 60_000L
        const val DEFAULT_MAX_BACKOFF_MS = 5 * 60_000L
        private const val MAX_BACKOFF_SHIFT = 10

        private val probeExecutor =
            Executors.newSingleThreadExecutor { runnable ->
                Thread(runnable, "hearth-endpoint-probe").apply { isDaemon = true }
            }

        private val DEFAULT_BACKGROUND_EXECUTOR: (Runnable) -> Unit = { task ->
            probeExecutor.execute(task)
        }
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
            .connectTimeout(PROBE_CONNECT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .readTimeout(PROBE_CALL_TIMEOUT_MS, TimeUnit.MILLISECONDS)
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

private const val PROBE_CONNECT_TIMEOUT_MS = 600L
private const val PROBE_CALL_TIMEOUT_MS = 800L
