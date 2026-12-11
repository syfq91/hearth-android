package com.hearth.android.core.api

import java.io.File
import java.util.Properties

/**
 * Validators stored next to a downloaded book file so a cached copy can be
 * revalidated against the server with a conditional HEAD request.
 */
data class BookFileMeta(
    val eTag: String? = null,
    val lastModified: String? = null,
    val contentLength: Long = 0L,
) {
    fun writeTo(bookFile: File) {
        val properties = Properties()
        eTag?.let { properties.setProperty(KEY_ETAG, it) }
        lastModified?.let { properties.setProperty(KEY_LAST_MODIFIED, it) }
        if (contentLength > 0L) properties.setProperty(KEY_CONTENT_LENGTH, contentLength.toString())
        metaFileFor(bookFile).outputStream().use { properties.store(it, null) }
    }

    companion object {
        private const val KEY_ETAG = "etag"
        private const val KEY_LAST_MODIFIED = "last_modified"
        private const val KEY_CONTENT_LENGTH = "content_length"

        fun metaFileFor(bookFile: File): File = File(bookFile.parentFile, "${bookFile.name}.meta")

        fun read(bookFile: File): BookFileMeta? {
            val metaFile = metaFileFor(bookFile)
            if (!metaFile.exists()) return null
            val properties =
                runCatching {
                    Properties().apply { metaFile.inputStream().use { load(it) } }
                }.getOrNull() ?: return null
            val meta =
                BookFileMeta(
                    eTag = properties.getProperty(KEY_ETAG),
                    lastModified = properties.getProperty(KEY_LAST_MODIFIED),
                    contentLength = properties.getProperty(KEY_CONTENT_LENGTH)?.toLongOrNull() ?: 0L,
                )
            return if (meta.eTag == null && meta.lastModified == null && meta.contentLength <= 0L) null else meta
        }

        /**
         * Decides whether a cached copy still matches the server. [headStatusCode]
         * 304 means the conditional validators matched. Otherwise the ETag wins
         * when both sides have one; content length is the fallback signal.
         */
        fun isFresh(
            meta: BookFileMeta,
            headETag: String?,
            headContentLength: Long,
            headStatusCode: Int,
        ): Boolean =
            when {
                headStatusCode == 304 -> true
                headETag != null && meta.eTag != null -> headETag == meta.eTag
                headContentLength > 0L && meta.contentLength > 0L -> headContentLength == meta.contentLength
                else -> false
            }
    }
}
