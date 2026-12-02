package com.hearth.android.feature.reader

import android.content.Context
import com.hearth.android.core.model.BookTocEntry
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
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

    suspend fun getPositions(publication: Publication): List<Locator>

    fun cacheFileFor(
        bookId: String,
        format: String,
    ): File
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
        ): File = File(File(context.cacheDir, "books"), "$bookId.$format")

        override suspend fun getPositions(publication: Publication): List<Locator> =
            withContext(Dispatchers.IO) {
                runCatching { publication.positions() }.getOrDefault(emptyList())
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
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }

        companion object {
            fun extractToc(publication: Publication): List<BookTocEntry> = publication.tableOfContents.map { it.toTocEntry() }

            private fun Link.toTocEntry(): BookTocEntry =
                BookTocEntry(
                    title = title ?: href.toString(),
                    href = href.toString(),
                    children = children.map { it.toTocEntry() },
                )
        }
    }
