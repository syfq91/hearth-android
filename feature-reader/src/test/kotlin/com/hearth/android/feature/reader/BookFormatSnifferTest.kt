package com.hearth.android.feature.reader

import com.hearth.android.core.model.ReaderFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BookFormatSnifferTest {
    @Test
    fun `detects pdf by header`() {
        val file = tempFile("%PDF-1.7\n".toByteArray())

        assertEquals(ReaderFormat.PDF, BookFormatSniffer.detect(file))
    }

    @Test
    fun `detects cbr by rar header`() {
        val file = tempFile(byteArrayOf(0x52, 0x61, 0x72, 0x21, 0x1A, 0x07, 0x00))

        assertEquals(ReaderFormat.CBR, BookFormatSniffer.detect(file))
    }

    @Test
    fun `detects epub zip by container entry`() {
        val file =
            zipFile(
                "META-INF/container.xml" to "<container/>".toByteArray(),
                "OEBPS/ch1.xhtml" to "<html/>".toByteArray(),
            )

        assertEquals(ReaderFormat.EPUB, BookFormatSniffer.detect(file))
    }

    @Test
    fun `detects cbz zip by image entries`() {
        val file =
            zipFile(
                "007.jpg" to byteArrayOf(1, 2),
                "ComicInfo.xml" to "<ComicInfo/>".toByteArray(),
            )

        assertEquals(ReaderFormat.CBZ, BookFormatSniffer.detect(file))
    }

    @Test
    fun `unknown and missing files detect as null`() {
        assertNull(BookFormatSniffer.detect(tempFile("plain text".toByteArray())))
        assertNull(BookFormatSniffer.detect(File(Files.createTempDirectory("sniff").toFile(), "missing.epub")))
    }

    private fun tempFile(bytes: ByteArray): File =
        Files
            .createTempFile("sniff-", ".bin")
            .toFile()
            .apply {
                writeBytes(bytes)
                deleteOnExit()
            }

    private fun zipFile(vararg entries: Pair<String, ByteArray>): File {
        val file = Files.createTempFile("sniff-", ".zip").toFile()
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        file.deleteOnExit()
        return file
    }
}
