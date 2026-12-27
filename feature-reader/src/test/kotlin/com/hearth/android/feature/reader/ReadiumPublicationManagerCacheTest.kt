package com.hearth.android.feature.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ReadiumPublicationManagerCacheTest {
    private val dayMs = 24L * 60L * 60L * 1000L

    @Test
    fun `prune deletes old tmp and untouched books with meta but keeps fresh files`() {
        val dir = Files.createTempDirectory("prune-books").toFile()
        val nowMs = 100L * dayMs

        fun aged(
            name: String,
            ageDays: Long,
        ): File =
            File(dir, name).apply {
                writeBytes(byteArrayOf(1))
                setLastModified(nowMs - ageDays * dayMs)
            }

        val oldTmp = aged("book-1.epub.tmp", 2)
        val freshTmp = aged("book-2.epub.tmp", 0)
        val oldBook = aged("book-3.epub", 31)
        val oldMeta = aged("book-3.epub.meta", 31)
        val freshBook = aged("book-4.epub", 1)
        val freshMeta = aged("book-4.epub.meta", 1)

        ReadiumPublicationManager.pruneCacheDir(dir, nowMs)

        assertFalse(oldTmp.exists())
        assertTrue(freshTmp.exists())
        assertFalse(oldBook.exists())
        assertFalse(oldMeta.exists())
        assertTrue(freshBook.exists())
        assertTrue(freshMeta.exists())
    }
}
