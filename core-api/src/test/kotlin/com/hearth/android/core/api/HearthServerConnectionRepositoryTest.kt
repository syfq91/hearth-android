package com.hearth.android.core.api

import com.hearth.android.core.model.ServerConnectionResult
import com.hearth.android.core.model.UrlValidationError
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class HearthServerConnectionRepositoryTest {
    private val store = InMemoryServerConfigStore()
    private val repository = HearthServerConnectionRepository(store, OkHttpClient())

    @Test
    fun `invalid address returns InvalidUrl without saving`() =
        runTest {
            val result = repository.connect("   ", allowCleartext = false)
            assertEquals(ServerConnectionResult.InvalidUrl(UrlValidationError.EMPTY), result)
            assertNull(store.get())
        }

    @Test
    fun `http address without opt-in returns CleartextNotAllowed`() =
        runTest {
            val result = repository.connect("http://192.168.0.100:8009", allowCleartext = false)
            assertEquals(ServerConnectionResult.CleartextNotAllowed, result)
            assertNull(store.get())
        }

    @Test
    fun `unreachable address returns Unreachable`() =
        runTest {
            val result = repository.connect("http://127.0.0.1:1", allowCleartext = true)
            assertTrue("Expected Unreachable, got $result", result is ServerConnectionResult.Unreachable)
            assertNull(store.get())
        }

    @Test
    fun `live server connects and persists config`() =
        runTest {
            val rawUrl =
                System.getProperty("hearth.test.url")
                    ?: System.getenv("HEARTH_TEST_URL")
            val testUrl = rawUrl?.takeIf { it.isNotBlank() }
            assumeTrue("Set -Dhearth.test.url to run live connection test", testUrl != null)
            if (testUrl == null) return@runTest

            val isHttp = testUrl.startsWith("http://", ignoreCase = true)
            val result = repository.connect(testUrl, allowCleartext = isHttp)
            assertTrue("Expected Success, got $result", result is ServerConnectionResult.Success)
            val saved = store.get()
            assertEquals(testUrl.trimEnd('/'), saved?.baseUrl)
            assertEquals(isHttp, saved?.allowCleartext)
        }
}
