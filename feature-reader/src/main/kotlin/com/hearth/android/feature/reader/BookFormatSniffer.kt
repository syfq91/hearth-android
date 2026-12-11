package com.hearth.android.feature.reader

import com.hearth.android.core.model.ReaderFormat
import java.io.File
import java.util.zip.ZipFile

/**
 * Detects a book file's real format from its contents, independent of the
 * server-reported format or file extension. Used as a fallback when the
 * declared format does not match the downloaded bytes.
 */
object BookFormatSniffer {
    private val PDF_HEADER = byteArrayOf(0x25, 0x50, 0x44, 0x46) // %PDF
    private val RAR_HEADER = byteArrayOf(0x52, 0x61, 0x72, 0x21) // Rar!
    private const val EPUB_CONTAINER_ENTRY = "META-INF/container.xml"

    fun detect(file: File): ReaderFormat? {
        if (!file.exists() || file.length() <= 0L) return null
        if (startsWith(file, PDF_HEADER)) return ReaderFormat.PDF
        if (startsWith(file, RAR_HEADER)) return ReaderFormat.CBR
        return detectZipFormat(file)
    }

    private fun startsWith(
        file: File,
        header: ByteArray,
    ): Boolean {
        val bytes = ByteArray(header.size)
        val read =
            runCatching {
                file.inputStream().use { it.read(bytes) }
            }.getOrDefault(-1)
        return read == header.size && bytes.contentEquals(header)
    }

    private fun detectZipFormat(file: File): ReaderFormat? =
        runCatching {
            ZipFile(file).use { zip ->
                val names =
                    zip
                        .entries()
                        .asSequence()
                        .map { it.name }
                        .toList()
                when {
                    EPUB_CONTAINER_ENTRY in names -> ReaderFormat.EPUB
                    names.any { it.isImageEntry() } -> ReaderFormat.CBZ
                    else -> null
                }
            }
        }.getOrNull()

    private fun String.isImageEntry(): Boolean {
        val fileName = substringAfterLast('/')
        if (fileName.startsWith(".")) return false
        return substringAfterLast('.', "").lowercase() in CbzArchiveReader.IMAGE_EXTENSIONS
    }
}
