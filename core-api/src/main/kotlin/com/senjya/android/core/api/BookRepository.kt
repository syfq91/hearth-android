package com.senjya.android.core.api

import com.senjya.android.core.api.generated.apis.BooksApi
import com.senjya.android.core.api.generated.models.BookProgressRequest
import com.senjya.android.core.model.BookReadingProgress
import com.senjya.android.core.model.MediaDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides book metadata, file downloads, comic page URLs, and reading progress sync.
 */
interface BookRepository {
    suspend fun getBookDetail(bookId: String): Result<MediaDetail.Book>

    suspend fun downloadBookFile(
        bookId: String,
        format: String,
        destFile: File,
    ): Result<File>

    suspend fun getReadingProgress(bookId: String): Result<BookReadingProgress?>

    suspend fun updateReadingProgress(
        bookId: String,
        locator: String,
        percentage: Double,
        completed: Boolean = percentage >= COMPLETED_PERCENTAGE_THRESHOLD,
        deviceName: String? = null,
    ): Result<BookReadingProgress>

    fun comicPageUrl(
        bookId: String,
        pageNumber: Int,
        width: Int? = null,
    ): String?

    fun authenticatedOkHttpClient(): OkHttpClient

    companion object {
        const val COMPLETED_PERCENTAGE_THRESHOLD = 99.0
    }
}

