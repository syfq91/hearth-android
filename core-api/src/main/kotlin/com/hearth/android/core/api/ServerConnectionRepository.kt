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
import kotlinx.coroutines.withContext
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
    ): ServerConnectionResult
}

@Singleton
class HearthServerConnectionRepository
    @Inject
    constructor(
        private val serverConfigStore: ServerConfigStore,
        private val baseOkHttpClient: OkHttpClient,
        private val catalogCache: CatalogCache = NoOpCatalogCache,
    ) : ServerConnectionRepository {
        private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO

        override suspend fun connect(
            rawUrl: String,
            allowCleartext: Boolean,
        ): ServerConnectionResult {
            val validation = ServerUrlValidator.validate(rawUrl)
            if (validation is ServerUrlValidator.ValidationResult.Invalid) {
                return ServerConnectionResult.InvalidUrl(validation.error)
            }
            val valid = validation as ServerUrlValidator.ValidationResult.Valid
            if (valid.isCleartext && !allowCleartext) {
                return ServerConnectionResult.CleartextNotAllowed
            }

            val primaryResult = probeServer(valid.normalizedUrl, allowCleartext)
            if (!valid.hasExplicitScheme &&
                primaryResult is ServerConnectionResult.Unreachable &&
                allowCleartext
            ) {
                val httpUrl = "http://${valid.normalizedUrl.removePrefix("https://")}"
                return probeServer(httpUrl, allowCleartext)
            }
            return primaryResult
        }

        private suspend fun probeServer(
            baseUrl: String,
            allowCleartext: Boolean,
        ): ServerConnectionResult =
            withContext(ioDispatcher) {
                try {
                    val probeConfig = ServerConfig(baseUrl, allowCleartext)
                    val probeClientBuilder =
                        baseOkHttpClient
                            .newBuilder()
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
                        return@withContext ServerConnectionResult.ServerError(
                            statusCode = healthResponse.code(),
                            message = healthResponse.message().ifBlank { "HTTP ${healthResponse.code()}" },
                        )
                    }

                    val healthBody = healthResponse.body()
                    if (healthBody == null || healthBody.status != HealthResponse.Status.OK) {
                        return@withContext ServerConnectionResult.Unreachable(
                            "Server health check did not report OK.",
                        )
                    }

                    val versionResponse = systemApi.versionApiV1VersionGet()
                    if (!versionResponse.isSuccessful) {
                        return@withContext ServerConnectionResult.ServerError(
                            statusCode = versionResponse.code(),
                            message = versionResponse.message().ifBlank { "HTTP ${versionResponse.code()}" },
                        )
                    }

                    val versionBody = versionResponse.body()
                    val serverVersion = versionBody?.version ?: healthBody.version
                    val apiVersion = versionBody?.apiVersion.orEmpty()

                    val previousBaseUrl = serverConfigStore.get()?.baseUrl
                    if (previousBaseUrl != null && previousBaseUrl != baseUrl) {
                        catalogCache.clearAll()
                    }
                    serverConfigStore.save(
                        ServerConfig(
                            baseUrl = baseUrl,
                            allowCleartext = allowCleartext,
                            serverVersion = serverVersion,
                            apiVersion = apiVersion.ifBlank { null },
                        ),
                    )

                    ServerConnectionResult.Success(
                        ServerInfo(
                            baseUrl = baseUrl,
                            version = serverVersion,
                            apiVersion = apiVersion,
                            warning = ServerVersionWarning.evaluate(serverVersion, apiVersion),
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: CleartextNotPermittedException) {
                    ServerConnectionResult.CleartextNotAllowed
                } catch (e: IOException) {
                    ServerConnectionResult.Unreachable(
                        e.localizedMessage ?: "Unable to reach server",
                    )
                }
            }

        private companion object {
            const val PROBE_TIMEOUT_SECONDS = 8L
        }
    }
