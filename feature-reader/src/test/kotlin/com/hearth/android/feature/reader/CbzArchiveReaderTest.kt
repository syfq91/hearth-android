package com.hearth.android.feature.reader

import android.content.Context
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class CbzArchiveReaderTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `listImageEntries sorts naturally and filters non-image and hidden entries`() {
        val cbz = tempFolder.newFile("comic.cbz")
        ZipOutputStream(cbz.outputStream()).use { zip ->
            listOf(
                "__MACOSX/._001.jpg",
                ".hidden.png",
                "chapter1/page10.jpg",
                "chapter1/page2.jpg",
                "chapter1/page1.png",
                "ComicInfo.xml",
            ).forEach { name ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
        }

        val entries = CbzArchiveReader.listImageEntries(cbz)
        assertEquals(
            listOf("chapter1/page1.png", "chapter1/page2.jpg", "chapter1/page10.jpg"),
            entries,
        )
    }

    @OptIn(ExperimentalCoilApi::class)
    @Test
    fun `fetcher caches extracted page in Coil disk cache with diskCacheKey for subsampling`() =
        runTest {
            val context: Context = RuntimeEnvironment.getApplication()
            val cbz = tempFolder.newFile("sample.cbz")
            val payload = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            ZipOutputStream(cbz.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("001.png"))
                zip.write(payload)
                zip.closeEntry()
            }

            val cacheDir = tempFolder.newFolder("coil_cache")
            val diskCache =
                DiskCache
                    .Builder()
                    .directory(cacheDir.toOkioPath())
                    .maxSizeBytes(1024L * 1024L)
                    .build()
            val imageLoader =
                ImageLoader
                    .Builder(context)
                    .diskCache(diskCache)
                    .build()

            try {
                val data = CbzPageData(archivePath = cbz.absolutePath, entryName = "001.png")
                val expectedKey = CbzPageKeyer().key(data, Options(context))
                val fetcher = CbzPageFetcherFactory().create(data, Options(context), imageLoader)

                val firstResult = fetcher.fetch() as SourceFetchResult
                assertEquals("image/png", firstResult.mimeType)
                assertNotNull(firstResult.source.fileOrNull())
                val cachedBytes = firstResult.source.source().readByteArray()
                assertTrue(payload.contentEquals(cachedBytes))
                firstResult.source.close()

                diskCache.openSnapshot(expectedKey).use { snapshot ->
                    assertNotNull(snapshot)
                }

                // Subsequent fetch should succeed from disk cache even if archive is removed.
                assertTrue(cbz.delete())
                val cachedResult =
                    CbzPageFetcherFactory()
                        .create(data, Options(context), imageLoader)
                        .fetch() as SourceFetchResult
                assertNotNull(cachedResult.source.fileOrNull())
                cachedResult.source.close()
            } finally {
                imageLoader.shutdown()
            }
        }
}
