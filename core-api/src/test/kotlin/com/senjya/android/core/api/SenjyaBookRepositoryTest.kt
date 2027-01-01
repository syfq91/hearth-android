package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.BooksApi
import com.senjya.android.core.model.LoginResult
import com.senjya.android.core.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class SenjyaBookRepositoryTest {
    @Test
    fun `comicPageUrl builds expected URL with optional width`() {
        val serverStore =
            InMemoryServerConfigStore(
                ServerConfig(baseUrl = "http://192.168.0.100:8009/", allowCleartext = true),
            )
        val factory = SenjyaServiceFactory(serverStore, InMemoryTokenStore(), OkHttpClient(), SessionExpiryBus())
        val repo = SenjyaBookRepository(factory, ioDispatcher = Dispatchers.IO)

        assertEquals(
            "http://192.168.0.100:8009/api/v1/books/book-1/pages/3",
            repo.comicPageUrl("book-1", 3),
        )
        assertEquals(
            "http://192.168.0.100:8009/api/v1/books/book-1/pages/3?width=1080",
            repo.comicPageUrl("book-1", 3, width = 1080),
        )
    }

    @Test
    fun `downloadBookFile streams response directly to disk and writes meta`() =
        runTest {
            val server = MockWebServer()
            val payload = ByteArray(64 * 1024) { (it % 251).toByte() }
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("ETag", "\"v1\"")
                    .setBody(okio.Buffer().write(payload)),
            )
            server.start()
            val tempDir =
                kotlin.io.path
                    .createTempDirectory("senjya-dl-test-")
                    .toFile()
            try {
                val serverStore =
                    InMemoryServerConfigStore(
                        ServerConfig(
                            baseUrl =
                                server
                                    .url("/")
                                    .toString()
                                    .trimEnd('/'),
                            allowCleartext = true,
                        ),
                    )
                val factory = SenjyaServiceFactory(serverStore, InMemoryTokenStore(), OkHttpClient(), SessionExpiryBus())
                val repo = SenjyaBookRepository(factory, ioDispatcher = Dispatchers.IO)
                val dest = File(tempDir, "book-1.cbz")

                val result = repo.downloadBookFile("book-1", "cbz", dest).getOrThrow()

                assertEquals(dest, result)
                assertArrayEquals(payload, dest.readBytes())
                assertEquals("\"v1\"", BookFileMeta.read(dest)?.eTag)
                val request = server.takeRequest()
                assertEquals("GET", request.method)
                assertEquals("/api/v1/books/book-1/file/cbz", request.path)
            } finally {
                tempDir.deleteRecursively()
                server.shutdown()
            }
        }

    @Test
    fun `live server downloads epub and syncs reading progress`() =
        runTest {
            val url = System.getProperty("senjya.test.url")?.takeIf { it.isNotBlank() }
            val user = System.getProperty("senjya.test.user")?.takeIf { it.isNotBlank() }
            val password = System.getProperty("senjya.test.password")?.takeIf { it.isNotBlank() }
            assumeTrue(
                "Set -Dsenjya.test.url, -Dsenjya.test.user, -Dsenjya.test.password",
                url != null && user != null && password != null,
            )
            if (url == null || user == null || password == null) return@runTest

            val serverStore =
                InMemoryServerConfigStore(
                    ServerConfig(
                        baseUrl = url.trimEnd('/'),
                        allowCleartext = url.startsWith("http://", ignoreCase = true),
                    ),
                )
            val tokenStore = InMemoryTokenStore()
            val client = OkHttpClient()
            val authRepo =
                SenjyaAuthRepository(serverStore, tokenStore, client, catalogCache = NoOpCatalogCache, ioDispatcher = Dispatchers.IO)
            assertTrue(authRepo.login(user, password) is LoginResult.Success)

            val factory = SenjyaServiceFactory(serverStore, tokenStore, client, SessionExpiryBus())
            val booksApi = factory.createAuthenticatedService(BooksApi::class.java)!!
            val listResp = booksApi.listBooksApiV1BooksGet(limit = 20)
            assertTrue(listResp.isSuccessful)
            val epubBook = listResp.body()?.items?.firstOrNull { it.formats?.contains("epub") == true }
            assertNotNull("Expected an EPUB book on test server", epubBook)
            val bookId = epubBook!!.id

            val repo = SenjyaBookRepository(factory, ioDispatcher = Dispatchers.IO)
            val detail = repo.getBookDetail(bookId).getOrThrow()
            assertEquals(bookId, detail.id)
            assertTrue(detail.formats.contains("epub"))

            val tempFile = File.createTempFile("senjya-test-", ".epub")
            try {
                val downloaded = repo.downloadBookFile(bookId, "epub", tempFile).getOrThrow()
                assertTrue(downloaded.exists() && downloaded.length() > 0L)
            } finally {
                tempFile.delete()
            }

            val updated =
                repo
                    .updateReadingProgress(
                        bookId = bookId,
                        locator = "epubcfi(/6/4!/4/2)",
                        percentage = 12.34,
                        completed = false,
                        deviceName = "senjya-android-test",
                    ).getOrThrow()
            assertEquals(bookId, updated.bookId)
            assertEquals("epubcfi(/6/4!/4/2)", updated.locator)
            assertEquals(12.34, updated.percentage, 0.01)

            val fetched = repo.getReadingProgress(bookId).getOrThrow()
            assertNotNull(fetched)
            assertEquals("epubcfi(/6/4!/4/2)", fetched!!.locator)

            val cbzBook = listResp.body()?.items?.firstOrNull { it.formats?.contains("cbz") == true }
            if (cbzBook != null) {
                val cbzDetail = repo.getBookDetail(cbzBook.id).getOrThrow()
                assertTrue(cbzDetail.formats.contains("cbz"))
                val pageUrl = repo.comicPageUrl(cbzBook.id, 1, width = 720)
                assertNotNull(pageUrl)
                val req =
                    okhttp3.Request
                        .Builder()
                        .url(pageUrl!!)
                        .build()
                repo.authenticatedOkHttpClient().newCall(req).execute().use { resp ->
                    assertTrue("Expected comic page 1 HTTP 200, got ${resp.code}", resp.isSuccessful)
                    assertTrue((resp.body?.bytes()?.size ?: 0) > 0)
                }
            }

            authRepo.logout()
        }
}
