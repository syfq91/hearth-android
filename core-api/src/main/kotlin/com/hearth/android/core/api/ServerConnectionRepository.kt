package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.SystemApi
import com.hearth.android.core.api.generated.infrastructure.ApiClient
import com.hearth.android.core.api.generated.models.HealthResponse
import com.hearth.android.core.model.ServerConfig
import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.core.model.ServerInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Validates, probes, and persists Hearth server connections.
 */
interface ServerConnectionRepository {
    suspend fun connect(
        rawUrl: String,
        allowCleartext: Boolean,
        localRawUrl: String? = null,
    ): ServerConnectionResult
}

class NoOpServerConnectionRepository : ServerConnectionRepository {
    override suspend fun connect(
        rawUrl: String,
        allowCleartext: Boolean,
        localRawUrl: String?,
    ): ServerConnectionResult = ServerConnectionResult.Unreachable("Server connection not configured")
}

@Singleton
class HearthServerConnectionRepository
    @Inject
    constructor(
        private val serverConfigStore: ServerConfigStore,
        private val baseOkHttpClient: OkHttpClient,
        private val catalogCache: CatalogCache,
        private val endpointSelector: ServerEndpointSelector,
    ) : ServerConnectionRepository {
        constructor(
            serverConfigStore: ServerConfigStore,
            baseOkHttpClient: OkHttpClient,
            catalogCache: CatalogCache = NoOpCatalogCache,
        ) : this(
            serverConfigStore = serverConfigStore,
            baseOkHttpClient = baseOkHttpClient,
            catalogCache = catalogCache,
            endpointSelector =
                ServerEndpointSelector(
                    serverConfigStore = serverConfigStore,
                    probeLocal = { config -> probeLocalEndpoint(baseOkHttpClient, config) },
                ),
        )

        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        private val probeDispatcher = Dispatcher()

        override suspend fun connect(
            rawUrl: String,
            allowCleartext: Boolean,
            localRawUrl: String?,
        ): ServerConnectionResult {
            val validation = ServerUrlValidator.validate(rawUrl)
            if (validation is ServerUrlValidator.ValidationResult.Invalid) {
                return ServerConnectionResult.InvalidUrl(validation.error)
            }
            val valid = validation as ServerUrlValidator.ValidationResult.Valid

            val localInput = localRawUrl?.trim().orEmpty()
            val localValid =
                if (localInput.isEmpty()) {
                    null
                } else {
                    when (val localValidation = ServerUrlValidator.validate(localInput)) {
                        is ServerUrlValidator.ValidationResult.Invalid ->
                            return ServerConnectionResult.InvalidLocalUrl(localValidation.error)
                        is ServerUrlValidator.ValidationResult.Valid -> localValidation
                    }
                }

            if ((valid.isCleartext || localValid?.isCleartext == true) && !allowCleartext) {
                return ServerConnectionResult.CleartextNotAllowed
            }

            val (primary, local) =
                coroutineScope {
                    val primaryDeferred = async { probePreferredEndpoint(valid, allowCleartext) }
                    val localDeferred = localValid?.let { async { probePreferredEndpoint(it, allowCleartext) } }
                    primaryDeferred.await() to localDeferred?.await()
                }
            val primarySuccess = primary.outcome as? EndpointProbe.Success
            val localSuccess = local?.outcome as? EndpointProbe.Success
            val chosen = primarySuccess ?: localSuccess
            if (chosen == null) {
                return (primary.outcome as EndpointProbe.Failure).result
            }

            val apiVersion = chosen.apiVersion
            val previousBaseUrl = serverConfigStore.get()?.baseUrl
            if (previousBaseUrl != null && previousBaseUrl != primary.baseUrl) {
                catalogCache.clearAll()
            }
            serverConfigStore.save(
                ServerConfig(
                    baseUrl = primary.baseUrl,
                    allowCleartext = allowCleartext,
                    localBaseUrl = local?.baseUrl,
                    serverVersion = chosen.serverVersion,
                    apiVersion = apiVersion.ifBlank { null },
                    serverBuild = chosen.build,
                    serverCommit = chosen.commit,
                ),
            )
            endpointSelector.invalidate()
            withContext(ioDispatcher) {
                baseOkHttpClient.connectionPool.evictAll()
            }
            endpointSelector.refreshInBackground()

            return ServerConnectionResult.Success(
                ServerInfo(
                    baseUrl = primary.baseUrl,
                    version = chosen.serverVersion,
                    apiVersion = apiVersion,
                    warning = ServerVersionWarning.evaluate(chosen.serverVersion, apiVersion),
                    build = chosen.build,
                    commit = chosen.commit,
                ),
            )
        }

        private suspend fun probePreferredEndpoint(
            valid: ServerUrlValidator.ValidationResult.Valid,
            allowCleartext: Boolean,
        ): ProbedEndpoint {
            val primaryOutcome = probeEndpoint(valid.normalizedUrl, allowCleartext)
            if (!valid.hasExplicitScheme &&
                allowCleartext &&
                primaryOutcome is EndpointProbe.Failure &&
                primaryOutcome.result is ServerConnectionResult.Unreachable
            ) {
                val httpUrl = "http://${valid.normalizedUrl.removePrefix("https://")}"
                return ProbedEndpoint(httpUrl, probeEndpoint(httpUrl, allowCleartext))
            }
            return ProbedEndpoint(valid.normalizedUrl, primaryOutcome)
        }

        private suspend fun probeEndpoint(
            baseUrl: String,
            allowCleartext: Boolean,
        ): EndpointProbe =
            withContext(ioDispatcher) {
                try {
                    val probeConfig = ServerConfig(baseUrl, allowCleartext)
                    val probeClientBuilder =
                        baseOkHttpClient
                            .newBuilder()
                            .dispatcher(probeDispatcher)
                            .connectTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            .readTimeout(PROBE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                            .addInterceptor(CleartextPolicyInterceptor { probeConfig })

                    val systemApi =
                        ApiClient(
                            baseUrl = baseUrl,
                            okHttpClientBuilder = probeClientBuilder,
                        ).createService(SystemApi::class.java)

                    val healthResponse = systemApi.healthApiV1HealthGet()
                    if (!healthResponse.isSuccessful) {
                        return@withContext EndpointProbe.Failure(
                            ServerConnectionResult.ServerError(
                                statusCode = healthResponse.code(),
                                message = healthResponse.message().ifBlank { "HTTP ${healthResponse.code()}" },
                            ),
                        )
                    }

                    val healthBody = healthResponse.body()
                    if (healthBody == null || healthBody.status != HealthResponse.Status.OK) {
                        return@withContext EndpointProbe.Failure(
                            ServerConnectionResult.Unreachable(
                                "Server health check did not report OK.",
                            ),
                        )
                    }

                    val versionResponse = systemApi.versionApiV1VersionGet()
                    if (!versionResponse.isSuccessful) {
                        return@withContext EndpointProbe.Failure(
                            ServerConnectionResult.ServerError(
                                statusCode = versionResponse.code(),
                                message = versionResponse.message().ifBlank { "HTTP ${versionResponse.code()}" },
                            ),
                        )
                    }

                    val versionBody = versionResponse.body()
                    val serverVersion = versionBody?.version ?: healthBody.version
                    val apiVersion = versionBody?.apiVersion.orEmpty()
                    val serverBuild = (versionBody?.build ?: healthBody.build)?.takeIf { it.isNotBlank() }
                    val serverCommit = versionBody?.commit?.takeIf { it.isNotBlank() }
                    EndpointProbe.Success(
                        serverVersion = serverVersion,
                        apiVersion = apiVersion,
                        build = serverBuild,
                        commit = serverCommit,
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: CleartextNotPermittedException) {
                    EndpointProbe.Failure(ServerConnectionResult.CleartextNotAllowed)
                } catch (e: IOException) {
                    EndpointProbe.Failure(
                        ServerConnectionResult.Unreachable(
                            e.localizedMessage ?: "Unable to reach server",
                        ),
                    )
                }
            }

        private data class ProbedEndpoint(
            val baseUrl: String,
            val outcome: EndpointProbe,
        )

        private sealed interface EndpointProbe {
            data class Success(
                val serverVersion: String,
                val apiVersion: String,
                val build: String? = null,
                val commit: String? = null,
            ) : EndpointProbe

            data class Failure(
                val result: ServerConnectionResult,
            ) : EndpointProbe
        }

        private companion object {
            const val PROBE_TIMEOUT_SECONDS = 8L
        }
    }
