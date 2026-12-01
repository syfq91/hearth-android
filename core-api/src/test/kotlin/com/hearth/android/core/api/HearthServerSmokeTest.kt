package com.hearth.android.core.api

import com.hearth.android.core.api.generated.apis.SystemApi
import com.hearth.android.core.api.generated.infrastructure.ApiClient
import com.hearth.android.core.api.generated.models.HealthResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthServerSmokeTest {
    @Test
    fun `health and version endpoints respond from local Hearth server`() =
        runTest {
            val rawUrl =
                System.getProperty("hearth.test.url")
                    ?: System.getenv("HEARTH_TEST_URL")
            val baseUrl = rawUrl?.takeIf { it.isNotBlank() }
            assumeTrue(
                "Set -Dhearth.test.url=http://localhost:8009 or HEARTH_TEST_URL to run live smoke tests",
                baseUrl != null,
            )
            if (baseUrl == null) return@runTest

            val api = ApiClient(baseUrl = baseUrl).createService(SystemApi::class.java)

            val healthResponse = api.healthApiV1HealthGet()
            assertTrue("Expected 2xx from /api/v1/health, got ${healthResponse.code()}", healthResponse.isSuccessful)
            val health = healthResponse.body()
            assertNotNull(health)
            assertEquals(HealthResponse.Status.OK, health?.status)
            assertTrue(health?.version?.isNotBlank() == true)

            val versionResponse = api.versionApiV1VersionGet()
            assertTrue("Expected 2xx from /api/v1/version, got ${versionResponse.code()}", versionResponse.isSuccessful)
            val version = versionResponse.body()
            assertNotNull(version)
            assertEquals("hearth", version?.name)
            assertTrue(version?.apiVersion?.isNotBlank() == true)
        }
}
