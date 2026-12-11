package com.hearth.android.feature.reader

import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import okio.buffer
import okio.source
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

data class CbzPageData(
    val archivePath: String,
    val entryName: String,
)

/**
 * Reads image entries directly from a local `.cbz` archive without Readium.
 */
object CbzArchiveReader {
    internal val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "bmp")

    fun listImageEntries(file: File): List<String> {
        if (!file.exists() || file.length() <= 0L) return emptyList()
        return runCatching {
            ZipFile(file).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .filter { entry ->
                        !entry.isDirectory &&
                            !entry.name.startsWith("__MACOSX/") &&
                            !entry.name.substringAfterLast('/').startsWith(".") &&
                            entry.name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
                    }.map { it.name }
                    .sortedWith(NATURAL_PATH_COMPARATOR)
                    .toList()
            }
        }.getOrDefault(emptyList())
    }

    internal val NATURAL_PATH_COMPARATOR: Comparator<String> =
        Comparator { a, b -> compareNatural(a, b) }

    private fun compareNatural(
        a: String,
        b: String,
    ): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                var ia = i
                while (ia < a.length && a[ia].isDigit()) ia++
                var jb = j
                while (jb < b.length && b[jb].isDigit()) jb++
                val numA = a.substring(i, ia).trimStart('0')
                val numB = b.substring(j, jb).trimStart('0')
                if (numA.length != numB.length) return numA.length.compareTo(numB.length)
                val cmp = numA.compareTo(numB)
                if (cmp != 0) return cmp
                val rawLenCmp = (ia - i).compareTo(jb - j)
                if (rawLenCmp != 0) return rawLenCmp
                i = ia
                j = jb
            } else {
                val cmp = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (cmp != 0) return cmp
                i++
                j++
            }
        }
        return a.length.compareTo(b.length)
    }
}

class CbzPageKeyer : Keyer<CbzPageData> {
    override fun key(
        data: CbzPageData,
        options: Options,
    ): String = cbzCacheKey(data)
}

internal fun cbzCacheKey(data: CbzPageData): String = "cbz:${data.archivePath}:${data.entryName}"

@OptIn(ExperimentalCoilApi::class)
class CbzPageFetcherFactory : Fetcher.Factory<CbzPageData> {
    override fun create(
        data: CbzPageData,
        options: Options,
        imageLoader: ImageLoader,
    ): Fetcher =
        Fetcher {
            val mimeType = mimeTypeForEntry(data.entryName)
            val diskCache = imageLoader.diskCache
            val cacheKey = cbzCacheKey(data)

            if (diskCache != null && options.diskCachePolicy.readEnabled) {
                diskCache.openSnapshot(cacheKey)?.let { snapshot ->
                    return@Fetcher SourceResult(
                        source =
                            ImageSource(
                                file = snapshot.data,
                                fileSystem = diskCache.fileSystem,
                                diskCacheKey = cacheKey,
                                closeable = snapshot,
                            ),
                        mimeType = mimeType,
                        dataSource = DataSource.DISK,
                    )
                }
            }

            ZipFile(data.archivePath).use { archive ->
                val entry =
                    archive.getEntry(data.entryName)
                        ?: throw IOException("Missing CBZ entry: ${data.entryName}")

                if (diskCache != null && options.diskCachePolicy.writeEnabled) {
                    val editor = diskCache.openEditor(cacheKey)
                    if (editor != null) {
                        var committed = false
                        try {
                            diskCache.fileSystem.write(editor.data) {
                                archive.getInputStream(entry).source().use { source ->
                                    writeAll(source)
                                }
                            }
                            val snapshot = editor.commitAndOpenSnapshot()
                            committed = true
                            if (snapshot != null) {
                                return@Fetcher SourceResult(
                                    source =
                                        ImageSource(
                                            file = snapshot.data,
                                            fileSystem = diskCache.fileSystem,
                                            diskCacheKey = cacheKey,
                                            closeable = snapshot,
                                        ),
                                    mimeType = mimeType,
                                    dataSource = DataSource.DISK,
                                )
                            }
                        } finally {
                            if (!committed) {
                                editor.abort()
                            }
                        }
                    }
                }

                val bytes = archive.getInputStream(entry).use { it.readBytes() }
                val buffer = okio.Buffer().write(bytes)
                SourceResult(
                    source = ImageSource(buffer, options.context),
                    mimeType = mimeType,
                    dataSource = DataSource.DISK,
                ) as FetchResult
            }
        }

    private fun mimeTypeForEntry(entryName: String): String =
        when (entryName.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "avif" -> "image/avif"
            "bmp" -> "image/bmp"
            else -> "image/jpeg"
        }
}
