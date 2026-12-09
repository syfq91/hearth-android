package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.SystemApi
import com.hearth.android.core.api.generated.infrastructure.ApiClient
import com.hearth.android.core.api.generated.models.ComponentHealth
import com.hearth.android.core.api.generated.models.HealthResponse
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeneratedClientTest {
    @Test
    fun `SystemApi deserializes health response`() =
        runTest {
            val healthJson =
                """
                {
                  "status": "ok",
                  "version": "1.0.0",
                  "database": {"status": "ok", "detail": null},
                  "ffmpeg": {"status": "ok", "detail": null, "version": "7.1.5"},
                  "vaapi": {"status": "ok", "detail": null, "device": "/dev/dri/renderD128", "driver": "iHD"}
                }
                """.trimIndent()

            val api = createStubbedSystemApi("/api/v1/health" to healthJson)
            val response = api.healthApiV1HealthGet()

            assertTrue(response.isSuccessful)
            val body = response.body()
            assertNotNull(body)
            assertEquals(HealthResponse.Status.OK, body?.status)
            assertEquals("1.0.0", body?.version)
            assertEquals(ComponentHealth.Status.OK, body?.database?.status)
            assertEquals("7.1.5", body?.ffmpeg?.version)
        }

    @Test
    fun `SystemApi deserializes version response`() =
        runTest {
            val versionJson =
                """
                {
                  "name": "hearth",
                  "version": "1.0.0",
                  "api_version": "v1",
                  "python_version": "3.12.16"
                }
                """.trimIndent()

            val api = createStubbedSystemApi("/api/v1/version" to versionJson)
            val response = api.versionApiV1VersionGet()

            assertTrue(response.isSuccessful)
            val body = response.body()
            assertNotNull(body)
            assertEquals("hearth", body?.name)
            assertEquals("1.0.0", body?.version)
            assertEquals("v1", body?.apiVersion)
            assertEquals("3.12.16", body?.pythonVersion)
        }

    private fun createStubbedSystemApi(vararg routes: Pair<String, String>): SystemApi {
        val routeMap = routes.toMap()
        val interceptor =
            Interceptor { chain ->
                val request = chain.request()
                val bodyJson = routeMap[request.url.encodedPath] ?: "{}"
                Response
                    .Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(if (routeMap.containsKey(request.url.encodedPath)) 200 else 404)
                    .message("OK")
                    .body(bodyJson.toResponseBody("application/json".toMediaType()))
                    .build()
            }

        val okHttpBuilder = OkHttpClient.Builder().addInterceptor(interceptor)
        val client = ApiClient(baseUrl = "http://localhost/", okHttpClientBuilder = okHttpBuilder)
        return client.createService(SystemApi::class.java)
    }
}
