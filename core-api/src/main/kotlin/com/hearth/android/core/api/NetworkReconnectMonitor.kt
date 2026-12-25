package com.hearth.android.core.api

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.OkHttpClient
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates fast reconnection when the app resumes from background or when
 * the device switches networks.
 */
interface ServerReconnectCoordinator {
    /**
     * Registers process-lifetime network change monitoring (idempotent).
     */
    fun startMonitoring()

    /**
     * Marks the app as backgrounded so the next resume can measure idle time.
     */
    fun onBackgrounded()

    /**
     * Evicts stale pooled sockets and warms the active server endpoint when the
     * app returns after sitting in the background past the idle threshold.
     */
    fun onForegroundResume(): Boolean
}

object NoOpServerReconnectCoordinator : ServerReconnectCoordinator {
    override fun startMonitoring() = Unit

    override fun onBackgrounded() = Unit

    override fun onForegroundResume(): Boolean = false
}

/**
 * Core reconnection logic separated from Android's [ConnectivityManager] so it
 * can be unit tested deterministically.
 */
class ReconnectStateHandler(
    private val evictConnections: () -> Unit,
    private val invalidateEndpoint: () -> Unit,
    private val refreshEndpointInBackground: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val resumeIdleThresholdMs: Long = DEFAULT_RESUME_IDLE_THRESHOLD_MS,
) {
    @Volatile
    private var lastNetworkKey: String? = null

    @Volatile
    private var lastBackgroundedAtMs: Long? = null

    fun onNetworkChanged(networkKey: String?) {
        val previous = lastNetworkKey
        lastNetworkKey = networkKey
        // Ignore the initial callback snapshot; only react to real changes.
        if (previous == null || previous == networkKey) {
            if (previous == null) DiagLog.log("net", "initial key=$networkKey")
            return
        }
        DiagLog.log("net", "changed $previous -> $networkKey")
        evictConnections()
        invalidateEndpoint()
        if (networkKey != null) {
            refreshEndpointInBackground()
        }
    }

    fun onBackgrounded() {
        lastBackgroundedAtMs = clock()
        DiagLog.log("net", "backgrounded")
    }

    fun onForegroundResume(): Boolean {
        val backgroundedAt = lastBackgroundedAtMs ?: return false
        lastBackgroundedAtMs = null
        val idleMs = clock() - backgroundedAt
        if (idleMs < resumeIdleThresholdMs) {
            DiagLog.log("net", "resume idle=${idleMs}ms (<threshold)")
            return false
        }
        DiagLog.log("net", "resume idle=${idleMs}ms evict+refresh")
        evictConnections()
        refreshEndpointInBackground()
        return true
    }

    companion object {
        const val DEFAULT_RESUME_IDLE_THRESHOLD_MS = 30_000L
    }
}

@Singleton
class AndroidServerReconnectCoordinator
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val baseOkHttpClient: OkHttpClient,
        private val endpointSelector: ServerEndpointSelector,
    ) : ServerReconnectCoordinator {
        private val started = AtomicBoolean(false)

        private val handler =
            ReconnectStateHandler(
                evictConnections = { baseOkHttpClient.connectionPool.evictAll() },
                invalidateEndpoint = { endpointSelector.invalidate() },
                refreshEndpointInBackground = { endpointSelector.refreshInBackground() },
            )

        @SuppressLint("MissingPermission")
        override fun startMonitoring() {
            if (!hasNetworkStatePermission(context)) return
            if (!started.compareAndSet(false, true)) return
            val connectivityManager =
                context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return
            runCatching {
                connectivityManager.registerDefaultNetworkCallback(
                    object : ConnectivityManager.NetworkCallback() {
                        @SuppressLint("MissingPermission")
                        override fun onAvailable(network: Network) {
                            val caps =
                                runCatching { connectivityManager.getNetworkCapabilities(network) }.getOrNull()
                            val key = networkKey(network, caps)
                            DiagLog.log("net", "onAvailable $key")
                            handler.onNetworkChanged(key)
                        }

                        override fun onCapabilitiesChanged(
                            network: Network,
                            networkCapabilities: NetworkCapabilities,
                        ) {
                            handler.onNetworkChanged(networkKey(network, networkCapabilities))
                        }

                        override fun onLost(network: Network) {
                            DiagLog.log("net", "onLost $network")
                            handler.onNetworkChanged(null)
                        }
                    },
                )
            }
        }

        override fun onBackgrounded() {
            handler.onBackgrounded()
        }

        override fun onForegroundResume(): Boolean = handler.onForegroundResume()

        private fun networkKey(
            network: Network,
            capabilities: NetworkCapabilities?,
        ): String {
            val transportMask =
                buildString {
                    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) append('W')
                    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true) append('E')
                    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) append('V')
                    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) append('C')
                }
            return "$network:$transportMask"
        }
    }

private fun hasNetworkStatePermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_NETWORK_STATE) ==
        PackageManager.PERMISSION_GRANTED

/**
 * Returns true when the active network can reasonably reach a LAN address
 * (Wi-Fi, Ethernet, or VPN). Returns true if connectivity cannot be inspected.
 */
@SuppressLint("MissingPermission")
internal fun isOnLocalCapableNetwork(context: Context): Boolean {
    if (!hasNetworkStatePermission(context)) return true
    val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
    val activeNetwork = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
}
