package com.hearth.android.core.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class BookFileMetaTest {
    @Test
    fun `meta round-trips through sidecar file`() {
        val dir = Files.createTempDirectory("book-meta").toFile()
        val bookFile = File(dir, "book-1.epub").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val meta =
            BookFileMeta(
                eTag = "\"abc123\"",
                lastModified = "Wed, 01 Jan 2026 00:00:00 GMT",
                contentLength = 123456L,
            )

        meta.writeTo(bookFile)

        assertEquals(meta, BookFileMeta.read(bookFile))
    }

    @Test
    fun `missing sidecar reads as null`() {
        val dir = Files.createTempDirectory("book-meta").toFile()
        val bookFile = File(dir, "book-2.epub").apply { writeBytes(byteArrayOf(1)) }

        assertNull(BookFileMeta.read(bookFile))
    }

    @Test
    fun `freshness prefers 304 then etag then length`() {
        val meta = BookFileMeta(eTag = "\"v1\"", contentLength = 100L)

        assertTrue(BookFileMeta.isFresh(meta, headETag = null, headContentLength = -1L, headStatusCode = 304))
        assertTrue(BookFileMeta.isFresh(meta, headETag = "\"v1\"", headContentLength = 999L, headStatusCode = 200))
        assertFalse(BookFileMeta.isFresh(meta, headETag = "\"v2\"", headContentLength = 100L, headStatusCode = 200))

        val lengthOnly = BookFileMeta(contentLength = 100L)
        assertTrue(BookFileMeta.isFresh(lengthOnly, headETag = null, headContentLength = 100L, headStatusCode = 200))
        assertFalse(BookFileMeta.isFresh(lengthOnly, headETag = null, headContentLength = 101L, headStatusCode = 200))
        assertFalse(
            BookFileMeta.isFresh(
                BookFileMeta(),
                headETag = null,
                headContentLength = -1L,
                headStatusCode = 200,
            ),
        )
    }
}