@Singleton
class SenjyaBookRepository
    @Inject
    constructor(
        private val serviceFactory: SenjyaServiceFactory,
        @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : BookRepository {
        override suspend fun getBookDetail(bookId: String): Result<MediaDetail.Book> =
            withContext(ioDispatcher) {
                try {
                    val baseUrl =
                        serviceFactory.activeBaseUrl()
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val api =
                        serviceFactory.createAuthenticatedService(BooksApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.getBookDetailApiV1BooksBookIdGet(bookId)
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            SenjyaNetworkErrorMapper.httpFailure(
                                response.code(),
                                R.string.error_book_load_failed_format,
                                response.code(),
                            ),
                        )
                    }
                    val book = response.body() ?: return@withContext Result.failure(UserFacingException(R.string.error_empty_book_response))
                    Result.success(
                        MediaDetail.Book(
                            id = book.id,
                            title = book.title,
                            authorName = book.author?.name,
                            seriesName = book.series?.name,
                            year = book.year,
                            overview = book.overview,
                            formats = book.formats.orEmpty(),
                            pageCount = book.pageCount,
                            readingDirection = book.readingDirection,
                            publisher = book.publisher,
                            coverUrl = ImageUrlResolver.fromImageId(baseUrl, book.coverImageId),
                            progressPercent = book.progress?.percentage?.toDouble(),
                            libraryId = book.libraryId,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e.toUserFacingException())
                }
            }

        override suspend fun downloadBookFile(
            bookId: String,
            format: String,
            destFile: File,
        ): Result<File> =
            withContext(ioDispatcher) {
                try {
                    if (destFile.exists() && destFile.length() > 0L) {
                        val meta = BookFileMeta.read(destFile)
                        if (meta == null || isCachedBookFresh(bookId, format, meta)) {
                            return@withContext Result.success(destFile)
                        }
                    }
                    val baseUrl =
                        serviceFactory.activeBaseUrl()?.trimEnd('/')
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val request =
                        Request
                            .Builder()
                            .url("$baseUrl/api/v1/books/$bookId/file/$format")
                            .get()
                            .build()
                    val call = serviceFactory.createAuthenticatedOkHttpClient().newCall(request)
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            return@withContext Result.failure(
                                SenjyaNetworkErrorMapper.httpFailure(
                                    response.code,
                                    R.string.error_book_download_failed_format,
                                    format,
                                    response.code,
                                ),
                            )
                        }
                        val body = response.body ?: return@withContext Result.failure(UserFacingException(R.string.error_empty_file_body))
                        destFile.parentFile?.mkdirs()
                        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
                        body.byteStream().use { input ->
                            tempFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                        if (!tempFile.renameTo(destFile)) {
                            tempFile.copyTo(destFile, overwrite = true)
                            tempFile.delete()
                        }
                        runCatching {
                            BookFileMeta(
                                eTag = response.header("ETag"),
                                lastModified = response.header("Last-Modified"),
                                contentLength = destFile.length(),
                            ).writeTo(destFile)
                        }
                    }
                    Result.success(destFile)
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e.toUserFacingException())
                }
            }

        override suspend fun getReadingProgress(bookId: String): Result<BookReadingProgress?> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(BooksApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val response = api.getReadingProgressApiV1BooksBookIdProgressGet(bookId)
                    if (response.code() == 404) {
                        return@withContext Result.success(null)
                    }
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            UserFacingException(R.string.error_fetch_reading_progress_format, listOf(response.code())),
                        )
                    }
                    val body = response.body() ?: return@withContext Result.success(null)
                    Result.success(
                        BookReadingProgress(
                            bookId = body.bookId,
                            locator = body.locator,
                            percentage = body.percentage.toDouble(),
                            completed = body.completed,
                            updatedAt = body.updatedAt,
                            deviceName = body.deviceName,
                            locatorType = body.locatorType,
                            page = body.page,
                            totalPages = body.totalPages,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e.toUserFacingException())
                }
            }

        override suspend fun updateReadingProgress(
            bookId: String,
            locator: String,
            percentage: Double,
            completed: Boolean,
            deviceName: String?,
        ): Result<BookReadingProgress> =
            withContext(ioDispatcher) {
                try {
                    val api =
                        serviceFactory.createAuthenticatedService(BooksApi::class.java)
                            ?: return@withContext Result.failure(UserFacingException(R.string.error_no_server_configured))
                    val clampedPct = percentage.coerceIn(0.0, 100.0)
                    val pctDecimal = BigDecimal.valueOf(clampedPct).setScale(2, RoundingMode.HALF_UP)
                    val trimmedDevice = deviceName?.take(100)
                    val request =
                        BookProgressRequest(
                            locator = locator,
                            percentage = pctDecimal,
                            deviceName = trimmedDevice,
                            completed = completed,
                        )
                    val response = api.recordReadingProgressApiV1BooksBookIdProgressPut(bookId, request)
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            UserFacingException(R.string.error_sync_reading_progress_format, listOf(response.code())),
                        )
                    }
                    val body =
                        response.body()
                            ?: return@withContext Result.failure(IOException("Empty progress response"))
                    Result.success(
                        BookReadingProgress(
                            bookId = body.bookId,
                            locator = body.locator,
                            percentage = body.percentage.toDouble(),
                            completed = body.completed,
                            updatedAt = body.updatedAt,
                            deviceName = body.deviceName,
                            locatorType = body.locatorType,
                            page = body.page,
                            totalPages = body.totalPages,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e.toUserFacingException())
                }
            }

        override fun comicPageUrl(
            bookId: String,
            pageNumber: Int,
            width: Int?,
        ): String? {
            val baseUrl = serviceFactory.activeBaseUrl()?.trimEnd('/') ?: return null
            val widthQuery = if (width != null && width > 0) "?width=$width" else ""
            return "$baseUrl/api/v1/books/$bookId/pages/$pageNumber$widthQuery"
        }

        override fun authenticatedOkHttpClient(): OkHttpClient = serviceFactory.createAuthenticatedOkHttpClient()

        /**
         * Revalidates a cached book file with a conditional HEAD request. Any
         * failure (offline, no server configured, transport error) keeps the
         * cached copy so reading can continue without connectivity.
         */
        private fun isCachedBookFresh(
            bookId: String,
            format: String,
            meta: BookFileMeta,
        ): Boolean {
            val baseUrl = serviceFactory.activeBaseUrl()?.trimEnd('/') ?: return true
            val request =
                Request
                    .Builder()
                    .url("$baseUrl/api/v1/books/$bookId/file/$format")
                    .head()
                    .apply {
                        meta.eTag?.let { header("If-None-Match", it) }
                        meta.lastModified?.let { header("If-Modified-Since", it) }
                    }.build()
            return try {
                serviceFactory.createAuthenticatedOkHttpClient().newCall(request).execute().use { response ->
                    BookFileMeta.isFresh(
                        meta = meta,
                        headETag = response.header("ETag"),
                        headContentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L,
                        headStatusCode = response.code,
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                true
            }
        }
    }
