package com.hearth.android.feature.reader

import com.hearth.android.core.api.BookRepository
import com.hearth.android.core.api.DownloadRepository
import com.hearth.android.core.api.InMemoryLocalReadingProgressStore
import com.hearth.android.core.api.InMemoryReaderPreferencesStore
import com.hearth.android.core.model.BookReadingProgress
import com.hearth.android.core.model.ComicReadingDirection
import com.hearth.android.core.model.DownloadedItem
import com.hearth.android.core.model.DownloadedSubtitle
import com.hearth.android.core.model.LocalReadingProgress
import com.hearth.android.core.model.MediaDetail
import com.hearth.android.core.model.MusicTrack
import com.hearth.android.core.model.PendingProgressSync
import com.hearth.android.core.model.ReaderFontFamily
import com.hearth.android.core.model.ReaderFormat
import com.hearth.android.core.model.ReaderOrientation
import com.hearth.android.core.model.ReaderPageTurnMode
import com.hearth.android.core.model.ReaderTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `selectFormat prefers epub over cbz pdf cbr`() {
        assertEquals(ReaderFormat.EPUB, ReaderViewModel.selectFormat(listOf("cbz", "epub")))
        assertEquals(ReaderFormat.CBZ, ReaderViewModel.selectFormat(listOf("pdf", "cbz")))
        assertEquals(ReaderFormat.PDF, ReaderViewModel.selectFormat(listOf("cbr", "pdf")))
        assertEquals(ReaderFormat.CBR, ReaderViewModel.selectFormat(listOf("cbr")))
        assertEquals(ReaderFormat.UNKNOWN, ReaderViewModel.selectFormat(emptyList()))
    }

    @Test
    fun `preferences updates persist in store and clamp font size`() {
        val store = InMemoryReaderPreferencesStore()
        val vm =
            ReaderViewModel(
                bookRepository = FakeBookRepository(),
                publicationLoader = FakePublicationLoader(),
                preferencesStore = store,
            )

        vm.setTheme(ReaderTheme.DARK)
        assertEquals(ReaderTheme.DARK, vm.uiState.value.preferences.theme)
        assertEquals(ReaderTheme.DARK, store.get().theme)

        vm.setFontFamily(ReaderFontFamily.OPEN_DYSLEXIC)
        assertEquals(ReaderFontFamily.OPEN_DYSLEXIC, vm.uiState.value.preferences.fontFamily)
        assertEquals(ReaderFontFamily.OPEN_DYSLEXIC, store.get().fontFamily)

        vm.setFontSizePercent(145)
        assertEquals(145, vm.uiState.value.preferences.fontSizePercent)
        assertEquals(145, store.get().fontSizePercent)
        vm.setFontSizePercent(10_000)
        assertEquals(250, vm.uiState.value.preferences.fontSizePercent)

        vm.setReaderOrientation(ReaderOrientation.LANDSCAPE)
        assertEquals(ReaderOrientation.LANDSCAPE, vm.uiState.value.preferences.readerOrientation)
        assertEquals(ReaderOrientation.LANDSCAPE, store.get().readerOrientation)

        vm.setPageTurnMode(ReaderPageTurnMode.SCROLL)
        assertEquals(ReaderPageTurnMode.SCROLL, vm.uiState.value.preferences.pageTurnMode)
        assertEquals(ReaderPageTurnMode.SCROLL, store.get().pageTurnMode)

        vm.setComicReadingDirection(ComicReadingDirection.RIGHT_TO_LEFT)
        assertEquals(
            ComicReadingDirection.RIGHT_TO_LEFT,
            vm.uiState.value.preferences.comicReadingDirection,
        )
        assertEquals(ComicReadingDirection.RIGHT_TO_LEFT, store.get().comicReadingDirection)

        vm.setComicReadingDirection(ComicReadingDirection.VERTICAL)
        assertEquals(
            ComicReadingDirection.VERTICAL,
            vm.uiState.value.preferences.comicReadingDirection,
        )
        assertEquals(ComicReadingDirection.VERTICAL, store.get().comicReadingDirection)
    }

    @Test
    fun `toc and settings sheets are mutually exclusive`() {
        val vm =
            ReaderViewModel(
                bookRepository = FakeBookRepository(),
                publicationLoader = FakePublicationLoader(),
                preferencesStore = InMemoryReaderPreferencesStore(),
            )

        vm.setShowToc(true)
        assertTrue(vm.uiState.value.showToc)
        assertFalse(vm.uiState.value.showSettings)

        vm.setShowSettings(true)
        assertFalse(vm.uiState.value.showToc)
        assertTrue(vm.uiState.value.showSettings)
    }

    @Test
    fun `onLocationChanged debounces and syncs reading progress`() =
        runTest(testDispatcher) {
            val repo = FakeBookRepository()
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )
            vm.openBook("book-42", "Sample", listOf("epub"))
            vm.onLocationChanged("""{"href":"ch2.xhtml"}""", 45.5, "Chapter 2")
            assertEquals(45.5, vm.uiState.value.currentPercentage, 0.01)
            assertEquals("Chapter 2", vm.uiState.value.currentChapterTitle)

            advanceTimeBy(2_100L)
            runCurrent()

            assertEquals(1, repo.syncedUpdates.size)
            val synced = repo.syncedUpdates.first()
            assertEquals("book-42", synced.bookId)
            assertEquals("""{"href":"ch2.xhtml"}""", synced.locator)
            assertEquals(45.5, synced.percentage, 0.01)
            assertFalse(synced.completed)
        }

    @Test
    fun `cbz auto sets reading direction from server without overwriting global preference`() =
        runTest(testDispatcher) {
            val store = InMemoryReaderPreferencesStore()
            val repo = FakeBookRepository(readingDirectionOverride = "rtl")
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = store,
                )

            vm.openBook("cbz-rtl", "Manga", listOf("cbz"))
            runCurrent()

            assertEquals(ComicReadingDirection.RIGHT_TO_LEFT, vm.uiState.value.effectiveComicReadingDirection)
            assertEquals(ComicReadingDirection.LEFT_TO_RIGHT, store.get().comicReadingDirection)

            vm.setComicReadingDirection(ComicReadingDirection.VERTICAL)
            assertEquals(ComicReadingDirection.VERTICAL, vm.uiState.value.effectiveComicReadingDirection)
            assertEquals(ComicReadingDirection.VERTICAL, store.get().comicReadingDirection)
        }

    @Test
    fun `cbr opens via server page streaming and syncs page locator`() =
        runTest(testDispatcher) {
            val repo = FakeBookRepository()
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )
            vm.openBook("cbr-1", "Sample Comic", listOf("cbr"))
            runCurrent()

            assertEquals(ReaderFormat.CBR, vm.uiState.value.format)
            assertEquals(20, vm.uiState.value.totalPages)
            assertEquals(1, vm.uiState.value.currentPage)

            vm.onComicPageChanged(5)
            assertEquals(5, vm.uiState.value.currentPage)
            assertEquals(25.0, vm.uiState.value.currentPercentage, 0.01)

            advanceTimeBy(2_100L)
            runCurrent()

            assertEquals(1, repo.syncedUpdates.size)
            assertEquals("page:5", repo.syncedUpdates.first().locator)
            assertEquals(25.0, repo.syncedUpdates.first().percentage, 0.01)
            assertTrue(repo.downloadedRequests.isEmpty())
        }

    @Test
    fun `cbz streams first when uncached and downloads in background`() =
        runTest(testDispatcher) {
            val cacheFile = File.createTempFile("cbz-uncached", ".cbz").apply { delete() }
            val repo = FakeBookRepository()
            val loader = FakePublicationLoader(cacheFileOverride = cacheFile)
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = loader,
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )

            vm.openBook("cbz-1", "Sample CBZ", listOf("cbz"))
            runCurrent()

            assertEquals(ReaderFormat.CBZ, vm.uiState.value.format)
            assertTrue(vm.uiState.value.isStreamedComic)
            assertEquals(20, vm.uiState.value.totalPages)
            assertEquals(1, vm.uiState.value.currentPage)
            assertEquals(listOf("cbz-1" to "cbz"), repo.downloadedRequests)
        }

    @Test
    fun `cbz opens from local cache directly via zip without readium or streaming`() =
        runTest(testDispatcher) {
            val cacheFile =
                File.createTempFile("cbz-cached", ".cbz").apply {
                    ZipOutputStream(outputStream()).use { zip ->
                        zip.putNextEntry(ZipEntry("page10.jpg"))
                        zip.write(byteArrayOf(1, 2, 3))
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry("page2.jpg"))
                        zip.write(byteArrayOf(4, 5, 6))
                        zip.closeEntry()
                    }
                    deleteOnExit()
                }
            val repo = FakeBookRepository()
            val loader = FakePublicationLoader(cacheFileOverride = cacheFile)
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = loader,
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )

            vm.openBook("cbz-cached", "Cached CBZ", listOf("cbz"))
            repeat(50) {
                runCurrent()
                if (!vm.uiState.value.isLoading) return@repeat
                Thread.sleep(20)
            }

            assertTrue(vm.uiState.value.isStreamedComic)
            assertEquals(listOf("page2.jpg", "page10.jpg"), vm.uiState.value.cbzEntries)
            assertEquals(2, vm.uiState.value.totalPages)
            assertTrue(repo.downloadedRequests.isEmpty())
            assertTrue(loader.openedFiles.isEmpty())
        }

    @Test
    fun `cbz falls back to download when page count is missing`() =
        runTest(testDispatcher) {
            val cacheFile = File.createTempFile("cbz-fallback", ".cbz").apply { delete() }
            val repo = FakeBookRepository(pageCountOverride = null)
            val loader = FakePublicationLoader(cacheFileOverride = cacheFile)
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = loader,
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )

            vm.openBook("cbz-no-pages", "No Pages CBZ", listOf("cbz"))
            runCurrent()

            assertFalse(vm.uiState.value.isStreamedComic)
            assertEquals(listOf("cbz-no-pages" to "cbz"), repo.downloadedRequests)
        }

    @Test
    fun `location changes persist locally before server sync`() {
        val store = InMemoryLocalReadingProgressStore()
        val vm =
            ReaderViewModel(
                bookRepository = FakeBookRepository(),
                publicationLoader = FakePublicationLoader(),
                preferencesStore = InMemoryReaderPreferencesStore(),
                localProgressStore = store,
            )

        vm.openBook("book-42", "Sample", listOf("epub"))
        vm.onLocationChanged("""{"href":"ch3.xhtml"}""", 61.0, "Chapter 3")

        val local = store.get("book-42")
        assertEquals("""{"href":"ch3.xhtml"}""", local?.locator)
        assertEquals(61.0, local?.percentage ?: -1.0, 0.01)
        assertEquals(null, local?.lastSyncedLocator)
    }

    @Test
    fun `failed sync queues offline progress without completed download`() =
        runTest(testDispatcher) {
            val downloads = FakeDownloadRepository()
            val store = InMemoryLocalReadingProgressStore()
            val vm =
                ReaderViewModel(
                    bookRepository = FakeBookRepository(updateFails = true),
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = InMemoryReaderPreferencesStore(),
                    downloadRepository = downloads,
                    localProgressStore = store,
                )

            vm.openBook("book-9", "Sample", listOf("epub"))
            vm.onLocationChanged("""{"href":"ch1.xhtml"}""", 10.0, "Chapter 1")
            advanceTimeBy(2_100L)
            runCurrent()

            assertEquals(1, downloads.queued.size)
            assertEquals("book-9", downloads.queued.first().itemId)
            assertEquals("""{"href":"ch1.xhtml"}""", downloads.queued.first().locator)
            assertEquals(null, store.get("book-9")?.lastSyncedLocator)
        }

    @Test
    fun `unsynced local progress wins over server progress on open`() =
        runTest(testDispatcher) {
            val store = InMemoryLocalReadingProgressStore()
            store.save(
                LocalReadingProgress(
                    bookId = "cbr-1",
                    locator = "page:7",
                    percentage = 35.0,
                    savedAtMs = 1_000L,
                    lastSyncedLocator = "page:3",
                ),
            )
            val repo =
                FakeBookRepository(
                    serverProgress =
                        BookReadingProgress(
                            bookId = "cbr-1",
                            locator = "page:3",
                            percentage = 15.0,
                            completed = false,
                        ),
                )
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = InMemoryReaderPreferencesStore(),
                    localProgressStore = store,
                )

            vm.openBook("cbr-1", "Sample Comic", listOf("cbr"))
            runCurrent()

            assertEquals(7, vm.uiState.value.currentPage)
            assertEquals(35.0, vm.uiState.value.currentPercentage, 0.01)
        }

    @Test
    fun `synced local progress does not override server progress on open`() =
        runTest(testDispatcher) {
            val store = InMemoryLocalReadingProgressStore()
            store.save(
                LocalReadingProgress(
                    bookId = "cbr-1",
                    locator = "page:7",
                    percentage = 35.0,
                    savedAtMs = 1_000L,
                    lastSyncedLocator = "page:7",
                ),
            )
            val repo =
                FakeBookRepository(
                    serverProgress =
                        BookReadingProgress(
                            bookId = "cbr-1",
                            locator = "page:3",
                            percentage = 15.0,
                            completed = false,
                        ),
                )
            val vm =
                ReaderViewModel(
                    bookRepository = repo,
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = InMemoryReaderPreferencesStore(),
                    localProgressStore = store,
                )

            vm.openBook("cbr-1", "Sample Comic", listOf("cbr"))
            runCurrent()

            assertEquals(3, vm.uiState.value.currentPage)
        }

    @Test
    fun `epub zip mislabelled as pdf updates format from sniffed content`() =
        runTest(testDispatcher) {
            val epubFile =
                File.createTempFile("mislabelled-", ".pdf").apply {
                    ZipOutputStream(outputStream()).use { zip ->
                        zip.putNextEntry(ZipEntry("META-INF/container.xml"))
                        zip.write("<container/>".toByteArray())
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry("ch1.xhtml"))
                        zip.write("<html/>".toByteArray())
                        zip.closeEntry()
                    }
                    deleteOnExit()
                }
            val loader = FakePublicationLoader(cacheFileOverride = epubFile)
            val vm =
                ReaderViewModel(
                    bookRepository = FakeBookRepository(),
                    publicationLoader = loader,
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )

            vm.openBook("mislabelled-1", "Mislabelled", listOf("pdf"))
            repeat(50) {
                runCurrent()
                if (!vm.uiState.value.isLoading) return@repeat
                Thread.sleep(20)
            }

            assertEquals(ReaderFormat.EPUB, vm.uiState.value.format)
        }

    @Test
    fun `cbz zip mislabelled as epub routes to local comic reader`() =
        runTest(testDispatcher) {
            val cbzFile =
                File.createTempFile("mislabelled-", ".epub").apply {
                    ZipOutputStream(outputStream()).use { zip ->
                        zip.putNextEntry(ZipEntry("page1.jpg"))
                        zip.write(byteArrayOf(1))
                        zip.closeEntry()
                        zip.putNextEntry(ZipEntry("page2.png"))
                        zip.write(byteArrayOf(2))
                        zip.closeEntry()
                    }
                    deleteOnExit()
                }
            val loader = FakePublicationLoader(cacheFileOverride = cbzFile)
            val vm =
                ReaderViewModel(
                    bookRepository = FakeBookRepository(),
                    publicationLoader = loader,
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )

            vm.openBook("mislabelled-2", "Mislabelled Comic", listOf("epub"))
            repeat(50) {
                runCurrent()
                if (!vm.uiState.value.isLoading) return@repeat
                Thread.sleep(20)
            }

            assertEquals(ReaderFormat.CBZ, vm.uiState.value.format)
            assertTrue(vm.uiState.value.isStreamedComic)
            assertEquals(listOf("page1.jpg", "page2.png"), vm.uiState.value.cbzEntries)
        }

    @Test
    fun `onLocationChanged tracks the locator position as the current page`() =
        runTest(testDispatcher) {
            val vm =
                ReaderViewModel(
                    bookRepository = FakeBookRepository(),
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )
            vm.openBook("cbr-1", "Sample Comic", listOf("cbr"))
            runCurrent()
            assertTrue(vm.uiState.value.totalPages > 7)

            vm.onLocationChanged(
                """{"href":"ch1.xhtml"}""",
                20.0,
                null,
                position = 7,
            )
            assertEquals(7, vm.uiState.value.currentPage)

            vm.onLocationChanged("""{"href":"ch2.xhtml"}""", 30.0, null, position = null)
            assertEquals(7, vm.uiState.value.currentPage)

            advanceTimeBy(2_100L)
            runCurrent()
        }

    @Test
    fun `jumpToComicPage updates page and records scroll request`() =
        runTest(testDispatcher) {
            val vm =
                ReaderViewModel(
                    bookRepository = FakeBookRepository(),
                    publicationLoader = FakePublicationLoader(),
                    preferencesStore = InMemoryReaderPreferencesStore(),
                )
            vm.openBook("cbr-1", "Sample Comic", listOf("cbr"))
            runCurrent()

            vm.jumpToComicPage(12)
            assertEquals(12, vm.uiState.value.currentPage)
            assertEquals(12, vm.uiState.value.comicScrollTargetPage)
            assertEquals(1, vm.uiState.value.comicScrollRequestId)

            vm.jumpToComicPage(12)
            assertEquals(2, vm.uiState.value.comicScrollRequestId)
        }

    private class FakeDownloadRepository : DownloadRepository {
        val queued = mutableListOf<PendingProgressSync>()

        override fun observeAllDownloads(): Flow<List<DownloadedItem>> = emptyFlow()

        override fun observeDownload(itemId: String): Flow<DownloadedItem?> = emptyFlow()

        override fun observeByParentId(parentId: String): Flow<List<DownloadedItem>> = emptyFlow()

        override suspend fun getDownload(itemId: String): DownloadedItem? = null

        override suspend fun getCompletedDownload(itemId: String): DownloadedItem? = null

        override suspend fun enqueueVideoDownload(
            itemId: String,
            title: String,
            subtitle: String?,
            seriesTitle: String?,
            seasonNumber: Int?,
            episodeNumber: Int?,
            parentId: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
            isSmartDownload: Boolean,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueMusicTrackDownload(
            track: MusicTrack,
            albumTitle: String?,
            artworkUrl: String?,
            libraryId: String?,
            libraryName: String?,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueAlbumDownload(album: MediaDetail.Album): Result<Unit> = Result.success(Unit)

        override suspend fun enqueueBookDownload(
            book: MediaDetail.Book,
            format: String,
        ): Result<Unit> = Result.success(Unit)

        override suspend fun retryDownload(itemId: String) = Unit

        override suspend fun cancelOrDeleteDownload(itemId: String) = Unit

        override suspend fun clearAllDownloads() = Unit

        override suspend fun totalBytesUsed(): Long = 0L

        override suspend fun markDownloading(
            itemId: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) = Unit

        override suspend fun markCompleted(
            itemId: String,
            localArtworkPath: String?,
            subtitles: List<DownloadedSubtitle>,
            totalBytes: Long,
        ) = Unit

        override suspend fun markFailed(
            itemId: String,
            errorMessage: String,
            bytesDownloaded: Long,
            totalBytes: Long,
        ) = Unit

        override suspend fun getCompletedMusicTracks(): List<com.hearth.android.core.model.MusicTrack> = emptyList()

        override suspend fun queueOfflineProgress(sync: PendingProgressSync) {
            queued += sync
        }

        override suspend fun flushPendingProgress(): Result<Int> = Result.success(0)

        override fun authenticatedOkHttpClient(): OkHttpClient = OkHttpClient()
    }

    private class FakeBookRepository(
        private val pageCountOverride: Int? = 20,
        private val readingDirectionOverride: String? = null,
        private val serverProgress: BookReadingProgress? = null,
        private val updateFails: Boolean = false,
    ) : BookRepository {
        val syncedUpdates = mutableListOf<BookReadingProgress>()
        val downloadedRequests = mutableListOf<Pair<String, String>>()

        override suspend fun getBookDetail(bookId: String): Result<MediaDetail.Book> =
            Result.success(
                MediaDetail.Book(
                    id = bookId,
                    title = "Sample Comic",
                    formats = listOf("cbr"),
                    pageCount = pageCountOverride,
                    readingDirection = readingDirectionOverride,
                ),
            )

        override suspend fun downloadBookFile(
            bookId: String,
            format: String,
            destFile: File,
        ): Result<File> {
            downloadedRequests += bookId to format
            if (destFile.exists() && destFile.length() > 0L) {
                return Result.success(destFile)
            }
            return Result.failure(UnsupportedOperationException())
        }

        override suspend fun getReadingProgress(bookId: String): Result<BookReadingProgress?> = Result.success(serverProgress)

        override suspend fun updateReadingProgress(
            bookId: String,
            locator: String,
            percentage: Double,
            completed: Boolean,
            deviceName: String?,
        ): Result<BookReadingProgress> {
            if (updateFails) return Result.failure(IOException("offline"))
            val progress =
                BookReadingProgress(
                    bookId = bookId,
                    locator = locator,
                    percentage = percentage,
                    completed = completed,
                    deviceName = deviceName,
                )
            syncedUpdates += progress
            return Result.success(progress)
        }

        override fun comicPageUrl(
            bookId: String,
            pageNumber: Int,
            width: Int?,
        ): String? = null

        override fun authenticatedOkHttpClient(): OkHttpClient = OkHttpClient()
    }

    private class FakePublicationLoader(
        private val cacheFileOverride: File? = null,
    ) : PublicationLoader {
        val openedFiles = mutableListOf<File>()

        override suspend fun openPublication(file: File): Result<Publication> {
            openedFiles += file
            return Result.failure(UnsupportedOperationException())
        }

        override suspend fun getPositions(publication: Publication): Result<List<Locator>> = Result.success(emptyList())

        override fun cacheFileFor(
            bookId: String,
            format: String,
        ): File = cacheFileOverride ?: File("/tmp/$bookId.$format")
    }
}
