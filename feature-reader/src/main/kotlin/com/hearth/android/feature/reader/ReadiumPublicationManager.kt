package com.hearth.android.feature.reader

import android.content.Context
import com.hearth.android.core.model.BookTocEntry
import com.hearth.android.core.model.sanitizePathSegment
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.readium.adapter.pdfium.document.PdfiumDocumentFactory
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface PublicationLoader {
    suspend fun openPublication(file: File): Result<Publication>

    suspend fun getPositions(publication: Publication): Result<List<Locator>>

    fun cacheFileFor(
        bookId: String,
        format: String,
    ): File

    /** Migrates legacy cache files and prunes stale ones. No-op by default. */
    suspend fun prepareCache() {}
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ReaderModule {
    @Binds
    @Singleton
    abstract fun bindPublicationLoader(impl: ReadiumPublicationManager): PublicationLoader
}

/**
 * Opens local EPUB (and Readium-supported) files into a [Publication] and extracts TOC entries.
 */
@Singleton
class ReadiumPublicationManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : PublicationLoader {
        private val httpClient by lazy { DefaultHttpClient() }
        private val assetRetriever by lazy { AssetRetriever(context.contentResolver, httpClient) }
        private val publicationOpener by lazy {
            PublicationOpener(
                publicationParser =
                    DefaultPublicationParser(
                        context = context,
                        httpClient = httpClient,
                        assetRetriever = assetRetriever,
                        pdfFactory = PdfiumDocumentFactory(context),
                    ),
            )
        }

        override fun cacheFileFor(
            bookId: String,
            format: String,
        ): File = File(booksDir(), "${sanitizePathSegment(bookId)}.${sanitizePathSegment(format)}")

        override suspend fun prepareCache() =
            withContext(Dispatchers.IO) {
                val dir = booksDir().apply { mkdirs() }
                migrateLegacyCache(File(context.cacheDir, "books"), dir)
                pruneCacheDir(dir, System.currentTimeMillis())
            }

        private fun booksDir(): File = File(context.filesDir, "books")

        override suspend fun getPositions(publication: Publication): Result<List<Locator>> =
            withContext(Dispatchers.IO) {
                try {
                    Result.success(publication.positions())
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        override suspend fun openPublication(file: File): Result<Publication> =
            withContext(Dispatchers.IO) {
                try {
                    val asset =
                        assetRetriever.retrieve(file).getOrElse { error ->
                            return@withContext Result.failure(
                                IOException("Failed to retrieve publication asset: ${error.message}"),
                            )
                        }
                    val publication =
                        publicationOpener.open(asset, allowUserInteraction = false).getOrElse { error ->
                            asset.close()
                            return@withContext Result.failure(
                                IOException("Failed to open publication: ${error.message}"),
                            )
                        }
                    Result.success(publication)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        companion object {
            private const val DAY_MS = 24L * 60L * 60L * 1000L
            private const val TMP_MAX_AGE_MS = DAY_MS
            private const val BOOK_MAX_AGE_MS = 30L * DAY_MS

            fun extractToc(publication: Publication): List<BookTocEntry> = publication.tableOfContents.map { it.toTocEntry() }

            /**
             * Copies book files cached under the legacy `cacheDir/books`
             * location into the persistent books directory. Existing
             * destination files win; partial `.tmp` downloads are skipped.
             */
            internal fun migrateLegacyCache(
                legacyDir: File,
                booksDir: File,
            ) {
                if (!legacyDir.isDirectory) return
                booksDir.mkdirs()
                legacyDir.listFiles()?.forEach { legacy ->
                    if (!legacy.isFile || legacy.name.endsWith(".tmp")) return@forEach
                    val dest = File(booksDir, legacy.name)
                    if (dest.exists() && dest.length() > 0L) return@forEach
                    runCatching { legacy.copyTo(dest, overwrite = true) }
                }
            }

            /**
             * Deletes partial downloads older than a day and cached books
             * untouched for 30 days (with their `.meta` validators). Explicit
             * user downloads live in a separate directory and are never pruned.
             */
            internal fun pruneCacheDir(
                dir: File,
                nowMs: Long,
            ) {
                if (!dir.isDirectory) return
                dir.listFiles()?.forEach { file ->
                    val ageMs = nowMs - file.lastModified()
                    when {
                        file.name.endsWith(".tmp") -> if (ageMs > TMP_MAX_AGE_MS) file.delete()
                        file.name.endsWith(".meta") -> if (ageMs > BOOK_MAX_AGE_MS) file.delete()
                        ageMs > BOOK_MAX_AGE_MS -> {
                            file.delete()
                            File(dir, "${file.name}.meta").delete()
                        }
                    }
                }
            }

            private fun Link.toTocEntry(): BookTocEntry =
                BookTocEntry(
                    title = title ?: href.toString(),
                    href = href.toString(),
                    children = children.map { it.toTocEntry() },
                )
        }
    }
